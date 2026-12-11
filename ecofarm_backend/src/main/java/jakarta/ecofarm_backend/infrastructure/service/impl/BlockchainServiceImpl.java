package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.response.AnchorResponse;
import jakarta.ecofarm_backend.common.enums.AnchorEvent;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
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
import jakarta.ecofarm_backend.infrastructure.service.MerkleBatchingService;
import jakarta.ecofarm_backend.infrastructure.service.ProofVerificationRequest;
import jakarta.ecofarm_backend.infrastructure.service.ProofVerificationView;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.RecallService;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationService;
import jakarta.ecofarm_backend.infrastructure.blockchain.PolygonClient;
import jakarta.ecofarm_backend.infrastructure.service.AnchorStatusView;
import jakarta.ecofarm_backend.infrastructure.service.OutboxProcessView;
import jakarta.ecofarm_backend.infrastructure.service.PolygonConfirmationsView;
import jakarta.ecofarm_backend.infrastructure.service.PolygonStatusView;
import jakarta.ecofarm_backend.infrastructure.service.ProofBundleView;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationPageView;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationView;
import jakarta.ecofarm_backend.infrastructure.blockchain.BlockchainClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.utils.Numeric;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import jakarta.ecofarm_backend.infrastructure.service.RecallCommand;
import jakarta.ecofarm_backend.infrastructure.service.TransactionDetailView;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;

@ApplicationScoped
public class BlockchainServiceImpl implements BlockchainService {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Logger log = LogManager.getLogger(BlockchainServiceImpl.class);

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
    private BesuClient besuClient;

    @Inject
    private BlockchainConfig config;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private MerkleBatchingService merkleBatchingService;

    @Inject
    private MerkleTreeService merkleTreeService;

    @Override
    public List<Anchor> getAllAnchors(int page, int size) {
        return anchorService.findPage(page, size);
    }

    @Override
    public long countAnchors() {
        return anchorService.count();
    }

    @Override
    public ReconciliationPageView getReconciliation(int page, int size, boolean onlyMismatch) {
        List<ReconciliationView> items = reconciliationService.reconcileAll();
        if (onlyMismatch) {
            items = items.stream()
                    .filter(item -> !"OK".equals(item.result()))
                    .toList();
        }
        int total = items.size();
        int from = Math.min(page * size, total);
        int to = Math.min(from + size, total);
        return new ReconciliationPageView(
                page, size, total,
                size > 0 ? (int) Math.ceil((double) total / size) : 0,
                System.currentTimeMillis(),
                items.subList(from, to)
        );
    }

    @Override
    public AnchorStatusView getAnchorStatus(Long batchId) {
        Optional<MerkleSnapshot> snapshotOpt = Optional.ofNullable(snapshotService.findByBatchId(batchId));

        Batch batch = batchService.findById(batchId);
        BatchStatus actualBatchStatus = batch != null ? batch.getStatus() : null;

        String batchIdHash = batch != null && batch.getBatchCode() != null
                ? org.web3j.crypto.Hash.sha3String(batch.getBatchCode())
                : "0x" + "0".repeat(64);
        Optional<OutboxEvent> latestProcessedOutbox = outboxEventService.findLatestProcessedByBatchIdHash(batchIdHash);
        Optional<Anchor> besuEventAnchor = Optional.empty();
        if (latestProcessedOutbox.isPresent()) {
            Integer privateChainId = null;
            try {
                privateChainId = Integer.valueOf(config.getPrivateNetworkId());
            } catch (Exception ignored) {
            }
            if (privateChainId != null) {
                besuEventAnchor = anchorService.findLatestByChainIdAndSnapshotIsNull(privateChainId);
            }
        }

        if (snapshotOpt.isEmpty()) {
            AnchorStatusView.PrivateChainInfo privateChain = new AnchorStatusView.PrivateChainInfo(false, null);
            if (besuEventAnchor.isPresent()) {
                Anchor a = besuEventAnchor.get();
                privateChain = new AnchorStatusView.PrivateChainInfo(
                        AnchorStatus.CONFIRMED == a.getStatus(),
                        a.getTxHash()
                );
            }
            return new AnchorStatusView(
                    batchId,
                    actualBatchStatus != null ? actualBatchStatus.name() : BatchStatus.DRAFT.name(),
                    null,
                    privateChain,
                    new AnchorStatusView.PublicChainInfo(
                            null, null, null, null, null, null, 0,
                            AnchorStatus.PENDING.name(), null, null,
                            config.getRequiredConfirmations()),
                    0, null, null
            );
        }

        MerkleSnapshot snapshot = snapshotOpt.get();

        AnchorStatusView.SnapshotInfo snapshotInfo =
                new AnchorStatusView.SnapshotInfo(snapshot.getId(), snapshot.getMerkleRoot(), snapshot.getLeafCount());

        List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());

