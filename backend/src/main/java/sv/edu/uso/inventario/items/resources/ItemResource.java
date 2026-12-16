package sv.edu.uso.inventario.items.resources;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.inventory.models.CreateItemRequest;
import sv.edu.uso.inventario.inventory.models.ItemDto;
import sv.edu.uso.inventario.items.services.ItemCreationService;
import sv.edu.uso.inventario.security.AuthService;
import sv.edu.uso.inventario.security.AuthUser;

@Path("/items")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ItemResource {
    @Inject
    AuthService auth;

    @Inject
    ItemCreationService items;

    @POST
    public Response create(
            @Context HttpHeaders headers,
            @Valid CreateItemRequest request) {
        AuthUser actor = auth.requireWrite(headers, "ARTICULOS");
        ItemDto created = items.create(actor, request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }
}
