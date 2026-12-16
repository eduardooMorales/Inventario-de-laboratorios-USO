package sv.edu.uso.inventario.users.models;

import java.util.List;

public record PublicUserDto(
        String id,
        String name,
        String email,
        String role,
        List<String> roles,
        List<String> permissions,
        List<String> laboratoryIds,
        boolean active,
        String photoUrl
) {
}
