package sv.edu.uso.inventario.security;

import jakarta.ws.rs.core.NewCookie;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionServiceTest {
    @Test
    void bindsCsrfTokenToSessionAndInvalidatesSession() {
        SessionService sessions = new SessionService();
        SessionService.SessionTokens tokens = sessions.create(42);

        assertEquals(42, sessions.userId(tokens.session()).orElseThrow());
        assertTrue(sessions.validateCsrf(tokens.session(), tokens.csrf(), tokens.csrf()));
        assertFalse(sessions.validateCsrf(tokens.session(), "other", tokens.csrf()));

        sessions.invalidate(tokens.session());
        assertTrue(sessions.userId(tokens.session()).isEmpty());
    }

    @Test
    void createsFreshSessionAndCsrfTokensForEachLogin() {
        SessionService sessions = new SessionService();
        SessionService.SessionTokens first = sessions.create(42);
        SessionService.SessionTokens second = sessions.create(42);

        assertNotEquals(first.session(), second.session());
        assertNotEquals(first.csrf(), second.csrf());
    }

    @Test
    void cookiesUseRequiredPathsSecurityAndLifetime() {
        SessionService sessions = new SessionService();
        var sessionCookie = sessions.sessionCookie("session", false);
        var csrfCookie = sessions.csrfCookie("csrf", false);
        var secureSessionCookie = sessions.sessionCookie("session", true);

        assertEquals("/api", sessionCookie.getPath());
        assertTrue(sessionCookie.isHttpOnly());
        assertFalse(sessionCookie.isSecure());
        assertEquals(NewCookie.SameSite.LAX, sessionCookie.getSameSite());
        assertEquals(8 * 60 * 60, sessionCookie.getMaxAge());

        assertEquals("/", csrfCookie.getPath());
        assertFalse(csrfCookie.isHttpOnly());
        assertFalse(csrfCookie.isSecure());
        assertEquals(NewCookie.SameSite.LAX, csrfCookie.getSameSite());
        assertEquals(8 * 60 * 60, csrfCookie.getMaxAge());
        assertNull(csrfCookie.getDomain());

        assertTrue(secureSessionCookie.isSecure());
    }

    @Test
    void logoutCookiesExpireWithTheOriginalPaths() {
        SessionService sessions = new SessionService();

        var sessionCookie = sessions.expiredSessionCookie(false);
        var csrfCookie = sessions.expiredCsrfCookie(false);

        assertEquals("/api", sessionCookie.getPath());
        assertEquals(0, sessionCookie.getMaxAge());
        assertEquals("/", csrfCookie.getPath());
        assertEquals(0, csrfCookie.getMaxAge());
    }
}
