package sv.edu.uso.inventario.inventory.models;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateItemRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 40) String code,
        @NotBlank String type,
        @NotBlank String area,
        @NotBlank String category,
        String capacity,
        String material,
        String kitKind,
        String kitContents,
        @NotBlank String mode,
        @NotBlank String unit,
        @NotNull @DecimalMin("0") BigDecimal quantity,
        @NotNull @DecimalMin("0") BigDecimal minimum,
        @NotBlank String labId,
        @NotBlank String location,
        @NotBlank String status,
        String serial,
        @Size(max = 100) String brand,
        String lot,
        String expiration,
        @Size(max = 1000) String description
) {
}
