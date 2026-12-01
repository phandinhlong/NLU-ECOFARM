package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.request.AuditLogCriteria;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AuditLogRepository;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Collection;
import java.util.List;

@ApplicationScoped
public class AuditLogServiceImpl implements AuditLogService {

    @Inject
    private AuditLogRepository auditLogRepository;

    @Override
    public void persist(AuditLog log) {
        this.auditLogRepository.persist(log);
    }

    @Override
    public AuditLog findById(Long id) {
        return this.auditLogRepository.findById(id);
    }

    @Override
    public List<AuditLog> findByEntityAndEntityIdIn(String entity, Collection<Long> entityIds, int limit) {
        return this.auditLogRepository.findByEntityAndEntityIdInOrderByIdDesc(entity, entityIds, limit);
    }

    @Override
    public List<AuditLog> findByEntityAndEntityId(String entity, Long entityId, int limit) {
        return this.auditLogRepository.findByEntityAndEntityIdOrderByIdDesc(entity, entityId, limit);
    }

    @Override
    public List<AuditLog> search(AuditLogCriteria criteria) {
        return this.auditLogRepository.search(criteria);
    }

    @Override
    public long count(AuditLogCriteria criteria) {
        return this.auditLogRepository.count(criteria);
    }

    @Override
    public List<String> findDistinctActions() {
        return this.auditLogRepository.findDistinctActions();
    }

    @Override
    public List<String> findDistinctEntities() {
        return this.auditLogRepository.findDistinctEntities();
    }
}
