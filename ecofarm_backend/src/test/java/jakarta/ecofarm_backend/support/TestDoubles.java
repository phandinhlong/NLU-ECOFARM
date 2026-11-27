package jakarta.ecofarm_backend.support;

import jakarta.ecofarm_backend.infrastructure.security.UserSecurityDetailsPrincipal;
import jakarta.ws.rs.core.SecurityContext;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.security.Principal;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Test-only helpers. The project deliberately uses plain JUnit 5 + JDK dynamic
 * proxies (no Mockito); these centralise the reflection duplicated across the
 * existing test classes (e.g. CatalogActiveUpdateTest.proxy/inject).
 */
public final class TestDoubles {
    private TestDoubles() {
    }

    public static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    public static void inject(Object target, String name, Object value) {
        Field field = findField(target.getClass(), name);
        try {
            field.setAccessible(true);
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new AssertionError("Cannot inject field " + name + " on " + target.getClass(), e);
        }
    }

    public static Object read(Object target, String name) {
        Field field = findField(target.getClass(), name);
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (IllegalAccessException e) {
            throw new AssertionError("Cannot read field " + name + " on " + target.getClass(), e);
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // walk up
            }
        }
        throw new AssertionError("No field " + name + " on " + type);
    }

    /** Invoke a private instance method by name; args are matched by runtime type. */
    @SuppressWarnings("unchecked")
    public static <T> T invokePrivate(Object target, String name, Object... args) {
        Method method = findMethod(target.getClass(), name, args);
        try {
            method.setAccessible(true);
            return (T) method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw sneaky(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Cannot invoke " + name + " on " + target.getClass(), e);
        }
    }

    /** Invoke a private static method by name; args are matched by runtime type. */
    @SuppressWarnings("unchecked")
    public static <T> T invokePrivateStatic(Class<?> type, String name, Object... args) {
        Method method = findMethod(type, name, args);
        try {
            method.setAccessible(true);
            return (T) method.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw sneaky(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Cannot invoke static " + name + " on " + type, e);
        }
    }

    private static Method findMethod(Class<?> type, String name, Object... args) {
        Class<?>[] types = Arrays.stream(args)
                .map(arg -> arg == null ? Object.class : arg.getClass())
                .toArray(Class<?>[]::new);
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length) {
                    continue;
                }
                if (fits(method.getParameterTypes(), types)) {
                    return method;
                }
            }
        }
        throw new AssertionError("No method " + name + " on " + type);
    }

    /** Loose match: primitives vs wrappers and assignability. */
    private static boolean fits(Class<?>[] declared, Class<?>[] actual) {
        for (int i = 0; i < declared.length; i++) {
            Class<?> d = boxed(declared[i]);
            if (actual[i] == Object.class) {
                continue; // null argument: cannot disambiguate overloads, caller's risk
            }
            if (!d.isAssignableFrom(actual[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == boolean.class) return Boolean.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return type;
    }

    /** SecurityContext whose isUserInRole() is a case-sensitive set lookup. */
    public static SecurityContext securityContext(String... roles) {
        Set<String> roleSet = new LinkedHashSet<>(Arrays.asList(roles));
        UserSecurityDetailsPrincipal principal = UserSecurityDetailsPrincipal.builder()
                .id(1L).email("tester@ecofarm.local").roles(roleSet).build();
        return new SecurityContext() {
            @Override public Principal getUserPrincipal() { return principal; }
            @Override public boolean isUserInRole(String role) { return roleSet.contains(role); }
            @Override public boolean isSecure() { return false; }
            @Override public String getAuthenticationScheme() { return "Cookie"; }
        };
    }

    /** SecurityContext with a null principal, for unauthenticated checks. */
    public static SecurityContext anonymousSecurityContext() {
        return new SecurityContext() {
            @Override public Principal getUserPrincipal() { return null; }
            @Override public boolean isUserInRole(String role) { return false; }
            @Override public boolean isSecure() { return false; }
            @Override public String getAuthenticationScheme() { return "Cookie"; }
        };
    }

    /** Rethrow a checked cause from a reflective call without changing its type. */
    public static RuntimeException sneaky(Throwable throwable) {
        if (throwable instanceof RuntimeException runtime) {
            return runtime;
        }
        if (throwable instanceof Error error) {
            throw error;
        }
        return new RuntimeException(throwable);
    }
}
