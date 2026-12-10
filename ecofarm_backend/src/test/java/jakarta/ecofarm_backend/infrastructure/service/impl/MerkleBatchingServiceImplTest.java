package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.service.MerkleBatchingService.BatchResult;
import org.junit.jupiter.api.Test;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MerkleBatchingServiceImplTest {
    private final MerkleBatchingServiceImpl service = new MerkleBatchingServiceImpl();

    private static CultivationEvent event(int seq, String hash) {
        return CultivationEvent.builder().seq(seq).eventHash(hash).build();
    }

    @Test
    void singleEventBatch() {
        List<CultivationEvent> events = List.of(event(1, "hash-1"));
        BatchResult result = service.buildBatch(events, 123L);

        assertEquals(1, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(1, result.toSeq());
        assertEquals(1, result.leafHashes().size());
        assertEquals(result.leafHashes().get(0), result.merkleRoot());
        assertEquals(1, result.proofs().size());
        assertTrue(result.proofs().get(0).isEmpty());
    }

    @Test
    void twoEventsBatch() {
        List<CultivationEvent> events = List.of(event(1, "a"), event(2, "b"));
        BatchResult result = service.buildBatch(events, 7L);

        assertEquals(2, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(2, result.toSeq());
        assertEquals(2, result.leafHashes().size());
        assertEquals(2, result.proofs().size());
        assertEquals(1, result.proofs().get(0).size());
        assertEquals(1, result.proofs().get(1).size());
        assertEquals(result.leafHashes().get(1), result.proofs().get(0).get(0));
        assertEquals(result.leafHashes().get(0), result.proofs().get(1).get(0));
    }

    @Test
    void threeEventsBatch() {
        List<CultivationEvent> events = List.of(event(1, "a"), event(2, "b"), event(3, "c"));
        BatchResult result = service.buildBatch(events, 7L);

        assertEquals(3, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(3, result.toSeq());
        assertEquals(3, result.leafHashes().size());
        assertEquals(3, result.proofs().size());
    }

    @Test
    void tenEventsBatch() {
        List<CultivationEvent> events = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            events.add(event(i, "hash-" + i));
        }
        BatchResult result = service.buildBatch(events, 42L);

        assertEquals(10, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(10, result.toSeq());
        assertEquals(10, result.leafHashes().size());
        assertEquals(10, result.proofs().size());
    }

    @Test
    void hundredEventsBatch() {
        List<CultivationEvent> events = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            events.add(event(i, "hash-" + i));
        }
        BatchResult result = service.buildBatch(events, 999L);

        assertEquals(100, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(100, result.toSeq());
        assertEquals(100, result.leafHashes().size());
        assertEquals(100, result.proofs().size());
    }

    @Test
    void thousandEventsBatch() {
        List<CultivationEvent> events = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            events.add(event(i, "hash-" + i));
        }
        BatchResult result = service.buildBatch(events, 7777L);

        assertEquals(1000, result.count());
        assertEquals(1, result.fromSeq());
        assertEquals(1000, result.toSeq());
        assertEquals(1000, result.leafHashes().size());
        assertEquals(1000, result.proofs().size());
    }

    @Test
    void rootMatchesRebuildFromLeaves() {
        List<CultivationEvent> events = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            events.add(event(i, "hash-" + i));
        }
        BatchResult result = service.buildBatch(events, 42L);
        String rebuiltRoot = rebuildRoot(result.leafHashes());
        assertEquals(result.merkleRoot(), rebuiltRoot);
    }

    @Test
    void allProofsVerifyAgainstRoot() {
        List<CultivationEvent> events = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            events.add(event(i, "hash-" + i));
        }
        BatchResult result = service.buildBatch(events, 1L);

        for (int i = 0; i < result.leafHashes().size(); i++) {
            String leaf = result.leafHashes().get(i);
            List<String> proof = result.proofs().get(i);
            String computedRoot = verifyProof(leaf, proof);
            assertEquals(result.merkleRoot(), computedRoot, "Proof verification failed for index " + i);
        }
    }

    @Test
    void saltChangesRoot() {
        List<CultivationEvent> events = List.of(event(1, "a"), event(2, "b"));
        String salted = service.buildBatch(events, 7L).merkleRoot();
        String unsalted = service.buildBatch(events, null).merkleRoot();
        assertNotEquals(salted, unsalted);
        assertEquals(unsalted, service.buildBatch(events, 0L).merkleRoot());
    }

    @Test
    void reorderedEventsSameSetProduceSameRoot() {
        // Merkle tree with sorted-pair hashing is order-independent for same leaf SET
        List<CultivationEvent> events1 = List.of(event(1, "a"), event(2, "b"));
        List<CultivationEvent> events2 = List.of(event(2, "b"), event(1, "a"));

        String root1 = service.buildBatch(events1, 123L).merkleRoot();
        String root2 = service.buildBatch(events2, 123L).merkleRoot();
        assertEquals(root1, root2, "Same leaf set (diff order) should produce same root with sorted-pair hashing");
    }

    @Test
    void differentEventHashesProduceDifferentRoot() {
        List<CultivationEvent> events1 = List.of(event(1, "a"), event(2, "b"));
        List<CultivationEvent> events2 = List.of(event(1, "x"), event(2, "y"));

        String root1 = service.buildBatch(events1, 123L).merkleRoot();
        String root2 = service.buildBatch(events2, 123L).merkleRoot();
        assertNotEquals(root1, root2);
    }

    @Test
    void emptyEventsThrow() {
        assertThrows(IllegalArgumentException.class, () -> service.buildBatch(List.of(), 1L));
        assertThrows(IllegalArgumentException.class, () -> service.buildBatch(null, 1L));
    }

    @Test
    void nullEventHashTreatedAsEmptyString() {
        BatchResult a = service.buildBatch(List.of(event(1, null)), 1L);
        BatchResult b = service.buildBatch(List.of(event(1, "")), 1L);
        assertEquals(a.merkleRoot(), b.merkleRoot());
        assertEquals(a.leafHashes(), b.leafHashes());
    }

    @Test
    void buildProofInvalidIndexThrows() {
        assertThrows(IndexOutOfBoundsException.class, () -> service.buildProof(-1, List.of("a")));
        assertThrows(IndexOutOfBoundsException.class, () -> service.buildProof(1, List.of("a")));
    }

    // --- verification helpers matching OZ sorted-pair logic ---

    private String verifyProof(String leaf, List<String> proof) {
        String current = leaf;
        for (String sibling : proof) {
            current = Hash.sha3String(minMax(current, sibling));
        }
        return current;
    }

    private String minMax(String a, String b) {
        return a.compareTo(b) <= 0 ? a + b : b + a;
    }

    private String rebuildRoot(List<String> leafHashes) {
        List<String> current = new ArrayList<>(leafHashes);
        while (current.size() > 1) {
            List<String> next = new ArrayList<>();
            for (int i = 0; i < current.size(); i += 2) {
                String left = current.get(i);
                String right = i + 1 < current.size() ? current.get(i + 1) : left;
                next.add(Hash.sha3String(minMax(left, right)));
            }
            current = next;
        }
        return current.get(0);
    }
}
