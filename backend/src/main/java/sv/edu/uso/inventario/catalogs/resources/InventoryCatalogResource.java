package sv.edu.uso.inventario.catalogs.resources;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto;
import sv.edu.uso.inventario.catalogs.services.InventoryCatalogService;
import sv.edu.uso.inventario.security.AuthService;

@Path("/catalogs")
@Produces(MediaType.APPLICATION_JSON)
public class InventoryCatalogResource {
    @Inject
    AuthService auth;

    @Inject
    InventoryCatalogService catalogs;

    @GET
    @Path("/inventory")
    public InventoryCatalogDto inventory(@Context HttpHeaders headers) {
        auth.require(headers, "ARTICULOS");
        return catalogs.findInventoryCatalog();
    }
}
