package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.response.AnchorStatus;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.ReconciliationItem;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.BatchService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class BlockchainServiceImplTest {
    private BlockchainServiceImpl service;
    private MerkleSnapshot snapshot;
    private Anchor anchor;
    private int persisted;
    private int outboxPersisted;

    @BeforeEach
    void setUp() {
        snapshot = MerkleSnapshot.builder().id(3L).merkleRoot("0xROOT")
                .batch(Batch.builder().id(1L).batchCode("DL-1").build()).build();
        anchor = Anchor.builder().id(4L).status("CONFIRMED").txHash("0xHASH").snapshot(snapshot).build();
        persisted = 0;
        outboxPersisted = 0;

        service = new BlockchainServiceImpl();
        inject(service, "config", new BlockchainConfig());
        inject(service, "snapshotService", proxy(MerkleSnapshotService.class, (p, m, a) ->
                "findByBatchId".equals(m.getName()) ? snapshot : null));
        inject(service, "batchService", proxy(BatchService.class, (p, m, a) ->
                "findById".equals(m.getName()) ? Batch.builder().id(1L).status("ACTIVE").build() : null));
        inject(service, "anchorService", proxy(AnchorService.class, (p, m, a) -> switch (m.getName()) {
            case "findBySnapshotId" -> List.of(anchor);
            case "findById" -> anchor;
            case "findPage" -> new PageResponse<>(List.of(), 0, 10, 0);
            case "persist" -> { persisted++; yield null; }
            default -> throw new AssertionError("Unexpected: " + m.getName());
        }));
        inject(service, "reconciliationService", proxy(ReconciliationService.class, (p, m, a) -> List.of(
                ReconciliationItem.builder().batchId(1L).result("OK").build(),
                ReconciliationItem.builder().batchId(2L).result("MISMATCH_DB_PRIVATE").build())));
        inject(service, "outboxEventService", proxy(OutboxEventService.class, (p, m, a) -> switch (m.getName()) {
            case "findNextSeqByBatchIdHash" -> 1;
            case "persist" -> { outboxPersisted++; yield null; }
            default -> throw new AssertionError("Unexpected: " + m.getName());
        }));
    }

    @Test
    void retryWithoutSnapshotIsRejected() {
        anchor.setStatus("FAILED");
        anchor.setSnapshot(null);
        assertThrows(ConflictException.class, () -> service.retryAnchor(4L));
        assertEquals(0, outboxPersisted);
    }

    @Test
    void reconciliationFiltersMismatchesAndPaginates() {
        Map<String, Object> all = service.getReconciliation(0, 1, false);
        assertEquals(2, all.get("totalElements"));
        assertEquals(2, all.get("totalPages"));
        assertEquals(1, ((List<?>) all.get("content")).size());

        Map<String, Object> mismatch = service.getReconciliation(0, 10, true);
        assertEquals(1, mismatch.get("totalElements"));
        assertEquals("MISMATCH_DB_PRIVATE",
                ((ReconciliationItem) ((List<?>) mismatch.get("content")).get(0)).getResult());
    }

    @Test
    void documentsCurrentNegativePageCrash() {
        // KNOWN BUG: from = Math.min(page*size, total) is negative for page < 0,
        // so items.subList(from, to) throws IndexOutOfBoundsException
        // (infrastructure/service/impl/BlockchainServiceImpl.java:99,107).
        assertThrows(IndexOutOfBoundsException.class, () -> service.getReconciliation(-1, 10, false));
    }

    @Test
    void noSnapshotReportsDraftBatchAndPendingPublicChain() {
        snapshot = null;
        AnchorStatus status = service.getAnchorStatus(1L);
        assertEquals("ACTIVE", status.getBatchStatus()); // real batch status wins
        assertFalse(status.getPrivateChain().isFinalized());
        assertEquals("PENDING", status.getPublicChain().getStatus());
        assertEquals(12, status.getPublicChain().getRequiredConfirmations());
        assertEquals(0, status.getAttempts());
    }

    @Test
    void confirmedAnchorIsReportedFinalized() {
        AnchorStatus status = service.getAnchorStatus(1L);
        assertTrue(status.getPrivateChain().isFinalized());
        assertEquals("0xHASH", status.getPrivateChain().getTxHash());
        // Anchor trên chỉ thuộc private chain (chainId=null) nên public chain vẫn PENDING.
        assertEquals("PENDING", status.getPublicChain().getStatus());
        assertEquals(1, status.getAttempts());
        assertEquals("ACTIVE", status.getBatchStatus());
    }

    @Test
    void publicAnchorDoesNotLeakIntoPrivateChain() {
        Anchor privateAnchor = Anchor.builder().id(4L).chainId(1337).status("CONFIRMED")
                .txHash("0xPRIVATE").build();
        Anchor publicAnchor = Anchor.builder().id(9L).chainId(80002).status("CONFIRMED")
                .txHash("0xPUBLIC").build();
        inject(service, "anchorService", proxy(AnchorService.class, (p, m, a) -> switch (m.getName()) {
            case "findBySnapshotId" -> List.of(privateAnchor, publicAnchor);
            default -> throw new AssertionError("Unexpected: " + m.getName());
        }));

        AnchorStatus status = service.getAnchorStatus(1L);

        assertEquals("0xPRIVATE", status.getPrivateChain().getTxHash());
        assertTrue(status.getPrivateChain().isFinalized());
        assertEquals("0xPUBLIC", status.getPublicChain().getTxHash());
        assertEquals("CONFIRMED", status.getPublicChain().getStatus());
    }

    @Test
    void documentsCurrentFailOpenForUnknownAnchorStatus() {
        // KNOWN BUG: AnchorStatus.fromString maps null/blank/unknown to CONFIRMED,
        // so a corrupt anchor row is reported as finalized on the private chain
        // (common/enums/AnchorStatus.java:51-60, consumed here at line 163).
        anchor.setStatus("SOMETHING_ELSE");
        AnchorStatus status = service.getAnchorStatus(1L);
        assertTrue(status.getPrivateChain().isFinalized());
        assertEquals("PENDING", status.getPublicChain().getStatus());
    }

    @Test
    void retryMovesFailedAnchorBackToPending() {
        anchor.setStatus("FAILED");
        Anchor result = service.retryAnchor(4L);
        assertEquals("PENDING", result.getStatus());
        assertNull(result.getAnchoredAt());
        assertEquals(1, persisted);
        assertEquals(1, outboxPersisted);
    }

    @Test
    void confirmedAnchorCannotBeRetried() {
        ConflictException ex = assertThrows(ConflictException.class, () -> service.retryAnchor(4L));
        assertEquals(ErrorCode.ANCHOR_NOT_RETRYABLE.getCode(), ex.getCode());
        assertEquals(0, persisted);
    }

    @Test
    void missingAnchorIsNotFound() {
        anchor = null;
        assertThrows(EntityNotFoundException.class, () -> service.retryAnchor(4L));
    }
}
