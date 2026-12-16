package sv.edu.uso.inventario.security;

import sv.edu.uso.inventario.users.models.User;

import java.util.List;
import java.util.Set;

public record AuthUser(
        User user,
        List<BusinessRole> roles,
        Set<String> permissions,
        Set<Integer> laboratoryIds
) {
    public boolean hasRole(BusinessRole role) {
        return roles.contains(role);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }
}
