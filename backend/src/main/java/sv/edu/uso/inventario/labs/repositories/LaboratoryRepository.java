package sv.edu.uso.inventario.labs.repositories;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import sv.edu.uso.inventario.labs.models.Laboratory;

@ApplicationScoped
public class LaboratoryRepository implements PanacheRepositoryBase<Laboratory, Integer> {
}
