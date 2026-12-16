package sv.edu.uso.inventario.users.repositories;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import sv.edu.uso.inventario.users.models.User;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class UserRepository implements PanacheRepositoryBase<User, Integer> {
    @PersistenceContext
    EntityManager entityManager;

    public Optional<User> findByEmail(String email) {
        return find("lower(email) = ?1", email.toLowerCase(Locale.ROOT)).firstResultOptional();
    }

    public boolean emailExists(String email) {
        return count("lower(email) = ?1", email.toLowerCase(Locale.ROOT)) > 0;
    }

    public boolean usernameExists(String username) {
        return count("lower(username) = ?1", username.toLowerCase(Locale.ROOT)) > 0;
    }

    public void updateLastAccess(int userId) {
        entityManager.createNativeQuery(
                        "UPDATE usuarios SET ultimo_acceso = :accessedAt WHERE id_usuario = :userId")
                .setParameter("accessedAt", Instant.now())
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
