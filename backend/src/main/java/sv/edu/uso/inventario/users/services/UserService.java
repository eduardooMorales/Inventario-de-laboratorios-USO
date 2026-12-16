package sv.edu.uso.inventario.users.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.security.BusinessRole;
import sv.edu.uso.inventario.security.PasswordHasher;
import sv.edu.uso.inventario.users.models.CreateUserRequest;
import sv.edu.uso.inventario.users.models.PublicUserDto;
import sv.edu.uso.inventario.users.models.UpdateProfileRequest;
import sv.edu.uso.inventario.users.models.User;
import sv.edu.uso.inventario.users.repositories.RoleRepository;
import sv.edu.uso.inventario.users.repositories.UserRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

@ApplicationScoped
public class UserService {
    @Inject
    UserRepository users;

    @Inject
    RoleRepository roles;

    @Inject
    PasswordHasher passwordHasher;

    public Optional<User> findByEmail(String email) {
        return users.findByEmail(email);
    }

    public AuthUser loadAuthUser(int userId) {
        User user = users.findByIdOptional(userId)
                .filter(account -> account.active)
                .orElseThrow(() -> new ApiException(
                        Response.Status.UNAUTHORIZED, "La sesión no es válida."));
        return new AuthUser(
                user,
                roles.findRolesForUser(userId),
                roles.findPermissionsForUser(userId),
                roles.findLaboratoryIdsForUser(userId));
    }

    @Transactional
    public Optional<AuthUser> authenticate(String email, String password) {
        Optional<User> found = users.findByEmail(email.trim());
        if (found.isEmpty()) {
            return Optional.empty();
        }
        User user = found.get();
        if (!user.active || !passwordHasher.verify(password, user.passwordHash)) {
            return Optional.empty();
        }
        if (roles.findRolesForUser(user.id).isEmpty()) {
            return Optional.empty();
        }
        users.updateLastAccess(user.id);
        user.lastAccess = Instant.now();
        return Optional.of(new AuthUser(
                user,
                roles.findRolesForUser(user.id),
                roles.findPermissionsForUser(user.id),
                roles.findLaboratoryIdsForUser(user.id)));
    }

    @Transactional
    public AuthUser updateProfile(AuthUser current, UpdateProfileRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        users.findByEmail(normalizedEmail)
                .filter(existing -> !existing.id.equals(current.user().id))
                .ifPresent(existing -> {
                    throw new ApiException(Response.Status.CONFLICT, "El correo ya está registrado.");
                });

        String[] parts = request.name().trim().split("\\s+", 2);
        User user = users.findByIdOptional(current.user().id)
                .filter(account -> account.active)
                .orElseThrow(() -> new ApiException(
                        Response.Status.UNAUTHORIZED, "La sesión no es válida."));
        if (request.photoUrl() != null) user.photoUrl = ProfilePhoto.normalize(request.photoUrl());
        user.firstNames = parts[0];
        user.lastNames = parts.length > 1 ? parts[1] : user.lastNames;
        user.email = normalizedEmail;
        users.persist(user);
        return loadAuthUser(user.id);
    }

    @Transactional
    public AuthUser createUser(AuthUser actor, CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(422, "La contraseña no puede superar 72 bytes UTF-8.");
        }
        if (users.emailExists(email)) {
            throw new ApiException(Response.Status.CONFLICT, "El correo ya está registrado.");
        }

