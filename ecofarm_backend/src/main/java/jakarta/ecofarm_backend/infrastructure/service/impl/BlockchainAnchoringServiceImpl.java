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
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.BlockchainClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.PolygonClient;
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

            String txHash = besuClient.sendTransaction(prepareBesuEventData(event.getEventData(), payload));
            upsertAnchor(snapshot, privateChainId, txHash,
                    besuClient.getCurrentBlockNumber(),
                    config.privateTxUrl(txHash));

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

    /**
     * Chuẩn bị dữ liệu gửi lên Besu: đảm bảo JSON chứa eventHash + prevHash
     * để BesuClient encode được appendHash(bytes32,bytes32) cho contract.
     */
    private String prepareBesuEventData(String eventData, JsonNode payload) {
        try {
            if (payload != null && payload.hasNonNull("eventHash") && payload.hasNonNull("prevHash")) {
                return eventData;
            }
            com.fasterxml.jackson.databind.node.ObjectNode node = MAPPER.createObjectNode();
            String eventHash = (payload != null && payload.hasNonNull("eventHash"))
                    ? payload.get("eventHash").asText()
                    : org.web3j.crypto.Hash.sha3String(eventData == null ? "" : eventData);
            String prevHash = (payload != null && payload.hasNonNull("prevHash"))
                    ? payload.get("prevHash").asText()
                    : "0x" + "0".repeat(64);
            node.put("eventHash", eventHash);
            node.put("prevHash", prevHash);
            node.put("payload", eventData == null ? "" : eventData);
            return MAPPER.writeValueAsString(node);
        } catch (Exception e) {
            return eventData;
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
        anchor.applyStatus(AnchorStatus.SUBMITTED);
        anchor.setBlockNumber(blockNumber);
        anchor.setConfirmations(0);
        anchor.setExplorerUrl(explorerUrl);
        anchorService.merge(anchor);
    }

    private BlockchainClient selectClient(Integer chainId) {

        return BlockchainChainUtil.isPublicChain(chainId, config) ? polygonClient : besuClient;
    }

    @Override
    @Schedule(second = "0/5", minute = "*", hour = "*", persistent = false, info = "checkConfirmations")
    public void checkConfirmations() {
        try {
            int required = config.getRequiredConfirmations();
            for (Anchor anchor : anchorService.findByStatus(AnchorStatus.SUBMITTED)) {
                if (anchor.getTxHash() == null) continue;
                try {
                    BlockchainClient client = selectClient(anchor.getChainId());
                    int confirmations = client.getConfirmations(anchor.getTxHash());
                    anchor.setConfirmations(confirmations);
                    if (anchor.getBlockNumber() == null) {
                        anchor.setBlockNumber(client.getCurrentBlockNumber());
                    }
                    if (confirmations >= required) {

                        markBatchActive(anchor);
                        anchor.applyStatus(AnchorStatus.CONFIRMED);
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

    private void markBatchActive(Anchor anchor) {

        if (anchor.getSnapshot() == null || anchor.getSnapshot().getId() == null) {
            return;
        }
        Batch batch = batchRepository.findBySnapshotId(anchor.getSnapshot().getId());
        if (batch == null || batch.getStatus() != BatchStatus.ANCHORING) {
            return;
        }
        batch.applyStatus(BatchStatus.ACTIVE);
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
