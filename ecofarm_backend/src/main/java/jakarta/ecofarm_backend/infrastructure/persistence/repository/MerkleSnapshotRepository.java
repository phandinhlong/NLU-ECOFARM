package jakarta.ecofarm_backend.infrastructure.persistence.repository;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;

import java.util.List;
import java.util.Optional;

public interface MerkleSnapshotRepository {
    void persist(MerkleSnapshot snapshot);

    MerkleSnapshot findById(Long id);

    List<MerkleSnapshot> findAll();

    MerkleSnapshot findByBatchId(Long batchId);

    Optional<MerkleSnapshot> findLatestByBatchId(Long batchId);

    MerkleSnapshot findByBatchIdAndMerkleRoot(Long batchId, String merkleRoot);

}