        List<BusinessRole> requestedRoles = parseRoles(request.roles());
        if (requestedRoles.contains(BusinessRole.ADMIN)) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "No se puede asignar el rol de administrador desde el alta de usuarios.");
        }

        Set<Integer> labIds = parseLaboratoryIds(actor, request.laboratoryIds());
        if (requestedRoles.contains(BusinessRole.INSTRUCTOR) && labIds.isEmpty()) {
            throw new ApiException(422, "Asigna al menos un laboratorio al instructor.");
        }
        String[] name = splitName(request.name());

        User user = new User();
        user.firstNames = name[0];
        user.lastNames = name[1];
        user.email = email;
        user.username = uniqueUsername(email);
        user.passwordHash = passwordHasher.hash(request.password());
        user.active = true;
        user.createdAt = Instant.now();
        users.persistAndFlush(user);

        for (BusinessRole role : requestedRoles) {
            roles.assignRole(user.id, roles.findRoleId(role));
        }
        for (int laboratoryId : labIds) {
            roles.assignLaboratory(user.id, laboratoryId);
        }
        return loadAuthUser(user.id);
    }

    public PublicUserDto toPublicDto(AuthUser authUser) {
        User user = authUser.user();
        List<String> roleNames = authUser.roles().stream().map(Enum::name).toList();
        String primaryRole = roleNames.isEmpty() ? "" : roleNames.get(0);
        return new PublicUserDto(
                String.valueOf(user.id),
                (user.firstNames + " " + user.lastNames).trim(),
                user.email,
                primaryRole,
                roleNames,
                authUser.permissions().stream().sorted().toList(),
                authUser.laboratoryIds().stream().sorted().map(String::valueOf).toList(),
                user.active,
                user.photoUrl == null ? "" : user.photoUrl);
    }

    public List<PublicUserDto> findActivePublicUsers() {
        return users.list("active", true).stream()
                .map(user -> toPublicDto(new AuthUser(
                        user,
                        roles.findRolesForUser(user.id),
                        roles.findPermissionsForUser(user.id),
                        roles.findLaboratoryIdsForUser(user.id))))
                .toList();
    }

    private List<BusinessRole> parseRoles(List<String> roleNames) {
        List<BusinessRole> result = new ArrayList<>();
        for (String roleName : roleNames) {
            BusinessRole role = BusinessRole.fromDatabaseName(roleName)
                    .orElseThrow(() -> new ApiException(
                            422, "El rol solicitado no es válido."));
            if (!result.contains(role)) {
                result.add(role);
            }
        }
        if (result.isEmpty()) {
            throw new ApiException(422,
                    "Debe asignarse al menos un rol.");
        }
        return result;
    }

    private Set<Integer> parseLaboratoryIds(AuthUser actor, List<String> requestedIds) {
        Set<Integer> result = new HashSet<>();
        if (requestedIds == null) {
            return result;
        }
        for (String value : requestedIds) {
            try {
                int id = Integer.parseInt(value);
                if (!roles.laboratoryExists(id)) {
                    throw new ApiException(422,
                            "Uno de los laboratorios asignados no existe o está inactivo.");
                }
                if (!actor.hasRole(BusinessRole.ADMIN) && !actor.laboratoryIds().contains(id)) {
                    throw new ApiException(Response.Status.FORBIDDEN,
                            "No puede asignar usuarios a un laboratorio fuera de su alcance.");
                }
                result.add(id);
            } catch (NumberFormatException exception) {
                throw new ApiException(422,
                        "Los identificadores de laboratorio deben ser numéricos.");
            }
        }
        return result;
    }

    private String[] splitName(String value) {
        String trimmed = value.trim();
        int separator = trimmed.indexOf(' ');
        if (separator < 1 || separator == trimmed.length() - 1) {
            throw new ApiException(422,
                    "El nombre debe incluir nombres y apellidos para guardarse en la base de datos.");
        }
        String firstNames = trimmed.substring(0, separator);
        String lastNames = trimmed.substring(separator + 1).trim();
        if (firstNames.length() > 100 || lastNames.length() > 100) {
            throw new ApiException(422,
                    "El nombre excede el tamaño permitido por la base de datos.");
        }
        return new String[]{firstNames, lastNames};
    }

    private String uniqueUsername(String email) {
        String localPart = email.substring(0, email.indexOf('@'))
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        String candidate = localPart.substring(0, Math.min(localPart.length(), 50));
        if (!users.usernameExists(candidate)) {
            return candidate;
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            String suffix = UUID.randomUUID().toString().substring(0, 8);
            String base = localPart.substring(0, Math.min(localPart.length(), 50));
            candidate = base + "_" + suffix;
            if (!users.usernameExists(candidate)) {
                return candidate;
            }
        }
        throw new ApiException(Response.Status.CONFLICT,
                "No se pudo generar un nombre de usuario único.");
    }
}
