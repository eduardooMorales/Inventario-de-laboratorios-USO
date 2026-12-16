package sv.edu.uso.inventario.inventory.repositories;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import sv.edu.uso.inventario.inventory.models.Inventory;

@ApplicationScoped
public class InventoryRepository implements PanacheRepositoryBase<Inventory, Integer> {
}
