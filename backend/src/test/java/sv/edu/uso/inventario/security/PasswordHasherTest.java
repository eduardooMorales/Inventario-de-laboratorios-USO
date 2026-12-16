package sv.edu.uso.inventario.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void verifiesBcryptHashWithoutAcceptingAnotherPassword() {
        String hash = hasher.hash("safe-test-password");

        assertTrue(hash.startsWith("$2"));
        assertTrue(hasher.verify("safe-test-password", hash));
        assertFalse(hasher.verify("different-password", hash));
    }

    @Test
    void rejectsPasswordsLongerThanBcryptByteLimit() {
        String longPassword = "á".repeat(37);

        assertFalse(hasher.verify(longPassword, "$2a$10$invalid"));
    }
}
