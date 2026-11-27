package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;

import java.util.Collection;
import java.util.List;

public interface AuditLogService {

    void persist(AuditLog log);

    AuditLog findById(Long id);

    List<AuditLog> findByEntityAndEntityIdIn(String entity, Collection<Long> entityIds, int limit);
}
