package sv.edu.uso.inventario.users.resources;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.security.AuthService;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.users.models.LoginRequest;
import sv.edu.uso.inventario.users.models.PublicUserDto;
import sv.edu.uso.inventario.users.models.UpdateProfileRequest;
import sv.edu.uso.inventario.users.services.UserService;

@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {
    @Inject
    AuthService auth;

    @Inject
    UserService users;

    @POST
    @Path("/login")
    public Response login(@Valid LoginRequest request) {
        AuthService.LoginResult result = auth.login(request);
        return Response.ok(result.user())
                .cookie(result.sessionCookie(), result.csrfCookie())
                .build();
    }

    @GET
    @Path("/me")
    public PublicUserDto me(@Context HttpHeaders headers) {
        AuthUser current = auth.require(headers);
        return users.toPublicDto(current);
    }

    @POST
    @Path("/logout")
    public Response logout(@Context HttpHeaders headers) {
        auth.requireWrite(headers);
        auth.invalidate(headers);
        return Response.noContent()
                .cookie(auth.expiredSessionCookie(), auth.expiredCsrfCookie())
                .build();
    }

    @PUT
    @Path("/profile")
    public PublicUserDto updateProfile(
            @Context HttpHeaders headers,
            @Valid UpdateProfileRequest request) {
        AuthUser current = auth.requireWrite(headers, "USUARIOS");
        return users.toPublicDto(users.updateProfile(current, request));
    }
}
