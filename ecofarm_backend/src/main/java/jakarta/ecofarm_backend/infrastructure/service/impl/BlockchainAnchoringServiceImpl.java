package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.Objects;

import jakarta.ecofarm_backend.common.dto.request.AuditLogParam;
import jakarta.ecofarm_backend.common.dto.response.AuditError;
import jakarta.ecofarm_backend.common.enums.AnchorEvent;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.OutboxTarget;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.infrastructure.service.BlockchainAnchoringService;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.modules.blockchain.client.BesuClient;
import jakarta.ecofarm_backend.modules.blockchain.client.BlockchainClient;
import jakarta.ecofarm_backend.modules.blockchain.client.PolygonClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;

@Singleton
public class BlockchainAnchoringServiceImpl implements BlockchainAnchoringService {

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private AnchorService anchorService;

    @Inject
    private AuditLogService auditLogService;

    @Inject
    private BesuClient besuClient;

    @Inject
    private BlockchainConfig config;

    @Inject
    private PolygonClient polygonClient;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private MerkleSnapshotService merkleSnapshotService;

    @Inject
    private BatchRepository batchRepository;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final Semaphore rateLimiter = new Semaphore(2);

    @Override
    @Schedule(second = "*/10", minute = "*", hour = "*", persistent = false)
    public void processOutbox() {
        try {
            List<OutboxEvent> pending = outboxEventService.findPending();
            int processed = 0;
            for (OutboxEvent event : pending) {
                if (processed >= 2) break;
                try {
                    rateLimiter.acquire();
                    try {
                        processSingleEvent(event);
                        processed++;
                    } finally {
                        rateLimiter.release();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Error in processOutbox: " + e.getMessage());
        }
    }

    private void processSingleEvent(OutboxEvent event) {
        try {
            if (outboxEventService.existsProcessedByBatchIdHashAndSeq(event.getBatchIdHash(), event.getSeq())) {
                outboxEventService.complete(event);
                return;
            }

            JsonNode payload = parsePayload(event.getEventData());
            MerkleSnapshot snapshot = resolveSnapshot(payload);

            Integer privateChainId = privateChainId();
            // Gửi lên Besu Private Chain
            String txHash = besuClient.sendTransaction(event.getEventData());
            upsertAnchor(snapshot, privateChainId, txHash,
                    besuClient.getCurrentBlockNumber(),
                    config.privateTxUrl(txHash));

            // Gửi lên Polygon Public Chain chỉ khi lô được đánh dấu công khai.
            try {
                if (shouldAnchorPublic(payload)
                        && config.getPublicRpcEndpoint() != null
                        && !config.getPublicRpcEndpoint().isBlank()) {
                    String polygonTxHash = polygonClient.sendTransaction(event.getEventData());
                    upsertAnchor(snapshot, config.getPublicChainId(), polygonTxHash,
                            polygonClient.getCurrentBlockNumber(),
                            config.publicTxUrl(polygonTxHash));
                }
            } catch (Exception polyEx) {
                System.err.println("Polygon anchoring warning (non-fatal): " + polyEx.getMessage());
            }

            outboxEventService.complete(event);

            auditLogService.persist(buildAuditLog(
                null,
                "OUTBOX_PROCESS_SUCCESS",
                "outboxEvents",
                event.getId(),
                "{\"txHash\":\"" + txHash + "\",\"batchIdHash\":\"" + event.getBatchIdHash() + "\"}",
                null
            ));

        } catch (Exception e) {
            handleFailure(event, e);
        }
    }

    private void handleFailure(OutboxEvent event, Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getName();
        boolean isDeadLetter = (event.getAttempts() + 1) >= 5;

        if (isDeadLetter) {
            outboxEventService.markFailed(event, "DLQ: " + msg);
            auditLogError(event, "DLQ_EXCEEDED_ATTEMPTS: " + msg);
            System.err.println("DLQ ALERT: Event " + event.getId()
                + " for batchIdHash " + event.getBatchIdHash()
                + " permanently failed after " + (event.getAttempts() + 1) + " attempts. Reason: " + msg);
        } else {
            outboxEventService.incrementAttempts(event);
            auditLogError(event, "RETRY_" + (event.getAttempts() + 1) + ": " + msg);
        }
    }

    private void auditLogError(OutboxEvent event, String errorMsg) {
        try {
            AuditError auditError = AuditError.builder()
                    .message(errorMsg)
                    .batchIdHash(event.getBatchIdHash())
                    .seq(event.getSeq())
                    .build();
            auditLogService.persist(buildAuditLog(
                null,
                "OUTBOX_PROCESS_ERROR",
                "outboxEvents",
                event.getId(),
                auditError.toString(),
                null));
        } catch (Exception ex) {

        }
    }

    private JsonNode parsePayload(String eventData) {
        if (eventData == null || eventData.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(eventData);
        } catch (Exception e) {
            return null;
        }
    }

    private MerkleSnapshot resolveSnapshot(JsonNode payload) {
        if (payload == null || !payload.hasNonNull("snapshotId")) {
            return null;
        }
        try {
            return merkleSnapshotService.findById(payload.get("snapshotId").asLong());
        } catch (Exception e) {
            System.err.println("Không tìm thấy Merkle snapshot cho anchor: " + e.getMessage());
            return null;
        }
    }

    /**
     * Chỉ neo Polygon khi lô được đánh dấu publishPublic lúc kích hoạt.
     * Thiếu batchId hoặc không tìm thấy lô thì mặc định chỉ neo private.
     */
    private boolean shouldAnchorPublic(JsonNode payload) {
        if (payload == null || !payload.hasNonNull("batchId")) {
            return false;
        }
        Batch batch = batchRepository.findById(payload.get("batchId").asLong());
        return batch != null && batch.isPublishPublic();
    }

    private Integer privateChainId() {
        try {
            return Integer.valueOf(config.getPrivateNetworkId());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Mỗi snapshot chỉ có tối đa một anchor cho mỗi chain. Nếu retry sau khi
     * giao dịch đã gửi, cập nhật anchor cũ thay vì tạo bản ghi trùng.
     */
    private void upsertAnchor(MerkleSnapshot snapshot, Integer chainId, String txHash,
                              long blockNumber, String explorerUrl) {
        Anchor anchor = null;
        if (snapshot != null && snapshot.getId() != null) {
            anchor = anchorService.findBySnapshotId(snapshot.getId()).stream()
                    .filter(a -> Objects.equals(a.getChainId(), chainId))
                    .findFirst()
                    .orElse(null);
        }
        if (anchor == null) {
            anchor = new Anchor();
        }
        anchor.setSnapshot(snapshot);
        anchor.setChainId(chainId);
        anchor.setTxHash(txHash);
        anchor.setStatus("SUBMITTED");
        anchor.setBlockNumber(blockNumber);
        anchor.setConfirmations(0);
        anchor.setExplorerUrl(explorerUrl);
        anchorService.merge(anchor);
    }

    private BlockchainClient selectClient(Integer chainId) {
        // Anchor cũ (chainId=null) hoặc chain private → Besu; public → Polygon.
        return BlockchainChainUtil.isPublicChain(chainId, config) ? polygonClient : besuClient;
    }

    @Override
    @Schedule(second = "0/5", minute = "*", hour = "*", persistent = false, info = "checkConfirmations")
    public void checkConfirmations() {
        try {
            int required = config.getRequiredConfirmations();
            for (Anchor anchor : anchorService.findByStatus(AnchorStatus.SUBMITTED.name())) {
                if (anchor.getTxHash() == null) continue;
                try {
                    BlockchainClient client = selectClient(anchor.getChainId());
                    int confirmations = client.getConfirmations(anchor.getTxHash());
                    anchor.setConfirmations(confirmations);
                    if (anchor.getBlockNumber() == null) {
                        anchor.setBlockNumber(client.getCurrentBlockNumber());
                    }
                    if (confirmations >= required) {
                        // Chuyển lô ANCHORING -> ACTIVE trước khi đánh dấu anchor CONFIRMED.
                        // Nếu bước này lỗi, anchor vẫn ở SUBMITTED để chu kỳ sau retry
                        // (markBatchActive idempotent: chỉ chuyển khi lô đang ANCHORING).
                        markBatchActive(anchor);
                        anchor.setStatus("CONFIRMED");
                        anchor.setAnchoredAt(System.currentTimeMillis());
                        auditLogService.persist(buildAuditLog(
                            null, "ANCHOR_CONFIRMED", "anchors", anchor.getId(), anchor.toString(), null
                        ));
                    }
                    anchorService.merge(anchor);
                } catch (Exception inner) {
                    System.err.println("checkConfirmations: anchor " + anchor.getId() + " failed: " + inner);
                }
            }
        } catch (Exception e) {
            System.err.println("Error in checkConfirmations: " + e.getMessage());
        }
    }

    /**
     * Khi anchor đã đủ số confirmations, chuyển lô ANCHORING -> ACTIVE để đồng bộ
     * `batches.status` với trạng thái neo. Idempotent: bỏ qua nếu lô không còn ở
     * ANCHORING (đã ACTIVE/đã thu hồi) hoặc không xác định được lô.
     */
    private void markBatchActive(Anchor anchor) {
        // anchor.snapshot là proxy LAZY: chỉ đọc id (không khởi tạo), rồi tra lô
        // qua query riêng để tránh LazyInitializationException ngoài transaction.
        if (anchor.getSnapshot() == null || anchor.getSnapshot().getId() == null) {
            return;
        }
        Batch batch = batchRepository.findBySnapshotId(anchor.getSnapshot().getId());
        if (batch == null || !BatchStatus.ANCHORING.name().equalsIgnoreCase(batch.getStatus())) {
            return;
        }
        batch.setStatus(BatchStatus.ACTIVE.name());
        batchRepository.save(batch);
    }

    private AuditLog buildAuditLog(Long actorId, String action, String entity, Long entityId, String detail, String ipAddr) {
        return AuditLog.builder()
                .actor(null)
                .action(action)
                .entity(entity)
                .entityId(entityId)
                .detail(detail)
                .ipAddr(ipAddr)
                .build();
    }
}
