package jakarta.ecofarm_backend.common.anotation;

import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.modules.acttachment.EventAttachmentResource;
import jakarta.ecofarm_backend.modules.auth.AuthResource;
import jakarta.ecofarm_backend.modules.batch.BatchResource;
import jakarta.ecofarm_backend.modules.blockchain.BlockchainResource;
import jakarta.ecofarm_backend.modules.blockchain.VerificationResource;
import jakarta.ecofarm_backend.modules.catalog.rest.CertificateResource;
import jakarta.ecofarm_backend.modules.catalog.rest.GreenhouseResource;
import jakarta.ecofarm_backend.modules.catalog.rest.VarietyResource;
import jakarta.ecofarm_backend.modules.event.BatchEventResource;
import jakarta.ecofarm_backend.modules.event.BatchTaskResource;
import jakarta.ecofarm_backend.modules.event.EventReviewResource;
import jakarta.ecofarm_backend.modules.event.TaskResource;
import jakarta.ecofarm_backend.modules.packaging.PackagingResource;
import jakarta.ecofarm_backend.modules.user.UserResource;
import jakarta.ecofarm_backend.modules.ver.ProofBundleResource;
import jakarta.ecofarm_backend.modules.ver.PublicTraceResource;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RequireRolesAuditTest {
    private static final List<Class<?>> RESOURCES = List.of(
            EventAttachmentResource.class, AuthResource.class, BatchResource.class,
            BlockchainResource.class, VerificationResource.class,
            CertificateResource.class, GreenhouseResource.class, VarietyResource.class,
            BatchEventResource.class, BatchTaskResource.class, EventReviewResource.class,
            TaskResource.class, PackagingResource.class, UserResource.class,
            ProofBundleResource.class, PublicTraceResource.class);

    private static final Set<String> KNOWN_ROLES = Arrays.stream(RoleEnum.values())
            .map(Enum::name).collect(Collectors.toSet());

    private record Entry(String location, Set<String> roles, boolean requireAll) {
    }

    private static List<Entry> allDeclarations() {
        List<Entry> entries = new java.util.ArrayList<>();
        for (Class<?> resource : RESOURCES) {
            RequireRoles onClass = resource.getAnnotation(RequireRoles.class);
            if (onClass != null) {
                entries.add(new Entry(resource.getSimpleName() + " (class)",
                        new LinkedHashSet<>(Arrays.asList(onClass.value())), onClass.requireAll()));
            }
            for (Method method : resource.getDeclaredMethods()) {
                RequireRoles onMethod = method.getAnnotation(RequireRoles.class);
                if (onMethod != null) {
                    entries.add(new Entry(resource.getSimpleName() + "." + method.getName(),
                            new LinkedHashSet<>(Arrays.asList(onMethod.value())), onMethod.requireAll()));
                }
            }
        }
        return entries;
    }

    @Test
    void everyDeclaredRoleIsAKnownEnumConstant() {
        List<Entry> entries = allDeclarations();
        assertFalse(entries.isEmpty(), "expected @RequireRoles declarations to audit");
        for (Entry entry : entries) {
            for (String role : entry.roles()) {
                assertTrue(KNOWN_ROLES.contains(role),
                        entry.location() + " declares unknown role " + role);
                assertFalse(role.startsWith("ROLE_"),
                        entry.location() + " uses servlet-style ROLE_ prefix");
            }
        }
    }

    @Test
    void requireAllIsNeverUsedInProduction() {
        // Characterization: the option exists in RequireRoles.java:22 but no
        // endpoint uses it, which is why the filter's bug is currently latent.
        Set<String> withRequireAll = allDeclarations().stream()
                .filter(Entry::requireAll).map(Entry::location)
                .collect(Collectors.toCollection(TreeSet::new));
        assertTrue(withRequireAll.isEmpty(), "unexpected requireAll usage: " + withRequireAll);
    }

    @Test
    void noEndpointDeclaresAnEmptyRoleList() {
        // An empty list is interpreted as "deny" by RoleAuthorizationFilter but
        // "allow any authenticated" by RequireRolesInterceptor (known divergence).
        assertTrue(allDeclarations().stream().noneMatch(e -> e.roles().isEmpty()));
    }

    @Test
    void allSixRolesAreActuallyUsed() {
        Set<String> used = allDeclarations().stream()
                .flatMap(e -> e.roles().stream()).collect(Collectors.toSet());
        assertEquals(new TreeSet<>(KNOWN_ROLES), new TreeSet<>(used),
                "every role in RoleEnum should appear in at least one @RequireRoles");
    }
}
