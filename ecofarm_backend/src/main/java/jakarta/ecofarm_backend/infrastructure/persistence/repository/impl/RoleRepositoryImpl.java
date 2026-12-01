package jakarta.ecofarm_backend.infrastructure.persistence.repository.impl;

import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Role;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.RoleRepository;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Stateless
public class RoleRepositoryImpl implements RoleRepository {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<Role> findByRoleEnum(RoleEnum roleEnum) {
        return this.entityManager.createQuery(
                        """
                        SELECT r
                        FROM Role r
                        WHERE r.roleName = :roleName
                        """, Role.class)
                .setParameter("roleName", roleEnum)
                .getResultStream()
                .findFirst();
    }

    @Override
    public List<Role> findByRoleEnums(Collection<RoleEnum> roleEnums) {
        if (roleEnums == null || roleEnums.isEmpty()) {
            return List.of();
        }
        return this.entityManager.createQuery(
                        "SELECT r FROM Role r WHERE r.roleName IN :roleNames",
                        Role.class)
                .setParameter("roleNames", roleEnums)
                .getResultList();
    }
}
