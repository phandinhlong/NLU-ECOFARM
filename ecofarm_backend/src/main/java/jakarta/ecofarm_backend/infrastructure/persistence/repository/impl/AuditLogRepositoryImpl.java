package jakarta.ecofarm_backend.infrastructure.persistence.repository.impl;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AuditLogRepository;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.Collection;
import java.util.List;


@Stateless
public class AuditLogRepositoryImpl implements AuditLogRepository {

    @PersistenceContext
    private EntityManager em;

    public void persist(AuditLog log) {
        em.persist(log);
    }

    public AuditLog findById(Long id) {
        return em.find(AuditLog.class, id);
    }

    @Override
    public List<AuditLog> findByEntityAndEntityIdInOrderByIdDesc(String entity, Collection<Long> entityIds, int limit) {
        if (entityIds == null || entityIds.isEmpty()) {
            return List.of();
        }
        return em.createQuery(
                        "select a from AuditLog a left join fetch a.actor "
                                + "where a.entity = :entity and a.entityId in :entityIds "
                                + "order by a.id desc",
                        AuditLog.class)
                .setParameter("entity", entity)
                .setParameter("entityIds", entityIds)
                .setMaxResults(limit)
                .getResultList();
    }
}
