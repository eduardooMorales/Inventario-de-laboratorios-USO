package sv.edu.uso.inventario.inventory.resources;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import sv.edu.uso.inventario.inventory.models.InventorySnapshotDto;
import sv.edu.uso.inventario.inventory.services.InventoryService;
import sv.edu.uso.inventario.security.AuthService;

@Path("/inventory")
@Produces(MediaType.APPLICATION_JSON)
public class InventoryResource {
    @Inject
    AuthService auth;

    @Inject
    InventoryService inventory;

    @GET
    @Path("/snapshot")
    public InventorySnapshotDto snapshot(@Context HttpHeaders headers) {
        return inventory.snapshot(auth.require(headers, "CONSULTAR"));
    }
}
