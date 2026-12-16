package sv.edu.uso.inventario.inventory.models;

import java.util.List;

public record LaboratoryDto(
        String id,
        String name,
        String code,
        String description,
        String storageName,
        String storageType,
        List<String> locations
) {
}
