package sv.edu.uso.inventario.security;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

public enum BusinessRole {
    ADMIN("Administrador"),
    INSTRUCTOR("Instructor"),
    ENCARGADO_INVENTARIO("Encargado de inventario"),
    AUDITOR("Auditor");

    private final String databaseName;

    BusinessRole(String databaseName) {
        this.databaseName = databaseName;
    }

    public String databaseName() {
        return databaseName;
    }

    public static Optional<BusinessRole> fromDatabaseName(String value) {
        String normalized = normalize(value);
        return switch (normalized) {
            case "ADMIN", "ADMINISTRADOR" -> Optional.of(ADMIN);
            case "INSTRUCTOR" -> Optional.of(INSTRUCTOR);
            case "ENCARGADO_INVENTARIO", "ENCARGADO_DE_INVENTARIO" ->
                    Optional.of(ENCARGADO_INVENTARIO);
            case "AUDITOR" -> Optional.of(AUDITOR);
            default -> Optional.empty();
        };
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return ascii.trim().replaceAll("[\\s-]+", "_").toUpperCase(Locale.ROOT);
    }
}
