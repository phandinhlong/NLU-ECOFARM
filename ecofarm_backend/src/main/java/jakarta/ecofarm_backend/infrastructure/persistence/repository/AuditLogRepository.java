package jakarta.ecofarm_backend.infrastructure.persistence.repository;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface AuditLogRepository {
    void persist(AuditLog log);

    AuditLog findById(Long id);

    /** Lịch sử thao tác trên một tập entity (vd. các package của một lô), mới nhất trước. */
    List<AuditLog> findByEntityAndEntityIdInOrderByIdDesc(String entity, Collection<Long> entityIds, int limit);
}
