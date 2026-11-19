package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.request.RecallRequest;
import jakarta.ecofarm_backend.common.dto.response.*;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Recall;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.BatchService;
import jakarta.ecofarm_backend.infrastructure.service.BlockchainAnchoringService;
import jakarta.ecofarm_backend.infrastructure.service.BlockchainService;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.RecallService;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationService;
import jakarta.ecofarm_backend.modules.blockchain.client.PolygonClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class BlockchainServiceImpl implements BlockchainService {

    @Inject
    private AnchorService anchorService;

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private MerkleSnapshotService snapshotService;

    @Inject
    private BatchService batchService;

    @Inject
    private RecallService recallService;

    @Inject
    private ReconciliationService reconciliationService;

    @Inject
    private BlockchainAnchoringService anchoringService;

    @Inject
    private PolygonClient polygonClient;

    @Inject
    private BlockchainConfig config;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private MerkleTreeService merkleTreeService;

    @Override
    public List<Anchor> getAllAnchors() {
        return anchorService.findAll();
    }

    @Override
    public Map<String, Object> getReconciliation(int page, int size, boolean onlyMismatch) {
        List<ReconciliationItem> items = reconciliationService.reconcileAll();
        if (onlyMismatch) {
            List<ReconciliationItem> mismatch = new ArrayList<>();
            for (ReconciliationItem item : items) {
                if (!"OK".equals(item.getResult())) {
                    mismatch.add(item);
                }
            }
            items = mismatch;
        }
        int total = items.size();
        int from = Math.min(page * size, total);
        int to = Math.min(from + size, total);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("page", page);
        resp.put("size", size);
        resp.put("totalElements", total);
        resp.put("totalPages", size > 0 ? (int) Math.ceil((double) total / size) : 0);
        resp.put("checkedAt", System.currentTimeMillis());
        resp.put("content", items.subList(from, to));
        return resp;
    }

    @Override
    public AnchorStatus getAnchorStatus(Long batchId) {
        var anchorStatusBuilder = AnchorStatus.builder().batchId(batchId);

        MerkleSnapshot snapshot = snapshotService.findByBatchId(batchId);
        if (snapshot == null) {
            anchorStatusBuilder.batchStatus("DRAFT");
            anchorStatusBuilder.privateChain(new PrivateChainStatus(false, null));
            anchorStatusBuilder.publicChain(pendingPublicChain());
            anchorStatusBuilder.attempts(0);
            return anchorStatusBuilder.build();
        }

        anchorStatusBuilder.snapshot(new SnapshotInfo(snapshot.getId(), snapshot.getMerkleRoot(), snapshot.getLeafCount()));

        List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());
        if (anchors.isEmpty()) {
            anchorStatusBuilder.batchStatus("ANCHORING");
            anchorStatusBuilder.privateChain(new PrivateChainStatus(false, null));
            anchorStatusBuilder.publicChain(pendingPublicChain());
            anchorStatusBuilder.attempts(0);
            return anchorStatusBuilder.build();
        }

        // Chọn anchor mới nhất CHO TỪNG chain thay vì dùng chung một anchor cuối.
        // Legacy anchor (chainId=null) được coi là private (Besu).
        Anchor privateAnchor = latestAnchor(anchors, false);
        Anchor publicAnchor = latestAnchor(anchors, true);

        String privateStatus = privateAnchor != null && privateAnchor.getStatus() != null
                ? privateAnchor.getStatus() : null;
        anchorStatusBuilder.privateChain(new PrivateChainStatus(
                "CONFIRMED".equals(privateStatus),
                privateAnchor != null ? privateAnchor.getTxHash() : null));

        if (publicAnchor != null) {
            String statusStr = publicAnchor.getStatus() != null ? publicAnchor.getStatus() : "CONFIRMED";
            switch (statusStr) {
                case "PENDING":
                case "SUBMITTED":
                    anchorStatusBuilder.batchStatus("ANCHORING");
                    break;
                case "FAILED":
                    anchorStatusBuilder.batchStatus("ANCHOR_FAILED");
                    break;
                default:
                    anchorStatusBuilder.batchStatus("ACTIVE");
                    break;
            }
            anchorStatusBuilder.publicChain(toPublicChainStatus(publicAnchor, statusStr));
        } else {
            // Lô chưa công khai hoặc chưa neo public → vẫn báo ANCHORING / ACTIVE
            // dựa trên chain private (chain luôn được neo trước).
            anchorStatusBuilder.batchStatus("CONFIRMED".equals(privateStatus) ? "ACTIVE" : "ANCHORING");
            anchorStatusBuilder.publicChain(pendingPublicChain());
        }

        anchorStatusBuilder.attempts(anchors.size());
        anchorStatusBuilder.lastError(null);
        anchorStatusBuilder.nextAttemptAt(null);

        return anchorStatusBuilder.build();
    }

    private PublicChainStatus pendingPublicChain() {
        PublicChainStatus publicChain = new PublicChainStatus();
        publicChain.setRequiredConfirmations(config.getRequiredConfirmations());
        publicChain.setStatus("PENDING");
        return publicChain;
    }

    private PublicChainStatus toPublicChainStatus(Anchor anchor, String statusStr) {
        PublicChainStatus publicChain = new PublicChainStatus();
        publicChain.setId(anchor.getId());
        publicChain.setSnapshotId(anchor.getSnapshot() != null ? anchor.getSnapshot().getId() : null);
        publicChain.setChainId(anchor.getChainId());
        publicChain.setContractAddress(anchor.getContractAddress());
        publicChain.setTxHash(anchor.getTxHash());
        publicChain.setBlockNumber(anchor.getBlockNumber());
        publicChain.setConfirmations(anchor.getConfirmations());
        publicChain.setStatus(statusStr);
        publicChain.setExplorerUrl(anchor.getExplorerUrl());
        publicChain.setAnchoredAt(anchor.getAnchoredAt());
        publicChain.setRequiredConfirmations(config.getRequiredConfirmations());
        return publicChain;
    }

    /** public=true chọn anchor Polygon, public=false chọn anchor Besu (hoặc legacy chainId=null). */
    private Anchor latestAnchor(List<Anchor> anchors, boolean publicChain) {
        return anchors.stream()
                .filter(a -> publicChain
                        ? BlockchainChainUtil.isPublicChain(a.getChainId(), config)
                        : BlockchainChainUtil.isPrivateChain(a.getChainId(), config))
                .max(Comparator.comparing(a -> a.getId() != null ? a.getId() : Long.MIN_VALUE))
                .orElse(null);
    }

    @Override
    public Anchor retryAnchor(Long anchorId) {
        Anchor anchor = anchorService.findById(anchorId);
        if (anchor == null) {
            throw new WebApplicationException(Response.Status.NOT_FOUND);
        }
        if (!"FAILED".equals(anchor.getStatus())) {
            throw new WebApplicationException(Response.Status.CONFLICT);
        }
        anchor.setStatus("PENDING");
        anchor.setAnchoredAt(System.currentTimeMillis());
        anchorService.persist(anchor);
        return anchor;
    }

    @Override
    public Recall recallBatch(Long batchId, RecallRequest req, User currentUser) {
        Recall recall = Recall.builder().batch(batchService.findById(batchId)).reason(req.getReason()).createdByUser(currentUser).build();
        recallService.persist(recall);
        return recall;
    }

    @Override
    public ProofBundle getProofBundle(Long batchId) {
        Batch batch = batchService.findById(batchId);
        String batchKey = batch != null && batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batchId);

        ProofBundle bundle = new ProofBundle();
        bundle.setBatchCode(batch != null && batch.getBatchCode() != null ? batch.getBatchCode() : "BATCH-" + batchId);
        bundle.setBatchIdHash(Hash.sha3String(batchKey));
        bundle.setHashAlgorithm("keccak256");
        bundle.setCanonicalization("RFC8785");
        bundle.setSalt(batch != null && batch.getSaltEnc() != null ? String.valueOf(batch.getSaltEnc()) : null);

        MerkleSnapshot snapshot = snapshotService.findByBatchId(batchId);
        bundle.setMerkleRoot(snapshot != null ? snapshot.getMerkleRoot() : null);

        List<ProofLeaf> leaves = new ArrayList<>();
        List<ProofEvent> events = new ArrayList<>();
        if (snapshot != null) {
            List<CultivationEvent> cultivateEvents = cultivationEventService.findByBatchIdOrderBySeqAsc(batchId);
            List<String> leafHashes = List.of();
            if (cultivateEvents != null && !cultivateEvents.isEmpty()) {
                try {
                    leafHashes = merkleTreeService.buildTree(batch != null ? batch.getSaltEnc() : null, cultivateEvents).leafHashes();
                } catch (IllegalArgumentException ignored) {
                    // snapshot không có sự kiện hợp lệ → trả leaves rỗng thay vì root giả
                }
            }
            for (int i = 0; i < leafHashes.size(); i++) {
                CultivationEvent ev = i < cultivateEvents.size() ? cultivateEvents.get(i) : null;
                leaves.add(ProofLeaf.builder()
                        .seq(i + 1)
                        .eventHash(ev != null ? ev.getEventHash() : null)
                        .leaf(leafHashes.get(i))
                        .build());
            }
            for (CultivationEvent ev : cultivateEvents != null ? cultivateEvents : List.<CultivationEvent>of()) {
                EventData payload = new EventData(ev.getSeq(), ev.getEventType(), ev.getStatus(),
                        ev.getRecordedAt() != null ? ev.getRecordedAt() : ev.getCreatedAt(),
                        ev.getEventHash(), ev.getRecordedBy() != null ? ev.getRecordedBy().getId() : null);
                events.add(ProofEvent.builder()
                        .seq(ev.getSeq())
                        .eventType(ev.getEventType())
                        .payload(payload)
                        .build());
            }

            List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());
            if (anchors != null && !anchors.isEmpty()) {
                // Ưu tiên anchor public đã xác nhận, rồi mới tới anchor private/newest.
                Anchor best = anchors.stream()
                        .max(Comparator.comparingInt((Anchor a) -> BlockchainChainUtil.isPublicChain(a.getChainId(), config) ? 100 : 0)
                                .thenComparing(a -> "CONFIRMED".equals(a.getStatus()) ? 50 : 0)
                                .thenComparing(a -> a.getId() != null ? a.getId() : Long.MIN_VALUE))
                        .orElse(null);
                bundle.setAnchor(best);
            }
        }
        bundle.setLeaves(leaves);
        bundle.setEvents(events);
        bundle.setGeneratedAt(System.currentTimeMillis());
        return bundle;
    }

    @Override
    public OutboxEvent createTestOutbox(String data) {
        return outboxEventService.createTestOutbox(data);
    }

    @Override
    public Map<String, Object> getPolygonStatus() throws Exception {
        polygonClient.connect();
        boolean connected = polygonClient.isConnected();
        long currentBlock = polygonClient.getCurrentBlockNumber();
        return Map.of("connected", connected, "chainId", config.getPublicChainId(), "currentBlockNumber", currentBlock);
    }

    @Override
    public Map<String, Object> getPolygonConfirmations(String txHash) throws Exception {
        int confirmations = polygonClient.getConfirmations(txHash);
        return Map.of("txHash", txHash, "confirmations", confirmations, "explorerUrl", config.publicTxUrl(txHash));
    }

    @Override
    public Map<String, Object> getTransactionDetail(String txHash) throws Exception {
        return polygonClient.getTransactionInfo(txHash);
    }

    @Override
    public Map<String, Object> triggerProcessOutbox() {
        long before = System.currentTimeMillis();
        anchoringService.processOutbox();
        long elapsed = System.currentTimeMillis() - before;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("triggered", true);
        result.put("elapsedMs", elapsed);
        result.put("message", "processOutbox() executed manually");
        return result;
    }
}
