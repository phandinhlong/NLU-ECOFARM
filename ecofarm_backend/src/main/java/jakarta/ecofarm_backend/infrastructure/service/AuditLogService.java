package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.dto.request.AuditLogCriteria;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;

import java.util.Collection;
import java.util.List;

public interface AuditLogService {

    void persist(AuditLog log);

    AuditLog findById(Long id);

    List<AuditLog> findByEntityAndEntityIdIn(String entity, Collection<Long> entityIds, int limit);

    List<AuditLog> findByEntityAndEntityId(String entity, Long entityId, int limit);

    List<AuditLog> search(AuditLogCriteria criteria);

    long count(AuditLogCriteria criteria);

    List<String> findDistinctActions();

    List<String> findDistinctEntities();
}
