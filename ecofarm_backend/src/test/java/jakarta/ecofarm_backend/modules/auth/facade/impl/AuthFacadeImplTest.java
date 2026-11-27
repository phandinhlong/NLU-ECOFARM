package jakarta.ecofarm_backend.modules.auth.facade.impl;

import jakarta.ecofarm_backend.common.constant.SecurityConstant;
import jakarta.ecofarm_backend.common.dto.request.LoginRequest;
import jakarta.ecofarm_backend.common.dto.request.SignupRequest;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.ProfileResponse;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.common.exception.JwtInvalidException;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ecofarm_backend.common.util.CurrentUserUtil;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Role;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.infrastructure.security.UserSecurityDetailsPrincipal;
import jakarta.ecofarm_backend.infrastructure.service.JwtService;
import jakarta.ecofarm_backend.infrastructure.service.RoleService;
import jakarta.ecofarm_backend.infrastructure.service.UserService;
import jakarta.ecofarm_backend.infrastructure.service.impl.JwtServiceImpl;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class AuthFacadeImplTest {
    private AuthFacadeImpl facade;
    private User user;
    private Cookie[] cookies;
    private final List<String> cookiesAdded = new ArrayList<>();

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).email("admin@ecofarm.local").fullName("Admin")
                .password(jakarta.ecofarm_backend.common.util.PasswordEncoderUtil.encode("admin123")).isActive(true)
                .roles(Arrays.stream(RoleEnum.values())
                        .<Role>map(r -> Role.builder().roleName(r).build()).toList())
                .build();
        cookies = null;
        cookiesAdded.clear();

        facade = new AuthFacadeImpl();
        inject(facade, "userService", proxy(UserService.class, (p, m, a) -> switch (m.getName()) {
            case "findByEmailAndFetchRoles" -> Optional.of(user);
            case "hasUserByEmail" -> true;
            default -> throw new AssertionError("Unexpected UserService: " + m.getName());
        }));
        inject(facade, "jwtService", proxy(JwtService.class, (p, m, a) -> switch (m.getName()) {
            case "validateToken", "hasTokenType" -> true;
            case "getEmailFromJwtToken" -> user.getEmail();
            case "generateAccessToken", "generateRefreshToken" -> "token-value";
            default -> throw new AssertionError("Unexpected JwtService: " + m.getName());
        }));
        jakarta.ecofarm_backend.common.util.CookieBuilderUtil cookieBuilder =
                new jakarta.ecofarm_backend.common.util.CookieBuilderUtil();
        inject(cookieBuilder, "secure", Boolean.FALSE);
        inject(cookieBuilder, "sameSite", "Lax");
        inject(facade, "cookieBuilder", cookieBuilder);
        inject(facade, "accessMaxAge", 900);
        inject(facade, "refreshMaxAge", 604800);
        inject(facade, "servletResponse", proxy(HttpServletResponse.class, (p, m, a) -> {
            if ("addHeader".equals(m.getName())) cookiesAdded.add(String.valueOf(a[1]));
            return null;
        }));
        inject(facade, "servletRequest", proxy(HttpServletRequest.class, (p, m, a) -> {
            if ("getCookies".equals(m.getName())) return cookies;
            throw new AssertionError("Unexpected HttpServletRequest: " + m.getName());
        }));
        inject(facade, "currentUser", new CurrentUserUtil() {
            @Override
            public UserSecurityDetailsPrincipal get() {
                return UserSecurityDetailsPrincipal.builder().id(1L).email(user.getEmail())
                        .roles(Set.of("ADMIN")).build();
            }
        });
        inject(facade, "roleService", proxy(RoleService.class, (p, m, a) ->
                "findByRoleEnum".equals(m.getName()) ? Optional.of(Role.builder().roleName(RoleEnum.USER).build()) : null));
    }

    @Test
    void loginSetsTwoCookiesForValidCredentials() {
        BaseResponse<Boolean> response = facade.login(new LoginRequest(user.getEmail(), "admin123"));
        assertTrue(response.getData());
        assertEquals(2, cookiesAdded.size());
        assertTrue(cookiesAdded.get(0).contains(SecurityConstant.ACCESS_TOKEN_COOKIE_NAME));
        assertTrue(cookiesAdded.get(1).contains(SecurityConstant.REFRESH_TOKEN_COOKIE_NAME));
    }

    @Test
    void loginRejectsWrongPassword() {
        PermissionDeniedException ex = assertThrows(PermissionDeniedException.class,
                () -> facade.login(new LoginRequest(user.getEmail(), "wrong")));
        assertEquals(ErrorCode.PASSWORD_OR_EMAIL_INVALID.getCode(), ex.getCode());
        assertTrue(cookiesAdded.isEmpty());
    }

    @Test
    void loginRequiresActiveUser() {
        user.setActive(false);
        assertThrows(EntityNotFoundException.class,
                () -> facade.login(new LoginRequest(user.getEmail(), "admin123")));
    }

    @Test
    void refreshWithMissingRefreshCookieIsRejected() {
        cookies = new Cookie[]{new Cookie(SecurityConstant.ACCESS_TOKEN_COOKIE_NAME, "access")};
        assertThrows(JwtInvalidException.class, facade::refreshToken);
    }

    @Test
    void documentsCurrentNpeWhenRequestHasNoCookies() {
        // KNOWN BUG: Arrays.stream(getCookies()) NPEs when the request carries no
        // cookies at all; should surface as JwtInvalidException
        // (modules/auth/facade/impl/AuthFacadeImpl.java:143).
        assertThrows(NullPointerException.class, facade::refreshToken);
    }

    @Test
    void refreshIssuesNewAccessToken() {
        cookies = new Cookie[]{new Cookie(SecurityConstant.REFRESH_TOKEN_COOKIE_NAME, "refresh")};
        assertTrue(facade.refreshToken().getData());
        assertEquals(1, cookiesAdded.size());
        assertTrue(cookiesAdded.get(0).contains(SecurityConstant.ACCESS_TOKEN_COOKIE_NAME));
    }

    @Test
    void profileExposesAFlatRoleListOfAllSixRoles() {
        ProfileResponse profile = facade.findProfile().getData();
        assertEquals(user.getEmail(), profile.getEmail());
        assertEquals(6, profile.getRole().size());
        assertTrue(profile.getRole().contains(RoleEnum.QUALITY_CONTROL));
        assertFalse(profile.getRole().stream().anyMatch(r -> r.name().startsWith("ROLE_")));
    }

    @Test
    void signupRejectsPasswordMismatch() {
        PermissionDeniedException ex = assertThrows(PermissionDeniedException.class, () -> facade.signup(
                new SignupRequest("New", "new@ecofarm.local", "p1", "p2")));
        assertEquals(ErrorCode.PASSWORD_NOT_MATCH.getCode(), ex.getCode());
    }
}
