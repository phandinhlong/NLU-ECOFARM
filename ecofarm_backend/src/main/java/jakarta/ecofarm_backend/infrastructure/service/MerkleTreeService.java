package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;

import java.util.List;

/**
 * Dựng cây Merkle từ danh sách sự kiện canh tác đã xác thực (FR-PCK-002).
 */
public interface MerkleTreeService {

    record MerkleResult(String merkleRoot, List<String> leafHashes, String leavesJson) {
    }

    /**
     * Dựng cây Merkle từ {@code events}; ném {@link IllegalArgumentException}
     * nếu danh sách rỗng.
     *
     * @param saltEnc salt của lô, {@code null} thì dùng {@code "0"}
     */
    MerkleResult buildTree(Long saltEnc, List<CultivationEvent> events);
}
