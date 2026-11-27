package jakarta.ecofarm_backend.infrastructure.persistence.repository;

import jakarta.ecofarm_backend.common.dto.request.PageCriteria;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.BatchAssignment;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;

import java.util.List;
import java.util.Map;

public interface BatchRepository {

    List<Batch> findPage(PageCriteria criteria);

    /**
     * Danh sách lô đã xuất ra thị trường (đã kích hoạt/xuất tem): ACTIVE + SHIPPED,
     * lọc theo mã lô, phân trang theo con trỏ id giảm dần.
     */
    List<Batch> findExportedPage(String batchCodeKeyword, Long lastIndex, int limit);

    Batch findById(Long id);

    /**
     * Lấy lô gắn với một Merkle snapshot (dùng khi anchor đã CONFIRMED để
     * chuyển lô ANCHORING -> ACTIVE mà không phụ thuộc lazy loading).
     */
    Batch findBySnapshotId(Long snapshotId);

    Batch findByBatchCode(String batchCode);

    Batch save(Batch batch);

    Boolean existsByBatchCode(String batchCode);

    Long countEvents(Long batchId);

    Long findPollinationDate(Long batchId);

    Map<Long, Long> findPollinationDates(List<Long> batchIds);

    List<BatchAssignment> findAssignments(Long batchId);

    Map<Long, Long> countAssignmentsByBatchIds(List<Long> batchIds);

    Boolean isAssigned(Long batchId, Long userId);

    List<User> findAssignedWorkerPage(Long batchId, Long lastIndex, int limit);

    List<Long> findAssignedUserIds(Long batchId);

    void removeAssignments(Long batchId, List<Long> userIds);

    void persistAssignment(BatchAssignment assignment);

    Boolean isOwnerBatch(Long batchId, Long id);
}
