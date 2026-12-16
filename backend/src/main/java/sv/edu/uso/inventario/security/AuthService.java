package sv.edu.uso.inventario.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.users.models.LoginRequest;
import sv.edu.uso.inventario.users.models.PublicUserDto;
import sv.edu.uso.inventario.users.services.UserService;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;

    @Inject
    SessionService sessions;

    @Inject
    UserService users;

    @ConfigProperty(name = "app.session.secure", defaultValue = "false")
    boolean secureCookie;

    private final Map<String, LoginAttempts> loginAttempts = new ConcurrentHashMap<>();

    public LoginResult login(LoginRequest request) {
        String emailKey = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        LoginAttempts attempts = loginAttempts.get(emailKey);
        if (attempts != null && attempts.lockedUntil().isAfter(Instant.now())) {
            throw invalidCredentials();
        }

        AuthUser user = users.authenticate(emailKey, request.password())
                .orElseThrow(() -> registerFailure(emailKey));
        loginAttempts.remove(emailKey);
        SessionService.SessionTokens tokens = sessions.create(user.user().id);
        return new LoginResult(
                users.toPublicDto(user),
                sessions.sessionCookie(tokens.session(), secureCookie),
                sessions.csrfCookie(tokens.csrf(), secureCookie));
    }

    public AuthUser require(HttpHeaders headers, String... requiredPermissions) {
        return require(headers, false, requiredPermissions);
    }

    public AuthUser requireWrite(HttpHeaders headers, String... requiredPermissions) {
        AuthUser authUser = require(headers, true, requiredPermissions);
        return authUser;
    }

    public void invalidate(HttpHeaders headers) {
        String token = cookieValue(headers, SessionService.SESSION_COOKIE);
        sessions.invalidate(token);
    }

    public jakarta.ws.rs.core.NewCookie expiredSessionCookie() {
        return sessions.expiredSessionCookie(secureCookie);
    }

    public jakarta.ws.rs.core.NewCookie expiredCsrfCookie() {
        return sessions.expiredCsrfCookie(secureCookie);
    }

    private AuthUser require(HttpHeaders headers, boolean write, String... requiredPermissions) {
        String sessionToken = cookieValue(headers, SessionService.SESSION_COOKIE);
        int userId = sessions.userId(sessionToken)
                .orElseThrow(() -> new ApiException(
                        Response.Status.UNAUTHORIZED, "Se requiere una sesión válida."));
        AuthUser user = users.loadAuthUser(userId);

        if (write && !sessions.validateCsrf(
                sessionToken,
                cookieValue(headers, SessionService.CSRF_COOKIE),
                headers.getHeaderString("X-XSRF-TOKEN"))) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "La validación CSRF no es válida.");
        }

        for (String permission : requiredPermissions) {
            if (!user.hasPermission(permission)) {
                throw new ApiException(Response.Status.FORBIDDEN,
                        "No tiene permiso para realizar esta operación.");
            }
        }
        return user;
    }

    private String cookieValue(HttpHeaders headers, String name) {
        Cookie cookie = headers.getCookies().get(name);
        return cookie == null ? null : cookie.getValue();
    }

    private ApiException registerFailure(String email) {
        Instant now = Instant.now();
        LoginAttempts updated = loginAttempts.compute(email, (key, previous) -> {
            if (previous == null || (!previous.lockedUntil().equals(Instant.EPOCH)
                    && previous.lockedUntil().isBefore(now))) {
                return new LoginAttempts(1, Instant.EPOCH);
            }
            int failures = previous.failures() + 1;
            Instant lockUntil = failures >= MAX_FAILED_ATTEMPTS
                    ? now.plusSeconds(15 * 60L)
                    : Instant.EPOCH;
            return new LoginAttempts(failures, lockUntil);
        });
        return invalidCredentials();
    }

    private ApiException invalidCredentials() {
        return new ApiException(Response.Status.UNAUTHORIZED,
                "Correo o contraseña incorrectos.");
    }

    public record LoginResult(
            PublicUserDto user,
            jakarta.ws.rs.core.NewCookie sessionCookie,
            jakarta.ws.rs.core.NewCookie csrfCookie
    ) {
    }

    private record LoginAttempts(int failures, Instant lockedUntil) {
    }
}
