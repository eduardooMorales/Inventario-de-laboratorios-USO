package sv.edu.uso.inventario.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class SessionService {
    public static final String SESSION_COOKIE = "INVENTARIO_SESSION";
    public static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final Duration SESSION_TTL = Duration.ofHours(8);

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    public SessionTokens create(int userId) {
        byte[] sessionBytes = new byte[32];
        byte[] csrfBytes = new byte[32];
        secureRandom.nextBytes(sessionBytes);
        secureRandom.nextBytes(csrfBytes);

        String sessionToken = Base64.getUrlEncoder().withoutPadding().encodeToString(sessionBytes);
        String csrfToken = Base64.getUrlEncoder().withoutPadding().encodeToString(csrfBytes);
        sessions.put(sessionToken, new Session(userId, csrfToken, Instant.now().plus(SESSION_TTL)));
        return new SessionTokens(sessionToken, csrfToken);
    }

    public Optional<Integer> userId(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Session session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(session.expiresAt())) {
            sessions.remove(token, session);
            return Optional.empty();
        }
        return Optional.of(session.userId());
    }

    public boolean validateCsrf(String sessionToken, String cookieToken, String headerToken) {
        if (sessionToken == null || cookieToken == null || headerToken == null
                || !MessageDigest.isEqual(cookieToken.getBytes(), headerToken.getBytes())) {
            return false;
        }
        Session session = sessions.get(sessionToken);
        return session != null && MessageDigest.isEqual(
                session.csrfToken().getBytes(), headerToken.getBytes());
    }

    public void invalidate(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public NewCookie sessionCookie(String value, boolean secure) {
        return new NewCookie.Builder(SESSION_COOKIE)
                .value(value)
                .path("/api")
                .maxAge((int) SESSION_TTL.toSeconds())
                .httpOnly(true)
                .secure(secure)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }

    public NewCookie csrfCookie(String value, boolean secure) {
        return new NewCookie.Builder(CSRF_COOKIE)
                .value(value)
                .path("/")
                .maxAge((int) SESSION_TTL.toSeconds())
                .httpOnly(false)
                .secure(secure)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }

    public NewCookie expiredSessionCookie(boolean secure) {
        return new NewCookie.Builder(SESSION_COOKIE)
                .value("")
                .path("/api")
                .maxAge(0)
                .httpOnly(true)
                .secure(secure)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }

    public NewCookie expiredCsrfCookie(boolean secure) {
        return new NewCookie.Builder(CSRF_COOKIE)
                .value("")
                .path("/")
                .maxAge(0)
                .httpOnly(false)
                .secure(secure)
                .sameSite(NewCookie.SameSite.LAX)
                .build();
    }

    public record SessionTokens(String session, String csrf) {
    }

    private record Session(int userId, String csrfToken, Instant expiresAt) {
    }
}
