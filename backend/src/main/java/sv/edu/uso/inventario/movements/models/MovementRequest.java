package sv.edu.uso.inventario.movements.models;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record MovementRequest(
        @NotBlank String itemId,
        @NotBlank String operation,
        @NotNull @DecimalMin("0") BigDecimal quantity,
        @NotBlank String reason,
        String destinationLabId,
        String destinationLocation,
        String lot,
        String expiration
) {
}
