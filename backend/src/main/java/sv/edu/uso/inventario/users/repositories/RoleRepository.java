package sv.edu.uso.inventario.users.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.security.BusinessRole;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class RoleRepository {
    @PersistenceContext
    EntityManager entityManager;

    public List<BusinessRole> findRolesForUser(int userId) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT r.nombre
                FROM usuarios_roles ur
                JOIN roles r ON r.id_rol = ur.id_rol
                WHERE ur.id_usuario = :userId AND r.estado = TRUE
                """)
                .setParameter("userId", userId)
                .getResultList();

        List<BusinessRole> result = new ArrayList<>();
        for (Object row : rows) {
            BusinessRole role = BusinessRole.fromDatabaseName((String) row)
                    .orElseThrow(() -> new ApiException(
                            Response.Status.FORBIDDEN,
                            "La cuenta tiene un rol no reconocido por la aplicación."));
            if (!result.contains(role)) {
                result.add(role);
            }
        }
        result.sort(Comparator.naturalOrder());
        return List.copyOf(result);
    }

    public Set<String> findPermissionsForUser(int userId) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT DISTINCT p.codigo
                FROM usuarios_roles ur
                JOIN roles r ON r.id_rol = ur.id_rol AND r.estado = TRUE
                JOIN roles_permisos rp ON rp.id_rol = r.id_rol
                JOIN permisos p ON p.id_permiso = rp.id_permiso
                WHERE ur.id_usuario = :userId
                ORDER BY p.codigo
                """)
                .setParameter("userId", userId)
                .getResultList();
        Set<String> permissions = new LinkedHashSet<>();
        for (Object row : rows) {
            permissions.add((String) row);
        }
        return Set.copyOf(permissions);
    }

    public Set<Integer> findLaboratoryIdsForUser(int userId) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT ul.id_laboratorio
                FROM usuarios_laboratorios ul
                JOIN laboratorios l ON l.id_laboratorio = ul.id_laboratorio
                WHERE ul.id_usuario = :userId
                  AND ul.estado = TRUE
                  AND l.estado = TRUE
                ORDER BY ul.id_laboratorio
                """)
                .setParameter("userId", userId)
                .getResultList();
        Set<Integer> ids = new LinkedHashSet<>();
        for (Object row : rows) {
            ids.add(((Number) row).intValue());
        }
        return Set.copyOf(ids);
    }

    public int findRoleId(BusinessRole role) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_rol, nombre
                FROM roles
                WHERE estado = TRUE
                """).getResultList();
        for (Object row : rows) {
            Object[] values = (Object[]) row;
            BusinessRole mapped = BusinessRole.fromDatabaseName((String) values[1]).orElse(null);
            if (role == mapped) {
                return ((Number) values[0]).intValue();
            }
        }
        throw new ApiException(422,
                "El rol solicitado no existe o está inactivo en la base de datos.");
    }

    public void assignRole(int userId, int roleId) {
        entityManager.createNativeQuery("""
                INSERT INTO usuarios_roles (id_usuario, id_rol)
                VALUES (:userId, :roleId)
                """)
                .setParameter("userId", userId)
                .setParameter("roleId", roleId)
                .executeUpdate();
    }

    public void assignLaboratory(int userId, int laboratoryId) {
        entityManager.createNativeQuery("""
                INSERT INTO usuarios_laboratorios (id_usuario, id_laboratorio, estado)
                VALUES (:userId, :laboratoryId, TRUE)
                """)
                .setParameter("userId", userId)
                .setParameter("laboratoryId", laboratoryId)
                .executeUpdate();
    }

    public boolean laboratoryExists(int laboratoryId) {
        Number count = (Number) entityManager.createNativeQuery("""
                SELECT count(*) FROM laboratorios
                WHERE id_laboratorio = :laboratoryId AND estado = TRUE
                """)
                .setParameter("laboratoryId", laboratoryId)
                .getSingleResult();
        return count.longValue() > 0;
    }
}
