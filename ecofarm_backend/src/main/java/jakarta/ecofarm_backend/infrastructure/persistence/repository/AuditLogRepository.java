package jakarta.ecofarm_backend.infrastructure.persistence.repository;

import jakarta.ecofarm_backend.common.dto.request.AuditLogCriteria;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface AuditLogRepository {
    void persist(AuditLog log);

    AuditLog findById(Long id);

    List<AuditLog> findByEntityAndEntityIdInOrderByIdDesc(String entity, Collection<Long> entityIds, int limit);

    List<AuditLog> findByEntityAndEntityIdOrderByIdDesc(String entity, Long entityId, int limit);

    List<AuditLog> search(AuditLogCriteria criteria);

    long count(AuditLogCriteria criteria);

    List<String> findDistinctActions();

    List<String> findDistinctEntities();
}
