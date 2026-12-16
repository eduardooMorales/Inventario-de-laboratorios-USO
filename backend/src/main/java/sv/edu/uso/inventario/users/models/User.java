package sv.edu.uso.inventario.users.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "usuarios")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    public Integer id;

    @Column(name = "nombres", nullable = false, length = 100)
    public String firstNames;

    @Column(name = "apellidos", nullable = false, length = 100)
    public String lastNames;

    @Column(name = "correo", nullable = false, length = 150)
    public String email;

    @Column(name = "username", nullable = false, length = 60)
    public String username;

    @Column(name = "password_hash", length = 255)
    public String passwordHash;

    @Column(name = "foto_perfil", columnDefinition = "text")
    public String photoUrl;

    @Column(name = "estado", nullable = false)
    public boolean active = true;

    @Column(name = "ultimo_acceso")
    public Instant lastAccess;

    @Column(name = "fecha_creacion", nullable = false)
    public Instant createdAt;
}