        Anchor privateAnchor = latestAnchor(anchors, false);
        Anchor publicAnchor = latestAnchor(anchors, true);

        if (privateAnchor == null && publicAnchor == null) {
            return new AnchorStatusView(
                    batchId,
                    actualBatchStatus != null ? actualBatchStatus.name() : BatchStatus.ANCHORING.name(),
                    snapshotInfo,
                    new AnchorStatusView.PrivateChainInfo(false, null),
                    new AnchorStatusView.PublicChainInfo(
                            null, null, null, null, null, null, 0,
                            AnchorStatus.PENDING.name(), null, null,
                            config.getRequiredConfirmations()),
                    0, null, null
            );
        }

        AnchorStatus publicStatus = publicAnchor != null ? publicAnchor.getStatus() : null;
        AnchorStatus privateStatus = privateAnchor != null ? privateAnchor.getStatus() : null;
        BatchStatus batchStatus = (publicStatus != null ? publicStatus : privateStatus).toBatchStatus();

        AnchorStatusView.PrivateChainInfo privateChain = new AnchorStatusView.PrivateChainInfo(
                AnchorStatus.CONFIRMED == privateStatus,
                privateAnchor != null ? privateAnchor.getTxHash() : null
        );

        AnchorStatusView.PublicChainInfo publicChain;
        if (publicAnchor != null) {
            publicChain = toPublicChainInfo(publicAnchor, publicStatus.name());
        } else {
            publicChain = new AnchorStatusView.PublicChainInfo(
                    null, null, null, null, null, null, 0,
                    "PENDING", null, null,
                    config.getRequiredConfirmations()
            );
        }

