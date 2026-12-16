package sv.edu.uso.inventario.movements.resources;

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
import sv.edu.uso.inventario.inventory.models.MovementDto;
import sv.edu.uso.inventario.movements.models.MovementRequest;
import sv.edu.uso.inventario.movements.services.MovementService;
import sv.edu.uso.inventario.security.AuthService;
import sv.edu.uso.inventario.security.AuthUser;

@Path("/movements")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class MovementResource {
    @Inject
    AuthService auth;

    @Inject
    MovementService movements;

    @POST
    public Response create(
            @Context HttpHeaders headers,
            @Valid MovementRequest request) {
        AuthUser actor = auth.requireWrite(headers);
        MovementDto created = movements.create(actor, request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }
}
