package sv.edu.uso.inventario.security;

import org.junit.jupiter.api.Test;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.users.models.LoginRequest;
import sv.edu.uso.inventario.users.models.User;
import sv.edu.uso.inventario.users.services.UserService;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    @Test
    void fiveFailedAttemptsBlockFurtherAuthentication() {
        StubUsers users = new StubUsers();
        AuthService auth = service(users);
        for (int i = 0; i < 5; i++) {
            assertEquals(401, assertThrows(ApiException.class,
                    () -> auth.login(new LoginRequest("docente@example.invalid", "incorrecta"))).getStatus());
        }
        assertEquals(401, assertThrows(ApiException.class,
                () -> auth.login(new LoginRequest("docente@example.invalid", "correcta"))).getStatus());
        assertEquals(5, users.calls, "El bloqueo debe detener la validación de contraseñas.");
    }

    @Test
    void successfulLoginResetsPreviousFailures() {
        StubUsers users = new StubUsers();
        AuthService auth = service(users);
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 4; i++) {
                assertThrows(ApiException.class,
                        () -> auth.login(new LoginRequest("docente@example.invalid", "incorrecta")));
            }
            assertEquals("42", auth.login(new LoginRequest("docente@example.invalid", "correcta")).user().id());
        }
    }

    private static AuthService service(StubUsers users) {
        AuthService service = new AuthService();
        service.users = users;
        service.sessions = new SessionService();
        return service;
    }

    private static class StubUsers extends UserService {
        int calls;
        @Override public Optional<AuthUser> authenticate(String email, String password) {
            calls++;
            if (!"correcta".equals(password)) return Optional.empty();
            User user = new User();
            user.id = 42;
            user.firstNames = "Docente";
            user.lastNames = "Prueba";
            user.email = email;
            return Optional.of(new AuthUser(user, List.of(BusinessRole.INSTRUCTOR),
                    Set.of("CONSUMO"), Set.of(1)));
        }
    }
}
