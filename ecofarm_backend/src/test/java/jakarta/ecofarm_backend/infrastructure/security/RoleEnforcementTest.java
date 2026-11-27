package jakarta.ecofarm_backend.infrastructure.security;

import jakarta.ecofarm_backend.common.anotation.RequireRoles;
import jakarta.ecofarm_backend.common.anotation.interceptor.RequireRolesInterceptor;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.SecurityContext;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Set;

import static jakarta.ecofarm_backend.support.TestDoubles.anonymousSecurityContext;
import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static jakarta.ecofarm_backend.support.TestDoubles.securityContext;
import static org.junit.jupiter.api.Assertions.*;

class RoleEnforcementTest {

    @RequireRoles({"ADMIN", "ENGINEER"})
    static final class AnnotatedResource {
        void method() {
        }

        @RequireRoles(value = {"FARMER", "ENGINEER"}, requireAll = true)
        void requireAllMethod() {
        }

        @RequireRoles({})
        void emptyMethod() {
        }
    }

    private static Method method(String name) throws Exception {
        return AnnotatedResource.class.getDeclaredMethod(name);
    }

    private static ContainerRequestContext request(SecurityContext security, Method method) {
        ResourceInfo info = proxy(ResourceInfo.class, (p, m, a) -> switch (m.getName()) {
            case "getResourceMethod" -> method;
            case "getResourceClass" -> AnnotatedResource.class;
            default -> throw new AssertionError("Unexpected ResourceInfo call: " + m.getName());
        });
        return proxy(ContainerRequestContext.class, (p, m, a) -> {
            if ("getSecurityContext".equals(m.getName())) return security;
            throw new AssertionError("Unexpected request call: " + m.getName());
        });
    }

    private static RoleAuthorizationFilter filter(Method method) {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        ResourceInfo info = proxy(ResourceInfo.class, (p, m, a) -> switch (m.getName()) {
            case "getResourceMethod" -> method;
            case "getResourceClass" -> AnnotatedResource.class;
            default -> throw new AssertionError("Unexpected: " + m.getName());
        });
        inject(filter, "resourceInfo", info);
        return filter;
    }

    // ---- UserSecurityDetailsPrincipal ----

    @Test
    void principalHasRoleIsExactAndCaseSensitive() {
        UserSecurityDetailsPrincipal principal = UserSecurityDetailsPrincipal.builder()
                .id(1L).email("a@b.c").roles(Set.of("ADMIN", "ENGINEER")).build();
        assertTrue(principal.hasRole("ADMIN"));
        assertTrue(principal.hasRole("ENGINEER"));
        assertFalse(principal.hasRole("FARMER"));
        assertFalse(principal.hasRole("admin")); // no ROLE_ prefix, no case folding
        assertEquals("a@b.c", principal.getName());
    }

    @Test
    void securityContextDoubleUsesPlainEnumNames() {
        SecurityContext context = securityContext("PACKER");
        assertTrue(context.isUserInRole("PACKER"));
        assertFalse(context.isUserInRole("ROLE_PACKER"));
        assertEquals("Cookie", context.getAuthenticationScheme());
    }

    // ---- RoleAuthorizationFilter ----

    @Test
    void filterAllowsAnyMatchingRole() throws Exception {
        assertDoesNotThrow(() -> filter(method("method")).filter(request(securityContext("ENGINEER"), method("method"))));
    }

    @Test
    void filterDeniesUnlistedRole() throws Exception {
        PermissionDeniedException ex = assertThrows(PermissionDeniedException.class,
                () -> filter(method("method")).filter(request(securityContext("FARMER"), method("method"))));
        assertEquals(ErrorCode.PERMISSION_DENIED.getCode(), ex.getCode());
    }

    @Test
    void filterDeniesUnauthenticatedContext() throws Exception {
        assertThrows(PermissionDeniedException.class,
                () -> filter(method("method")).filter(request(anonymousSecurityContext(), method("method"))));
    }

    @Test
    void documentsFilterIgnoresRequireAll() throws Exception {
        // KNOWN BUG: the JAX-RS filter only does ANY-match, so a method annotated
        // requireAll=true is still reachable with just one of the roles. The CDI
        // interceptor below does honour requireAll (RoleAuthorizationFilter.java:36-41
        // vs RequireRolesInterceptor.java:56-62).
        assertDoesNotThrow(() -> filter(method("requireAllMethod"))
                .filter(request(securityContext("FARMER"), method("requireAllMethod"))));
    }

    @Test
    void documentsFilterDeniesEmptyRoleListWhileInterceptorAllowsIt() throws Exception {
        // KNOWN BUG: divergent empty-array semantics between the two enforcers
        // (RoleAuthorizationFilter.java:41 vs RequireRolesInterceptor.java:52-54).
        assertThrows(PermissionDeniedException.class, () -> filter(method("emptyMethod"))
                .filter(request(securityContext("ADMIN"), method("emptyMethod"))));
    }

    // ---- RequireRolesInterceptor ----

    private static Object[] proceed;

    private static RequireRolesInterceptor interceptor(SecurityContext security) {
        RequireRolesInterceptor interceptor = new RequireRolesInterceptor();
        inject(interceptor, "securityContext", security);
        return interceptor;
    }

    private static jakarta.interceptor.InvocationContext invokeContext(Method method) {
        proceed = new Object[]{"proceeded"};
        return proxy(jakarta.interceptor.InvocationContext.class, (p, m, a) -> switch (m.getName()) {
            case "getMethod" -> method;
            case "proceed" -> proceed[0];
            default -> throw new AssertionError("Unexpected InvocationContext: " + m.getName());
        });
    }

    @Test
    void interceptorAllowsMatchingPrincipalAndProceeds() throws Exception {
        Object result = interceptor(securityContext("ADMIN")).manage(invokeContext(method("method")));
        assertEquals("proceeded", result);
    }

    @Test
    void interceptorRejectsAuthenticatedButWrongRole() throws Exception {
        Method method = method("method");
        assertThrows(ForbiddenException.class,
                () -> interceptor(securityContext("FARMER")).manage(invokeContext(method)));
    }

    @Test
    void interceptorRejectsUnauthenticatedPrincipal() throws Exception {
        Method method = method("method");
        assertThrows(NotAuthorizedException.class,
                () -> interceptor(anonymousSecurityContext()).manage(invokeContext(method)));
    }

    @Test
    void interceptorHonoursRequireAll() throws Exception {
        Method all = method("requireAllMethod");
        assertThrows(ForbiddenException.class,
                () -> interceptor(securityContext("FARMER")).manage(invokeContext(all)));
        assertEquals("proceeded", interceptor(securityContext("FARMER", "ENGINEER"))
                .manage(invokeContext(all)));
    }

    @Test
    void interceptorAllowsEmptyRoleList() throws Exception {
        assertEquals("proceeded", interceptor(securityContext("FARMER"))
                .manage(invokeContext(method("emptyMethod"))));
    }
}
