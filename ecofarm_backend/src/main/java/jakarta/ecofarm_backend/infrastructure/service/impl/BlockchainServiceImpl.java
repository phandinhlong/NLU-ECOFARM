package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.request.RecallRequest;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.PrivateChainStatus;
import jakarta.ecofarm_backend.common.dto.response.ProofBundle;
import jakarta.ecofarm_backend.common.dto.response.PublicChainStatus;
import jakarta.ecofarm_backend.common.dto.response.ReconciliationItem;
import jakarta.ecofarm_backend.common.enums.AnchorEvent;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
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
import java.util.Optional;

import jakarta.transaction.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;

@ApplicationScoped
public class BlockchainServiceImpl implements BlockchainService {

    private static final ObjectMapper JSON = new ObjectMapper();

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
    public PageResponse<Anchor> getAllAnchors(int page, int size) {
        return anchorService.findPage(page, size);
    }

    @Override
    public Map<String, Object> getReconciliation(int page, int size, boolean onlyMismatch) {
        List<ReconciliationItem> items = reconciliationService.reconcileAll();
        if (onlyMismatch) {
            items = items.stream()
                    .filter(item -> !"OK".equals(item.getResult()))
                    .toList();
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
    public jakarta.ecofarm_backend.common.dto.response.AnchorStatus getAnchorStatus(Long batchId) {
        Optional<MerkleSnapshot> snapshotOpt = Optional.ofNullable(snapshotService.findByBatchId(batchId));

        // batchStatus phải phản ánh trạng thái thật của bảng batches để client polling
        // biết khi nào lô ACTIVE. Suy từ anchor (toBatchStatus) luôn trả ANCHORING nên
        // giao diện không bao giờ thoát khỏi trạng thái "đang neo".
        Batch batch = batchService.findById(batchId);
        String actualBatchStatus = batch != null && batch.getStatus() != null ? batch.getStatus() : null;

        if (snapshotOpt.isEmpty()) {
            return jakarta.ecofarm_backend.common.dto.response.AnchorStatus.builder()
                    .batchId(batchId)
                    .batchStatus(actualBatchStatus != null ? actualBatchStatus : BatchStatus.DRAFT.name())
                    .privateChain(PrivateChainStatus.builder().finalized(false).txHash(null).build())
                    .publicChain(PublicChainStatus.builder()
                            .requiredConfirmations(config.getRequiredConfirmations())
                            .status(AnchorStatus.PENDING.name())
                            .build())
                    .attempts(0)
                    .build();
        }

        MerkleSnapshot snapshot = snapshotOpt.get();

        jakarta.ecofarm_backend.common.dto.response.AnchorStatus.SnapshotInfo snapshotInfo =
                jakarta.ecofarm_backend.common.dto.response.AnchorStatus.SnapshotInfo.builder()
                        .id(snapshot.getId())
                        .merkleRoot(snapshot.getMerkleRoot())
                        .leafCount(snapshot.getLeafCount())
                        .build();

        List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());

        // Mỗi snapshot có thể có 2 anchor (Besu private + Polygon public). Phải tách
        // riêng, nếu không txHash của chain này sẽ bị hiển thị cho chain kia.
        Anchor privateAnchor = latestAnchor(anchors, false);
        Anchor publicAnchor = latestAnchor(anchors, true);

        if (privateAnchor == null && publicAnchor == null) {
            return jakarta.ecofarm_backend.common.dto.response.AnchorStatus.builder()
                    .batchId(batchId)
                    .snapshot(snapshotInfo)
                    .batchStatus(actualBatchStatus != null ? actualBatchStatus : BatchStatus.ANCHORING.name())
                    .privateChain(PrivateChainStatus.builder().finalized(false).txHash(null).build())
                    .publicChain(PublicChainStatus.builder()
                            .requiredConfirmations(config.getRequiredConfirmations())
                            .status(AnchorStatus.PENDING.name())
                            .build())
                    .attempts(0)
                    .build();
        }

        AnchorStatus publicStatus = publicAnchor != null
                ? AnchorStatus.fromString(publicAnchor.getStatus())
                : null;
        AnchorStatus privateStatus = privateAnchor != null
                ? AnchorStatus.fromString(privateAnchor.getStatus())
                : null;
        BatchStatus batchStatus = (publicStatus != null ? publicStatus : privateStatus).toBatchStatus();

        PrivateChainStatus privateChain = PrivateChainStatus.builder()
                .finalized(AnchorStatus.CONFIRMED == privateStatus)
                .txHash(privateAnchor != null ? privateAnchor.getTxHash() : null)
                .build();

        PublicChainStatus publicChain = publicAnchor != null
                ? toPublicChainStatus(publicAnchor, publicStatus.name())
                : pendingPublicChain();

        return jakarta.ecofarm_backend.common.dto.response.AnchorStatus.builder()
                .batchId(batchId)
                .batchStatus(actualBatchStatus != null ? actualBatchStatus : batchStatus.name())
                .snapshot(snapshotInfo)
                .privateChain(privateChain)
                .publicChain(publicChain)
                .attempts(anchors.size())
                .lastError(null)
                .nextAttemptAt(null)
                .build();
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
    @Transactional
    public Anchor retryAnchor(Long anchorId) {
        Anchor anchor = Optional.ofNullable(anchorService.findById(anchorId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.ANCHOR_NOT_FOUND));

        AnchorStatus current = AnchorStatus.fromString(anchor.getStatus());
        if (!current.canFire(AnchorEvent.RETRY)) {
            throw new ConflictException(ErrorCode.ANCHOR_NOT_RETRYABLE);
        }

        MerkleSnapshot snapshot = anchor.getSnapshot();
        Batch batch = snapshot != null ? snapshot.getBatch() : null;
        if (snapshot == null || batch == null) {
            throw new ConflictException(ErrorCode.ANCHOR_NOT_RETRYABLE,
                    List.of("Anchor không gắn với Merkle snapshot nào nên không thể neo lại"));
        }

        anchor.setStatus(current.fire(AnchorEvent.RETRY).name());
        anchor.setAnchoredAt(null);
        anchorService.persist(anchor);

        String batchKey = batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batch.getId());
        String batchIdHash = Hash.sha3String(batchKey);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", "FINALIZE_BATCH");
        payload.put("batchId", batch.getId());
        payload.put("batchCode", batch.getBatchCode());
        payload.put("snapshotId", snapshot.getId());
        payload.put("merkleRoot", snapshot.getMerkleRoot());
        payload.put("leafCount", snapshot.getLeafCount());
        try {
            outboxEventService.persist(OutboxEvent.builder()
                    .batchIdHash(batchIdHash)
                    .seq(outboxEventService.findNextSeqByBatchIdHash(batchIdHash))
                    .eventData(JSON.writeValueAsString(payload))
                    .status(OutboxEvent.OutboxStatus.PENDING)
                    .attempts(0)
                    .build());
        } catch (Exception e) {
            throw new IllegalStateException("Không xếp lại được hàng đợi neo cho anchor " + anchorId, e);
        }

        return anchor;
    }

    @Override
    @Transactional
    public Recall recallBatch(Long batchId, RecallRequest req, User currentUser) {
        Batch batch = Optional.ofNullable(batchService.findById(batchId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        BatchStatus current = batch.getStatus() != null
                ? BatchStatus.valueOf(batch.getStatus())
                : BatchStatus.DRAFT;
        if (!current.canFire(BatchEvent.RECALL)) {
            throw new ConflictException(ErrorCode.BATCH_NOT_RECALLABLE,
                    List.of("Lô đang ở trạng thái " + current.name()));
        }
        batch.setStatus(current.fire(BatchEvent.RECALL).name());
        batchService.save(batch);

        Recall recall = Recall.builder()
                .batch(batch)
                .reason(req.getReason())
                .createdByUser(currentUser)
                .build();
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
                String eventTypeName = ev.getEventType() != null ? ev.getEventType().name() : null;
                String eventStatus = ev.getStatus() != null ? ev.getStatus().name() : null;
                EventData payload = new EventData(ev.getSeq(), eventTypeName, eventStatus,
                        ev.getRecordedAt() != null ? ev.getRecordedAt() : ev.getCreatedAt(),
                        ev.getEventHash(), ev.getRecordedBy() != null ? ev.getRecordedBy().getId() : null);
                events.add(ProofEvent.builder()
                        .seq(ev.getSeq())
                        .eventType(eventTypeName)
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
    public Map<String, Object> getPolygonStatus() {
        long chainId = config.getPublicChainId();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("connected", false);
        out.put("chainId", chainId);
        out.put("currentBlockNumber", null);
        try {
            polygonClient.connect();
            out.put("connected", polygonClient.isConnected());
            out.put("currentBlockNumber", polygonClient.getCurrentBlockNumber());
        } catch (Exception e) {
            out.put("error", e.getMessage());
        }
        return out;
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

    @Override
    public Anchor anchorToPolygon(Long batchId) {
        MerkleSnapshot snapshot = Optional.ofNullable(snapshotService.findByBatchId(batchId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.ANCHOR_NOT_FOUND));
        Anchor anchor = Anchor.builder()
                .chainId(config.getPublicChainId())
                .status(AnchorStatus.PENDING.name())
                .confirmations(0)
                .build();
        anchorService.persist(anchor);
        try {
            String txHash = polygonClient.sendTransaction(snapshot.getMerkleRoot());
            AnchorStatus current = AnchorStatus.fromString(anchor.getStatus());
            anchor.setStatus(current.fire(AnchorEvent.SUBMIT).name());
            anchor.setTxHash(txHash);
            anchor.setBlockNumber(polygonClient.getCurrentBlockNumber());
            anchor.setExplorerUrl("https://amoy.polygonscan.com/tx/" + txHash);
            anchor.setAnchoredAt(System.currentTimeMillis());
            anchorService.persist(anchor);
        } catch (Exception e) {
            AnchorStatus current = AnchorStatus.fromString(anchor.getStatus());
            if (current.canFire(AnchorEvent.FAIL)) {
                anchor.setStatus(current.fire(AnchorEvent.FAIL).name());
            }
            anchorService.persist(anchor);
            throw new RuntimeException("Không thể neo lên Polygon: " + e.getMessage(), e);
        }
        return anchor;
    }
}
