package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.response.AuditError;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.BlockchainClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.PolygonClient;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.infrastructure.service.BlockchainAnchoringService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;
import org.web3j.crypto.Hash;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Semaphore;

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

            String rawPayload = event.getPayload();
            JsonNode payload = parsePayload(rawPayload);
            MerkleSnapshot snapshot = resolveSnapshot(payload);

            String txHash = besuClient.sendTransaction(prepareBesuEventData(rawPayload, payload));
            if (snapshot != null) {
                upsertAnchor(snapshot, BlockchainChainUtil.privateChainName(config), txHash,
                        besuClient.getCurrentBlockNumber());
            }

            try {
                if (config.getPublicRpcEndpoint() != null
                        && !config.getPublicRpcEndpoint().isBlank()) {
                    String polygonTxHash = polygonClient.sendTransaction(rawPayload);
                    if (snapshot != null) {
                        upsertAnchor(snapshot, BlockchainChainUtil.publicChainName(config), polygonTxHash,
                                polygonClient.getCurrentBlockNumber());
                    }
                }
            } catch (Exception polyEx) {
                System.err.println("Polygon anchoring warning (non-fatal): " + polyEx.getMessage());
            }

            outboxEventService.complete(event);

            auditLogService.persist(buildAuditLog(
                    "OUTBOX_PROCESS_SUCCESS",
                    "outbox_events",
                    event.getId(),
                    "{\"txHash\":\"" + txHash + "\",\"batchIdHash\":\"" + event.getBatchIdHash() + "\"}"
            ));

        } catch (Exception e) {
            handleFailure(event, e);
        }
    }

    private void handleFailure(OutboxEvent event, Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getName();
        int currentRetries = event.getRetryCount() != null ? event.getRetryCount() : 0;
        boolean isDeadLetter = (currentRetries + 1) >= 5;

        if (isDeadLetter) {
            outboxEventService.markFailed(event, "DLQ: " + msg);
            auditLogError(event, "DLQ_EXCEEDED_ATTEMPTS: " + msg);
            System.err.println("DLQ ALERT: Event " + event.getId()
                    + " for batchIdHash " + event.getBatchIdHash()
                    + " permanently failed after " + (currentRetries + 1) + " attempts. Reason: " + msg);
        } else {
            outboxEventService.incrementAttempts(event);
            auditLogError(event, "RETRY_" + (currentRetries + 1) + ": " + msg);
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
                    "OUTBOX_PROCESS_ERROR",
                    "outbox_events",
                    event.getId(),
                    auditError.toString()));
        } catch (Exception ignored) {
        }
    }

    private JsonNode parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(payload);
        } catch (Exception e) {
            return null;
        }
    }

    private String prepareBesuEventData(String rawPayload, JsonNode payload) {
        try {
            if (payload != null && payload.hasNonNull("eventHash") && payload.hasNonNull("prevHash")) {
                return rawPayload;
            }
            com.fasterxml.jackson.databind.node.ObjectNode node = MAPPER.createObjectNode();
            String eventHash = (payload != null && payload.hasNonNull("eventHash"))
                    ? payload.get("eventHash").asText()
                    : Hash.sha3String(rawPayload == null ? "" : rawPayload);
            String prevHash = (payload != null && payload.hasNonNull("prevHash"))
                    ? payload.get("prevHash").asText()
                    : "0x" + "0".repeat(64);
            node.put("eventHash", eventHash);
            node.put("prevHash", prevHash);
            node.put("payload", rawPayload == null ? "" : rawPayload);
            return MAPPER.writeValueAsString(node);
        } catch (Exception e) {
            return rawPayload;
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

    private void upsertAnchor(MerkleSnapshot snapshot, String chainName, String txHash, long blockNumber) {
        Anchor anchor = null;
        if (snapshot.getId() != null) {
            anchor = anchorService.findBySnapshotId(snapshot.getId()).stream()
                    .filter(a -> Objects.equals(a.getChainName(), chainName))
                    .findFirst()
                    .orElse(null);
        }
        if (anchor == null) {
            anchor = new Anchor();
        }
        anchor.setSnapshot(snapshot);
        anchor.setChainName(chainName);
        anchor.setBlockchainTxHash(txHash);
        anchor.applyStatus(AnchorStatus.SUBMITTED);
        anchor.setBlockNumber(blockNumber);
        anchorService.merge(anchor);
    }

    private BlockchainClient selectClient(String chainName) {
        return BlockchainChainUtil.isPublicChainName(chainName, config) ? polygonClient : besuClient;
    }

    @Override
    @Schedule(second = "0/5", minute = "*", hour = "*", persistent = false, info = "checkConfirmations")
    public void checkConfirmations() {
        try {
            int required = config.getRequiredConfirmations();
            for (Anchor anchor : anchorService.findByStatus(AnchorStatus.SUBMITTED)) {
                if (anchor.getBlockchainTxHash() == null) continue;
                try {
                    BlockchainClient client = selectClient(anchor.getChainName());
                    int confirmations = client.getConfirmations(anchor.getBlockchainTxHash());
                    if (anchor.getBlockNumber() == null) {
                        anchor.setBlockNumber(client.getCurrentBlockNumber());
                    }
                    if (confirmations >= required) {
                        markBatchActive(anchor);
                        anchor.applyStatus(AnchorStatus.CONFIRMED);
                        anchor.setAnchoredAt(System.currentTimeMillis());
                        auditLogService.persist(buildAuditLog(
                                "ANCHOR_CONFIRMED", "anchors", anchor.getId(), anchor.toString()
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

    private AuditLog buildAuditLog(String action, String entityType, Long entityId, String changes) {
        return AuditLog.builder()
                .actor(null)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .changes(changes)
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
