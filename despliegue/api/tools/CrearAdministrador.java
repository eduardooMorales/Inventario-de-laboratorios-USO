import io.quarkus.elytron.security.common.BcryptUtil;
import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.Arrays;
import java.util.Locale;

public class CrearAdministrador {
    private static String field(Console console, String label, String fallback, int max) {
        String input = console.readLine("%s [%s]: ", label, fallback);
        if (input == null) throw new IllegalArgumentException("Operación cancelada.");
        input = input.isBlank() ? fallback : input.trim();
        if (input.isBlank() || input.length() > max) throw new IllegalArgumentException("Campo inválido: " + label);
        return input;
    }
    public static void main(String[] args) {
        char[] password = null, confirmation = null;
        try {
            Console console = System.console();
            if (console == null) throw new IllegalArgumentException("Usa una terminal interactiva sin -T.");
            try (Connection db = DriverManager.getConnection(System.getenv("DB_URL"),System.getenv("DB_USERNAME"),System.getenv("DB_PASSWORD"))) {
                try (var statement = db.createStatement(); var rows = statement.executeQuery("SELECT count(*) FROM usuarios_roles ur JOIN roles r USING(id_rol) WHERE r.nombre='Administrador'")) {
                    rows.next();
                    if (rows.getInt(1)>0) { console.printf("Ya existe un administrador. No se realizaron cambios.%n"); return; }
                }
                String first = field(console,"Nombres","Administrador",100);
                String last = field(console,"Apellidos","Laboratorios",100);
                String email = field(console,"Correo","admin@usonsonate.edu.sv",150).toLowerCase(Locale.ROOT);
                if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalArgumentException("Correo inválido.");
                password = console.readPassword("Contraseña nueva de la aplicación: ");
                confirmation = console.readPassword("Repite la contraseña: ");
                if (password==null || confirmation==null) throw new IllegalArgumentException("Operación cancelada.");
                byte[] encoded = new String(password).getBytes(StandardCharsets.UTF_8);
                byte[] encodedConfirmation = new String(confirmation).getBytes(StandardCharsets.UTF_8);
                try {
                    if (password.length<10 || encoded.length>72 || !MessageDigest.isEqual(encoded,encodedConfirmation))
                        throw new IllegalArgumentException("Usa mínimo 10 caracteres, máximo 72 bytes y confirma la misma contraseña.");
                } finally { Arrays.fill(encoded,(byte)0); Arrays.fill(encodedConfirmation,(byte)0); }
                String hash = BcryptUtil.bcryptHash(new String(password));
                db.setAutoCommit(false);
                try {
                    try (var statement=db.createStatement()) {
                        statement.execute("SET LOCAL ROLE inventario_owner");
                        statement.execute("LOCK TABLE usuarios IN EXCLUSIVE MODE");
                        try (var rows=statement.executeQuery("SELECT count(*) FROM usuarios_roles ur JOIN roles r USING(id_rol) WHERE r.nombre='Administrador'")) {
                            rows.next(); if(rows.getInt(1)>0) throw new IllegalArgumentException("Ya existe un administrador.");
                        }
                        try (var rows=statement.executeQuery("SELECT count(*) FROM laboratorios WHERE estado=true")) {
                            rows.next(); if(rows.getInt(1)!=4) throw new IllegalArgumentException("Se requieren cuatro laboratorios activos.");
                        }
                        try (var rows=statement.executeQuery("SELECT count(*) FROM roles WHERE nombre='Administrador' AND estado=true")) {
                            rows.next(); if(rows.getInt(1)!=1) throw new IllegalArgumentException("Falta el rol Administrador.");
                        }
                    }
                    int id;
                    try (var statement=db.prepareStatement("INSERT INTO usuarios(nombres,apellidos,correo,username,password_hash,estado) VALUES(?,?,?,'administrador',?,true) RETURNING id_usuario")) {
                        statement.setString(1,first); statement.setString(2,last); statement.setString(3,email); statement.setString(4,hash);
                        try(var rows=statement.executeQuery()) { rows.next(); id=rows.getInt(1); }
                    }
                    try(var statement=db.prepareStatement("INSERT INTO usuarios_roles SELECT ?,id_rol FROM roles WHERE nombre='Administrador' AND estado=true")) {
                        statement.setInt(1,id); statement.executeUpdate();
                    }
                    try(var statement=db.prepareStatement("INSERT INTO usuarios_laboratorios(id_usuario,id_laboratorio) SELECT ?,id_laboratorio FROM laboratorios WHERE estado=true")) {
                        statement.setInt(1,id); statement.executeUpdate();
                    }
                    db.commit(); console.printf("Administrador creado: %s. Asignado a los cuatro laboratorios.%n",email);
                } catch(Exception error) { db.rollback(); throw error; }
            }
        } catch(Exception error) {
            // No imprimir mensajes JDBC que puedan revelar datos privados o contraseñas.
            System.err.println(error instanceof IllegalArgumentException ? error.getMessage() : "No se pudo crear el administrador. Revisa el estado de la base y la configuración.");
            System.exit(1);
        } finally {
            if(password!=null) Arrays.fill(password,'\0');
            if(confirmation!=null) Arrays.fill(confirmation,'\0');
        }
    }
}
