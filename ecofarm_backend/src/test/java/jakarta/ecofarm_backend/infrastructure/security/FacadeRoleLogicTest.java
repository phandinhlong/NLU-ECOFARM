package jakarta.ecofarm_backend.infrastructure.security;

import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Role;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.modules.batch.facade.impl.BatchFacadeImpl;
import jakarta.ecofarm_backend.modules.event.facade.impl.EventFacadeImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivateStatic;
import static org.junit.jupiter.api.Assertions.*;

/** Backend role-decision characterization: approval scope + static role checks. */
class FacadeRoleLogicTest {

    private final EventFacadeImpl events = new EventFacadeImpl();

    private static UserSecurityDetailsPrincipal principal(long id, RoleEnum... roles) {
        Set<String> roleNames = java.util.Arrays.stream(roles).map(RoleEnum::name).collect(java.util.stream.Collectors.toSet());
        return UserSecurityDetailsPrincipal.builder().id(id).email("u" + id + "@ecofarm.local").roles(roleNames).build();
    }

    private static CultivationEvent eventWithRecorder(Long recorderId, Long pendingApproverId) {
        User recorder = recorderId == null ? null : User.builder().id(recorderId).build();
        User approver = pendingApproverId == null ? null : User.builder().id(pendingApproverId).build();
        return CultivationEvent.builder().recordedBy(recorder).pendingApprover(approver).build();
    }

    private static Integer denialCode(Runnable action) {
        PermissionDeniedException ex = assertThrows(PermissionDeniedException.class, action::run);
        return ex.getCode();
    }

    // ---- approvalScope ----

    @Test
    void cannotSelfApproveEvenAsEngineerOrAssigned() {
        // Recorder == approver id -> always denied, even if principal is the assigned approver.
        CultivationEvent event = eventWithRecorder(5L, 5L);
        Integer code = denialCode(() -> invokePrivate(events, "approvalScope", event, principal(5L, RoleEnum.ENGINEER), true));
        assertEquals(ErrorCode.PERMISSION_DENIED.getCode(), code);
    }

    @Test
    void assignedApproverMayApproveRegardlessOfRole() {
        CultivationEvent event = eventWithRecorder(5L, 9L); // recorder 5, pending approver 9
        assertDoesNotThrow(() -> invokePrivate(events, "approvalScope", event, principal(9L, RoleEnum.USER), false));
    }

    @Test
    void engineerMayApproveWithoutAssignment() {
        CultivationEvent event = eventWithRecorder(5L, null); // no explicit approver
        assertDoesNotThrow(() -> invokePrivate(events, "approvalScope", event, principal(7L, RoleEnum.ENGINEER), false));
    }

    @Test
    void adminOverrideOnlyWhenAllowed() {
        CultivationEvent event = eventWithRecorder(5L, null);

        // Admin override disabled -> denied with approver-specific code.
        assertEquals(ErrorCode.EVENT_APPROVER_NOT_ASSIGNED.getCode(),
                denialCode(() -> invokePrivate(events, "approvalScope", event, principal(7L, RoleEnum.ADMIN), false)));

        // Admin override enabled -> allowed.
        assertDoesNotThrow(() -> invokePrivate(events, "approvalScope", event, principal(7L, RoleEnum.ADMIN), true));
    }

    @Test
    void unrelatedRoleCannotApprove() {
        CultivationEvent event = eventWithRecorder(5L, null);
        for (RoleEnum role : List.of(RoleEnum.FARMER, RoleEnum.PACKER, RoleEnum.QUALITY_CONTROL, RoleEnum.USER)) {
            assertEquals(ErrorCode.EVENT_APPROVER_NOT_ASSIGNED.getCode(),
                    denialCode(() -> invokePrivate(events, "approvalScope", event, principal(7L, role), true)),
                    "role " + role + " must not approve");
        }
    }

    // ---- requireEngineer / requireAdmin ----

    @Test
    void requireEngineerAcceptsOnlyEngineer() {
        assertDoesNotThrow(() -> invokePrivate(events, "requireEngineer", principal(1L, RoleEnum.ENGINEER)));
        assertEquals(ErrorCode.PERMISSION_DENIED.getCode(),
                denialCode(() -> invokePrivate(events, "requireEngineer", principal(1L, RoleEnum.FARMER))));
    }

    @Test
    void requireAdminAcceptsOnlyAdmin() {
        assertDoesNotThrow(() -> invokePrivate(events, "requireAdmin", principal(1L, RoleEnum.ADMIN)));
        assertEquals(ErrorCode.PERMISSION_DENIED.getCode(),
                denialCode(() -> invokePrivate(events, "requireAdmin", principal(1L, RoleEnum.ENGINEER))));
    }

    // ---- BatchFacadeImpl static role checks ----

    @Test
    void batchHasRoleFromPrincipalAndUser() {
        UserSecurityDetailsPrincipal principal = principal(1L, RoleEnum.PACKER, RoleEnum.QUALITY_CONTROL);
        boolean packer = invokePrivateStatic(BatchFacadeImpl.class, "hasRole", principal, RoleEnum.PACKER);
        boolean admin = invokePrivateStatic(BatchFacadeImpl.class, "hasRole", principal, RoleEnum.ADMIN);
        assertTrue(packer);
        assertFalse(admin);

        User user = User.builder()
                .roles(List.of(Role.builder().roleName(RoleEnum.FARMER).build()))
                .build();
        boolean farmer = invokePrivateStatic(BatchFacadeImpl.class, "hasRole", user, RoleEnum.FARMER);
        boolean userAsPacker = invokePrivateStatic(BatchFacadeImpl.class, "hasRole", user, RoleEnum.PACKER);
        assertTrue(farmer);
        assertFalse(userAsPacker);
    }
}
