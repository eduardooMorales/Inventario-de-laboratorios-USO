package sv.edu.uso.inventario.security;

import io.quarkus.elytron.security.common.BcryptUtil;

import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class PasswordHashCli {
    private PasswordHashCli() {
    }

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Ejecuta esta utilidad desde una terminal interactiva.");
        }
        char[] password = console.readPassword("Nueva contraseña: ");
        char[] confirmation = console.readPassword("Confirma la contraseña: ");
        if (password == null || confirmation == null
                || !MessageDigest.isEqual(
                        new String(password).getBytes(StandardCharsets.UTF_8),
                        new String(confirmation).getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Las contraseñas no coinciden.");
        }
        if (password.length < 10
                || new String(password).getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "La contraseña debe tener al menos 10 caracteres y máximo 72 bytes UTF-8.");
        }
        console.printf("%s%n", BcryptUtil.bcryptHash(new String(password)));
        java.util.Arrays.fill(password, '\0');
        java.util.Arrays.fill(confirmation, '\0');
    }
}
