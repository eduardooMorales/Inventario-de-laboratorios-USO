package sv.edu.uso.inventario.inventory.models;

import java.math.BigDecimal;

public record ItemDto(
        String id,
        String code,
        String name,
        String type,
        String area,
        String category,
        String capacity,
        String material,
        String kitKind,
        String kitContents,
        String mode,
        String labId,
        String location,
        BigDecimal quantity,
        String unit,
        BigDecimal minimum,
        String status,
        String lot,
        String expiration,
        String serial,
        String brand,
        String description,
        boolean tracksLots,
        boolean tracksExpiration,
        BigDecimal usableQuantity,
        BigDecimal expiredQuantity
) {
}
