package sv.edu.uso.inventario.movements.repositories;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import sv.edu.uso.inventario.movements.models.Movement;

@ApplicationScoped
public class MovementRepository implements PanacheRepositoryBase<Movement, Long> {
}
