package sv.edu.uso.inventario.security;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.elytron.security.common.BcryptUtil;

import java.nio.charset.StandardCharsets;

@ApplicationScoped
public class PasswordHasher {
    public String hash(String password) {
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña no puede superar 72 bytes UTF-8.");
        }
        return BcryptUtil.bcryptHash(password);
    }

    public boolean verify(String password, String encoded) {
        if (password == null || encoded == null || encoded.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return false;
        }
        return BcryptUtil.matches(password, encoded);
    }
}
