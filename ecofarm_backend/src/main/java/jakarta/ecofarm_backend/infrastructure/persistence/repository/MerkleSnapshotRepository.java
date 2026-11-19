package jakarta.ecofarm_backend.infrastructure.persistence.repository;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;

import java.util.List;

public interface MerkleSnapshotRepository {
    void persist(MerkleSnapshot snapshot);

    void updateLeavesJson(Long snapshotId, String leavesJson);

    MerkleSnapshot findById(Long id);

    List<MerkleSnapshot> findAll();

    MerkleSnapshot findByBatchId(Long batchId);

    /**
     * Tìm snapshot theo đúng root trong token QR. Tem đã ký phải xác thực với
     * snapshot mà nó được ký, không tự động dùng snapshot mới nhất.
     */
    MerkleSnapshot findByBatchIdAndMerkleRoot(Long batchId, String merkleRoot);

}
