package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.response.ReconciliationItem;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class ReconciliationServiceImplTest {
    private ReconciliationServiceImpl service;
    private List<MerkleSnapshot> snapshots;
    private List<Anchor> anchors;

    @BeforeEach
    void setUp() {
        snapshots = List.of();
        anchors = List.of();
        service = new ReconciliationServiceImpl();
        inject(service, "config", new BlockchainConfig());
        inject(service, "snapshotService", proxy(MerkleSnapshotService.class, (p, m, a) ->
                "findAll".equals(m.getName()) ? snapshots : null));
        inject(service, "anchorService", proxy(AnchorService.class, (p, m, a) ->
                "findBySnapshotId".equals(m.getName()) ? anchors : null));
    }

    private static MerkleSnapshot snapshot(Long id, String root) {
        return MerkleSnapshot.builder().id(id).merkleRoot(root)
                .batch(Batch.builder().id(1L).batchCode("DL-1").build()).build();
    }

    @Test
    void noSnapshotsReturnsEmptyList() {
        assertTrue(service.reconcileAll().isEmpty());
    }

    @Test
    void snapshotWithAnchorIsOk() {
        snapshots = List.of(snapshot(3L, "0xROOT"));
        anchors = List.of(Anchor.builder().id(4L).txHash("0xHASH").build());
        ReconciliationItem item = service.reconcileAll().get(0);
        assertEquals(1L, item.getBatchId());
        assertEquals("DL-1", item.getBatchCode());
        assertEquals("0xROOT", item.getDbRoot());
        assertEquals("0xHASH", item.getPrivateRoot());
        assertEquals("OK", item.getResult());
    }

    @Test
    void snapshotWithoutAnchorIsMismatch() {
        snapshots = List.of(snapshot(3L, "0xROOT"));
        ReconciliationItem item = service.reconcileAll().get(0);
        assertEquals("MISMATCH_DB_PRIVATE", item.getResult());
        assertNull(item.getPrivateRoot());
    }

    @Test
    void snapshotWithoutIdSkipsAnchorLookup() {
        snapshots = List.of(MerkleSnapshot.builder().merkleRoot("0xROOT").build());
        ReconciliationItem item = service.reconcileAll().get(0);
        assertEquals("MISMATCH_DB_PRIVATE", item.getResult());
        assertNull(item.getBatchId());
        assertEquals("BATCH-?", item.getBatchCode());
    }

    @Test
    void privateResolveResultBranches() {
        assertEquals("MISMATCH_DB_PRIVATE", invokePrivate(service, "resolveResult",
                "0xROOT", null, null, null, null));
        assertEquals("MISMATCH_DB_PRIVATE", invokePrivate(service, "resolveResult",
                "0xROOT", new Anchor(), null, null, null));
        assertEquals("MISMATCH_DB_PRIVATE", invokePrivate(service, "resolveResult",
                "0xROOT", new Anchor(), "0xDIFFERENT", null, null));
        assertEquals("OK", invokePrivate(service, "resolveResult",
                "0xROOT", new Anchor(), "0xroot", null, null)); // case-insensitive
        assertEquals("MISMATCH_DB_PUBLIC", invokePrivate(service, "resolveResult",
                "0xROOT", new Anchor(), "0xROOT", new Anchor(), "0xWRONG"));
        assertEquals("OK", invokePrivate(service, "resolveResult",
                "0xROOT", new Anchor(), "0xROOT", new Anchor(), "0xROOT"));
    }

    @Test
    void readRootReturnsNullForBlankHash() {
        assertNull(invokePrivate(service, "readRoot", new Anchor(), false));
        assertNull(invokePrivate(service, "readRoot", Anchor.builder().txHash("  ").build(), true));
    }
}
