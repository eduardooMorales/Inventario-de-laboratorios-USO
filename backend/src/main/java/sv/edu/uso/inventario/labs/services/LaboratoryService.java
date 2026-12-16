package sv.edu.uso.inventario.labs.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import sv.edu.uso.inventario.labs.models.Laboratory;
import sv.edu.uso.inventario.labs.repositories.LaboratoryRepository;

import java.util.List;

@ApplicationScoped
public class LaboratoryService {
    @Inject
    LaboratoryRepository laboratories;

    public List<Laboratory> findAll() {
        return laboratories.listAll();
    }
}
