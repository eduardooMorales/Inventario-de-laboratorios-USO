package sv.edu.uso.inventario.inventory.models;

import java.math.BigDecimal;
import java.time.Instant;

public record MovementDto(
        String id,
        String code,
        Instant date,
        String operation,
        String itemId,
        String itemName,
        String labId,
        String labName,
        String location,
        BigDecimal quantity,
        BigDecimal delta,
        String unit,
        BigDecimal previous,
        BigDecimal next,
        String reason,
        String user,
        String destinationLabId,
        String destinationLocation,
        String destinationItemId
) {
}
