package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService.MerkleResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MerkleTreeServiceImplTest {
    private final MerkleTreeServiceImpl service = new MerkleTreeServiceImpl();

    private static CultivationEvent event(int seq, String hash) {
        return CultivationEvent.builder().seq(seq).eventHash(hash).build();
    }

    @Test
    void singleLeafRootEqualsLeafHash() {
        MerkleResult result = service.buildTree(123L, List.of(event(1, "hash-1")));
        assertEquals(1, result.leafHashes().size());
        assertEquals(result.leafHashes().get(0), result.merkleRoot());
        assertTrue(result.merkleRoot().startsWith("0x"));
        assertEquals(66, result.merkleRoot().length());
    }

    @Test
    void buildIsDeterministicForSameInput() {
        List<CultivationEvent> events = List.of(event(1, "a"), event(2, "b"), event(3, "c"));
        MerkleResult first = service.buildTree(7L, events);
        MerkleResult second = service.buildTree(7L, events);
        assertEquals(first.merkleRoot(), second.merkleRoot());
        assertEquals(first.leafHashes(), second.leafHashes());
        assertEquals(first.leavesJson(), second.leavesJson());
    }

    @Test
    void saltAndOrderChangeRoot() {
        List<CultivationEvent> events = List.of(event(1, "a"), event(2, "b"));
        String salted = service.buildTree(7L, events).merkleRoot();
        String unsalted = service.buildTree(null, events).merkleRoot();
        String reordered = service.buildTree(7L, List.of(event(2, "b"), event(1, "a"))).merkleRoot();
        assertNotEquals(salted, unsalted);
        assertNotEquals(salted, reordered);
        assertEquals(unsalted, service.buildTree(0L, events).merkleRoot()); // null salt => "0"
    }

    @Test
    void oddLeafCountDuplicatesLastLeaf() {
        MerkleResult two = service.buildTree(1L, List.of(event(1, "a"), event(2, "b")));
        MerkleResult three = service.buildTree(1L, List.of(event(1, "a"), event(2, "b"), event(2, "b")));
        // third leaf duplicates the second one's (seq,hash) so both trees share the same leaves
        assertEquals(3, three.leafHashes().size());
        assertEquals(two.leafHashes().get(0), three.leafHashes().get(0));
        assertEquals(two.leafHashes().get(1), three.leafHashes().get(1));
        assertEquals(three.leafHashes().get(1), three.leafHashes().get(2));
    }

    @Test
    void emptyEventsThrow() {
        assertThrows(IllegalArgumentException.class, () -> service.buildTree(null, List.of()));
    }

    @Test
    void nullEventHashTreatedAsEmptyString() {
        MerkleResult a = service.buildTree(1L, List.of(event(1, null)));
        MerkleResult b = service.buildTree(1L, List.of(event(1, "")));
        assertEquals(a.merkleRoot(), b.merkleRoot());
    }
}
