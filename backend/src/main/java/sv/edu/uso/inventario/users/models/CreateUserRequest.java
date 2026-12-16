package sv.edu.uso.inventario.users.models;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateUserRequest(
        @NotBlank @Size(max = 201) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 10, max = 200) String password,
        @NotEmpty List<@NotBlank String> roles,
        List<@NotBlank String> laboratoryIds
) {
}
