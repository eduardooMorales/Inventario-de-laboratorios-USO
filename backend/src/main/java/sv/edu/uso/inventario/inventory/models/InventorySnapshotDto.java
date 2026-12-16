package sv.edu.uso.inventario.inventory.models;

import sv.edu.uso.inventario.users.models.PublicUserDto;

import java.util.List;

public record InventorySnapshotDto(
        List<LaboratoryDto> labs,
        List<ItemDto> items,
        List<MovementDto> movements,
        List<PublicUserDto> users
) {
}