        return new AnchorStatusView(
                batchId,
                actualBatchStatus != null ? actualBatchStatus.name() : batchStatus.name(),
                snapshotInfo,
                privateChain,
                publicChain,
                anchors.size(),
                null,
                null
        );
    }

    private AnchorStatusView.PublicChainInfo toPublicChainInfo(Anchor anchor, String statusStr) {
        return new AnchorStatusView.PublicChainInfo(
                anchor.getId(),
                anchor.getSnapshot() != null ? anchor.getSnapshot().getId() : null,
                anchor.getChainId(),
                anchor.getContractAddress(),
                anchor.getTxHash(),
                anchor.getBlockNumber(),
                anchor.getConfirmations(),
                statusStr,
                anchor.getExplorerUrl(),
                anchor.getAnchoredAt(),
                config.getRequiredConfirmations()
        );
    }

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

        if (anchor.getStatus() == null || !anchor.canFire(AnchorEvent.RETRY)) {
            throw new ConflictException(ErrorCode.ANCHOR_NOT_RETRYABLE);
        }

        MerkleSnapshot snapshot = anchor.getSnapshot();
        Batch batch = snapshot != null ? snapshot.getBatch() : null;
        if (snapshot == null || batch == null) {
            throw new ConflictException(ErrorCode.ANCHOR_NOT_RETRYABLE,
                    List.of("Anchor không gắn với Merkle snapshot nào nên không thể neo lại"));
        }

        anchor.applyStatus(anchor.fire(AnchorEvent.RETRY));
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
    public Recall recallBatch(Long batchId, RecallCommand command, User currentUser) {
        Batch batch = Optional.ofNullable(batchService.findById(batchId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        BatchStatus current = batch.getStatus() != null ? batch.getStatus() : BatchStatus.DRAFT;
        if (!current.canFire(BatchEvent.RECALL)) {
            throw new ConflictException(ErrorCode.BATCH_NOT_RECALLABLE,
                    List.of("Lô đang ở trạng thái " + current.name()));
        }
        batch.applyStatus(current.fire(BatchEvent.RECALL));
        batchService.save(batch);

        Recall recall = Recall.builder()
                .batch(batch)
                .reason(command.reason())
                .createdByUser(currentUser)
                .build();
        recallService.persist(recall);
        return recall;
    }

    @Override
    public ProofBundleView getProofBundle(Long batchId) {
        Batch batch = batchService.findById(batchId);
        String batchKey = batch != null && batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batchId);

        MerkleSnapshot snapshot = snapshotService.findByBatchId(batchId);
        String merkleRoot = snapshot != null ? snapshot.getMerkleRoot() : null;

        List<ProofBundleView.LeafView> leaves = new ArrayList<>();
        List<ProofBundleView.EventView> events = new ArrayList<>();
        AnchorResponse anchorResponse = null;
        if (snapshot != null) {
            List<CultivationEvent> cultivateEvents = cultivationEventService.findByBatchIdOrderBySeqAsc(batchId);
            List<String> leafHashes = List.of();
            if (cultivateEvents != null && !cultivateEvents.isEmpty()) {
                try {
                    MerkleBatchingService.BatchResult batchResult = merkleBatchingService.buildBatch(cultivateEvents, batch != null ? batch.getSaltEnc() : null);
                    leafHashes = batchResult.leafHashes();
                    for (int i = 0; i < leafHashes.size(); i++) {
                        CultivationEvent ev = i < cultivateEvents.size() ? cultivateEvents.get(i) : null;
                        List<String> proof = batchResult.proofs().get(i);
                        leaves.add(new ProofBundleView.LeafView(
                                i + 1,
                                ev != null ? ev.getEventHash() : null,
                                leafHashes.get(i),
                                proof
                        ));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            for (CultivationEvent ev : cultivateEvents != null ? cultivateEvents : List.<CultivationEvent>of()) {
                String eventTypeName = ev.getEventType() != null ? ev.getEventType().name() : null;
                String eventStatus = ev.getStatus() != null ? ev.getStatus().name() : null;
                ProofBundleView.EventPayload payload = new ProofBundleView.EventPayload(
                        ev.getSeq(), eventTypeName, eventStatus,
                        ev.getRecordedAt() != null ? ev.getRecordedAt() : ev.getCreatedAt(),
                        ev.getEventHash(),
                        ev.getRecordedBy() != null ? "usr_" + ev.getRecordedBy().getId() : null
                );
                events.add(new ProofBundleView.EventView(ev.getSeq(), eventTypeName, payload));
            }

            List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());
            if (anchors != null && !anchors.isEmpty()) {
                Anchor best = anchors.stream()
                        .max(Comparator.comparingInt((Anchor a) -> BlockchainChainUtil.isPublicChain(a.getChainId(), config) ? 100 : 0)
                                .thenComparing(a -> AnchorStatus.CONFIRMED.equals(a.getStatus()) ? 50 : 0)
                                .thenComparing(a -> a.getId() != null ? a.getId() : Long.MIN_VALUE))
                        .orElse(null);
                if (best != null) {
                    anchorResponse = AnchorResponse.builder()
                            .id(best.getId())
                            .chainId(best.getChainId())
                            .contractAddress(best.getContractAddress())
                            .txHash(best.getTxHash())
                            .blockNumber(best.getBlockNumber())
                            .confirmations(best.getConfirmations())
                            .status(best.getStatus() != null ? best.getStatus().name() : null)
                            .anchoredAt(best.getAnchoredAt())
                            .explorerUrl(best.getExplorerUrl())
                            .build();
                }
            }
        }
        return new ProofBundleView(
                batch != null && batch.getBatchCode() != null ? batch.getBatchCode() : "BATCH-" + batchId,
                Hash.sha3String(batchKey),
                "keccak256",
                "RFC8785",
                batch != null && batch.getSaltEnc() != null ? String.valueOf(batch.getSaltEnc()) : null,
                merkleRoot,
                leaves,
                events,
                anchorResponse,
                System.currentTimeMillis()
        );
    }

    @Override
    public OutboxEvent createTestOutbox(String data) {
        return outboxEventService.createTestOutbox(data);
    }

    @Override
    public PolygonStatusView getPolygonStatus() {
        long chainId = config.getPublicChainId();
        boolean connected = false;
        Long currentBlockNumber = null;
        String error = null;
        try {
            polygonClient.connect();
            connected = polygonClient.isConnected();
            currentBlockNumber = polygonClient.getCurrentBlockNumber();
        } catch (Exception e) {
            error = e.getMessage();
        }
        return new PolygonStatusView(connected, chainId, currentBlockNumber, error);
    }

    @Override
    public PolygonConfirmationsView getPolygonConfirmations(String txHash) throws Exception {
        int confirmations = polygonClient.getConfirmations(txHash);
        return new PolygonConfirmationsView(txHash, confirmations, config.publicTxUrl(txHash));
    }

    @Override
    public TransactionDetailView getTransactionDetail(String txHash) throws Exception {
        Map<String, Object> info = polygonClient.getTransactionInfo(txHash);
        return new TransactionDetailView(
                (String) info.get("txHash"),
                (String) info.get("explorerUrl"),
                (String) info.get("from"),
                (String) info.get("to"),
                (String) info.get("rawInputHex"),
                (String) info.get("decodedPayload"),
                (String) info.get("status"),
                (Long) info.get("blockNumber"),
                (Long) info.get("gasUsed"),
                (Long) info.get("confirmations")
        );
    }

    @Override
    public OutboxProcessView triggerProcessOutbox() {
        long before = System.currentTimeMillis();
        anchoringService.processOutbox();
        long elapsed = System.currentTimeMillis() - before;
        return new OutboxProcessView(true, elapsed, "processOutbox() executed manually");
    }

    @Override
    public Anchor anchorToPolygon(Long batchId) {
        MerkleSnapshot snapshot = Optional.ofNullable(snapshotService.findByBatchId(batchId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.ANCHOR_NOT_FOUND));
        Anchor anchor = Anchor.builder()
                .chainId(config.getPublicChainId())
                .status(AnchorStatus.PENDING)
                .confirmations(0)
                .build();
        anchorService.persist(anchor);
        try {
            String txHash = polygonClient.sendTransaction(snapshot.getMerkleRoot());
            anchor.applyStatus(anchor.fire(AnchorEvent.SUBMIT));
            anchor.setTxHash(txHash);
            anchor.setBlockNumber(polygonClient.getCurrentBlockNumber());
            anchor.setExplorerUrl("https://amoy.polygonscan.com/tx/" + txHash);
            anchor.setAnchoredAt(System.currentTimeMillis());
            anchorService.persist(anchor);
        } catch (Exception e) {
            if (anchor.canFire(AnchorEvent.FAIL)) {
                anchor.applyStatus(anchor.fire(AnchorEvent.FAIL));
            }
            anchorService.persist(anchor);
            throw new RuntimeException("Không thể neo lên Polygon: " + e.getMessage(), e);
        }
        return anchor;
    }

    @Override
    public ProofVerificationView verifyProof(ProofVerificationRequest request) {
        if (request == null || request.getLeaf() == null || request.getProof() == null || request.getExpectedRoot() == null) {
            return ProofVerificationView.builder()
                    .valid(false)
                    .message("Invalid request: leaf, proof, and expectedRoot are required")
                    .build();
        }

        String computedRoot = verifyMerkleProof(request.getLeaf(), request.getProof());
        boolean valid = computedRoot != null && computedRoot.equalsIgnoreCase(request.getExpectedRoot());

        ProofVerificationView.ProofVerificationViewBuilder builder = ProofVerificationView.builder()
                .valid(valid)
                .computedRoot(computedRoot)
                .expectedRoot(request.getExpectedRoot())
                .message(valid ? "Proof is valid" : "Proof verification failed: computed root does not match expected root");

        if (request.getContractAddress() != null && !request.getContractAddress().isBlank()
                && request.getChainId() != null) {
            String onChainRoot = null;
            try {
                BlockchainClient client = getClientForChain(request.getChainId());
                if (client != null) {
                    onChainRoot = queryContractRoot(client, request.getContractAddress(), request.getChainId());
                }
            } catch (Exception e) {
                log.warn("Failed to query on-chain root: {}", e.getMessage());
            }
            if (onChainRoot != null) {
                boolean onChainMatch = onChainRoot.equalsIgnoreCase(computedRoot);
                builder.onChainRoot(onChainRoot)
                        .onChainMatch(onChainMatch)
                        .message(valid
                                ? (onChainMatch ? "Proof valid and matches on-chain root" : "Proof valid but does not match on-chain root")
                                : "Proof invalid; on-chain root available for manual verification");
            }
        }

        return builder.build();
    }

    private BlockchainClient getClientForChain(Integer chainId) {
        if (BlockchainChainUtil.isPublicChain(chainId, config)) {
            return polygonClient;
        }
        if (BlockchainChainUtil.isPrivateChain(chainId, config)) {
            return besuClient;
        }
        return null;
    }

    private String queryContractRoot(BlockchainClient client, String contractAddress, Integer chainId) throws Exception {
        if (BlockchainChainUtil.isPublicChain(chainId, config)) {
            String batchIdHash = "0x" + "0".repeat(64); // placeholder - not used for getMerkleRoot
            String calldata = buildGetRootCalldata(batchIdHash);
            return client.callContract(contractAddress, calldata);
        } else {
            String calldata = buildGetRootCalldata("0x" + "0".repeat(64));
            return client.callContract(contractAddress, calldata);
        }
    }

    private String buildGetRootCalldata(String batchIdHash) {
        Function function = new Function("getMerkleRoot",
                Collections.singletonList(new Bytes32(Numeric.hexStringToByteArray(batchIdHash))),
                Collections.emptyList());
        return FunctionEncoder.encode(function);
    }

    private String verifyMerkleProof(String leaf, List<String> proof) {
        String current = leaf;
        for (String sibling : proof) {
            String min = current.compareTo(sibling) <= 0 ? current : sibling;
            String max = current.compareTo(sibling) <= 0 ? sibling : current;
            current = org.web3j.crypto.Hash.sha3String(min + max);
        }
        return current;
    }
}
