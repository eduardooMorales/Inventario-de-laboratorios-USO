package sv.edu.uso.inventario.users.resources;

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
import sv.edu.uso.inventario.security.AuthService;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.users.models.CreateUserRequest;
import sv.edu.uso.inventario.users.models.PublicUserDto;
import sv.edu.uso.inventario.users.services.UserService;

@Path("/users")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class UserResource {
    @Inject
    AuthService auth;

    @Inject
    UserService users;

    @POST
    public Response create(
            @Context HttpHeaders headers,
            @Valid CreateUserRequest request) {
        AuthUser actor = auth.requireWrite(headers, "USUARIOS");
        PublicUserDto created = users.toPublicDto(users.createUser(actor, request));
        return Response.status(Response.Status.CREATED).entity(created).build();
    }
}
