package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

/** Characterization tests for the anchoring retry / chain-selection internals. */
class BlockchainAnchoringServiceImplTest {

    private final BlockchainAnchoringServiceImpl service = new BlockchainAnchoringServiceImpl();

    // ---- parsePayload ----

    @Test
    void parsePayloadFailsSoftOnNullOrMalformedJson() {
        assertNull(invokePrivate(service, "parsePayload", (String) null));
        assertNull(invokePrivate(service, "parsePayload", ""));
        assertNull(invokePrivate(service, "parsePayload", "   "));
        assertNull(invokePrivate(service, "parsePayload", "not-json"));

        JsonNode parsed = invokePrivate(service, "parsePayload", "{\"batchId\":7,\"snapshotId\":3}");
        assertNotNull(parsed);
        assertEquals(7, parsed.get("batchId").asLong());
        assertEquals(3, parsed.get("snapshotId").asLong());
    }

    // ---- shouldAnchorPublic ----

    @Test
    void shouldAnchorPublicRequiresBatchIdAndPublishFlag() {
        BatchRepository batches = proxy(BatchRepository.class, (p, m, a) ->
                "findById".equals(m.getName()) && Long.valueOf(7L).equals(a[0])
                        ? Batch.builder().id(7L).publishPublic(true).build()
                        : null);
        inject(service, "batchRepository", batches);

        JsonNode withId = invokePrivate(service, "parsePayload", "{\"batchId\":7}");
        JsonNode empty = invokePrivate(service, "parsePayload", "{}");
        boolean yes = invokePrivate(service, "shouldAnchorPublic", withId);
        assertTrue(yes, "publishPublic batch should anchor publicly");

        inject(service, "batchRepository", proxy(BatchRepository.class, (p, m, a) ->
                "findById".equals(m.getName())
                        ? Batch.builder().id(7L).publishPublic(false).build()
                        : null));
        boolean no = invokePrivate(service, "shouldAnchorPublic", withId);
        assertFalse(no, "non-public batch must stay private-only");

        boolean nullPayload = invokePrivate(service, "shouldAnchorPublic", (JsonNode) null);
        boolean noId = invokePrivate(service, "shouldAnchorPublic", empty);
        assertFalse(nullPayload);
        assertFalse(noId, "missing batchId defaults to private-only");
    }

    // ---- privateChainId ----

    @Test
    void privateChainIdFailsOpenToNullWhenConfigInvalid() {
        BlockchainConfig config = new BlockchainConfig();
        config.setPrivateNetworkId("1337");
        inject(service, "config", config);
        assertEquals(1337, (int) invokePrivate(service, "privateChainId"));

        config.setPrivateNetworkId("not-a-number");
        assertNull(invokePrivate(service, "privateChainId"),
                "invalid config currently maps to null chainId (fail-open)");
    }

    // ---- handleFailure / DLQ threshold ----

    @Test
    void handleFailureDeadLettersAfterFiveAttempts() {
        List<String> calls = new ArrayList<>();
        OutboxEventService outbox = proxy(OutboxEventService.class, (p, m, a) -> {
            calls.add(m.getName());
            return null;
        });
        inject(service, "outboxEventService", outbox);
        inject(service, "auditLogService", proxy(AuditLogService.class, (p, m, a) -> null));

        OutboxEvent retry = OutboxEvent.builder().id(1L).batchIdHash("h").seq(1).attempts(3).build();
        invokePrivate(service, "handleFailure", retry, new RuntimeException("boom"));
        assertTrue(calls.contains("incrementAttempts"), "attempts+1=4 < 5 should retry");

        calls.clear();
        OutboxEvent dead = OutboxEvent.builder().id(2L).batchIdHash("h").seq(2).attempts(4).build();
        invokePrivate(service, "handleFailure", dead, new RuntimeException("boom"));
        assertTrue(calls.contains("markFailed"), "attempts+1=5 should go to DLQ");
    }

    // ---- upsertAnchor ----

    @Test
    void upsertAnchorReusesExistingAnchorForSameChain() {
        MerkleSnapshot snapshot = MerkleSnapshot.builder().id(11L).merkleRoot("0xROOT").build();
        Anchor existing = new Anchor();
        inject(existing, "id", 100L);
        existing.setChainId(1337);

        AnchorService anchors = proxy(AnchorService.class, (p, m, a) -> {
            if ("findBySnapshotId".equals(m.getName())) return List.of(existing);
            if ("merge".equals(m.getName())) return a[0];
            return null;
        });
        inject(service, "anchorService", anchors);

        invokePrivate(service, "upsertAnchor", snapshot, 1337, "0xTX", 50L, "http://explorer/0xTX");

        assertEquals(100L, existing.getId(), "retry should update the existing anchor, not create a duplicate");
        assertEquals("SUBMITTED", existing.getStatus());
        assertEquals("0xTX", existing.getTxHash());
        assertEquals(50L, existing.getBlockNumber());
    }

    @Test
    void upsertAnchorCreatesFreshAnchorWhenNoneExists() {
        MerkleSnapshot snapshot = MerkleSnapshot.builder().id(12L).merkleRoot("0xROOT").build();
        AtomicReference<Anchor> merged = new AtomicReference<>();
        AnchorService anchors = proxy(AnchorService.class, (p, m, a) -> {
            if ("findBySnapshotId".equals(m.getName())) return List.of();
            if ("merge".equals(m.getName())) { merged.set((Anchor) a[0]); return a[0]; }
            return null;
        });
        inject(service, "anchorService", anchors);

        invokePrivate(service, "upsertAnchor", snapshot, 80002, "0xPUBLIC", 99L, "http://explorer/0xPUBLIC");

        assertNotNull(merged.get());
        assertNull(merged.get().getId(), "brand-new anchor has no id yet");
        assertEquals(80002, merged.get().getChainId());
        assertEquals("SUBMITTED", merged.get().getStatus());
    }

    // ---- markBatchActive ----

    @Test
    void markBatchActiveIsIdempotentAndOnlyTouchesAnchoringBatches() {
        MerkleSnapshot snapshot = MerkleSnapshot.builder().id(21L).build();
        Anchor anchor = new Anchor();
        anchor.setSnapshot(snapshot);

        // 1. Batch still ANCHORING -> transition to ACTIVE.
        Batch anchoring = Batch.builder().id(1L).status("ANCHORING").build();
        inject(service, "batchRepository", proxy(BatchRepository.class, (p, m, a) -> {
            if ("findBySnapshotId".equals(m.getName())) return anchoring;
            return null;
        }));
        invokePrivate(service, "markBatchActive", anchor);
        assertEquals("ACTIVE", anchoring.getStatus());

        // 2. Batch already ACTIVE -> must not be saved/changed again.
        Batch active = Batch.builder().id(2L).status("ACTIVE").build();
        inject(service, "batchRepository", proxy(BatchRepository.class, (p, m, a) -> {
            if ("findBySnapshotId".equals(m.getName())) return active;
            return null;
        }));
        invokePrivate(service, "markBatchActive", anchor);
        assertEquals("ACTIVE", active.getStatus(), "idempotent: already-active batch unchanged");

        // 3. Anchor without snapshot -> no repository lookup, no throw.
        Anchor noSnapshot = new Anchor();
        assertDoesNotThrow(() -> invokePrivate(service, "markBatchActive", noSnapshot));
    }
}
