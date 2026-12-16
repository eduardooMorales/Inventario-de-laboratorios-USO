package sv.edu.uso.inventario.users.services;

import org.junit.jupiter.api.Test;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.security.BusinessRole;
import sv.edu.uso.inventario.users.models.UpdateProfileRequest;
import sv.edu.uso.inventario.users.models.User;
import sv.edu.uso.inventario.users.repositories.RoleRepository;
import sv.edu.uso.inventario.users.repositories.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {
    @Test
    void updatesManagedAccountInsteadOfPersistingDetachedSessionAccount() {
        User sessionAccount = account();
        User managedAccount = account();
        StubUsers repository = new StubUsers(managedAccount);
        UserService service = service(repository);
        AuthUser actor = new AuthUser(sessionAccount, List.of(BusinessRole.ADMIN), Set.of("USUARIOS"), Set.of(1));

        AuthUser updated = service.updateProfile(actor,
                new UpdateProfileRequest("Nombre Actualizado", "ADMIN@USONSONATE.EDU.SV", ""));

        assertSame(managedAccount, updated.user());
        assertEquals("Nombre", managedAccount.firstNames);
        assertEquals("Actualizado", managedAccount.lastNames);
        assertEquals("admin@usonsonate.edu.sv", managedAccount.email);
        assertEquals("Administrador", sessionAccount.firstNames);
        assertEquals("USO", sessionAccount.lastNames);
    }

    @Test
    void rejectsAccountDeactivatedAfterSessionWasLoaded() {
        User sessionAccount = account();
        User managedAccount = account();
        managedAccount.active = false;
        UserService service = service(new StubUsers(managedAccount));
        AuthUser actor = new AuthUser(sessionAccount, List.of(BusinessRole.ADMIN), Set.of("USUARIOS"), Set.of(1));

        assertThrows(ApiException.class, () -> service.updateProfile(actor,
                new UpdateProfileRequest("Nombre Actualizado", sessionAccount.email, "")));
        assertEquals("Administrador", managedAccount.firstNames);
    }

    @Test
    void savesPhotoAndIncludesItInPublicProfile() {
        User managed = account();
        UserService service = service(new StubUsers(managed));
        String photo = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6xS8AAAAASUVORK5CYII=";
        AuthUser actor = new AuthUser(account(), List.of(BusinessRole.ADMIN), Set.of("USUARIOS"), Set.of(1));
        AuthUser result = service.updateProfile(actor, new UpdateProfileRequest("Administrador USO", managed.email, photo));
        assertEquals(photo, managed.photoUrl);
        assertEquals(photo, service.toPublicDto(result).photoUrl());
    }

    @Test
    void preservesOmittedPhotoAndRemovesExplicitEmptyPhoto() {
        User managed = account();
        managed.photoUrl = "saved-photo";
        UserService service = service(new StubUsers(managed));
        AuthUser actor = new AuthUser(account(), List.of(BusinessRole.ADMIN), Set.of("USUARIOS"), Set.of(1));
        service.updateProfile(actor, new UpdateProfileRequest("Administrador USO", managed.email, null));
        assertEquals("saved-photo", managed.photoUrl);
        service.updateProfile(actor, new UpdateProfileRequest("Administrador USO", managed.email, ""));
        assertNull(managed.photoUrl);
    }

    @Test
    void rejectsInstructorWithoutAssignedLaboratories() {
        UserService service = service(new StubUsers(account()));
        AuthUser actor = new AuthUser(account(), List.of(BusinessRole.ADMIN), Set.of("USUARIOS"), Set.of(1));
        ApiException error = assertThrows(ApiException.class, () -> service.createUser(actor,
                new sv.edu.uso.inventario.users.models.CreateUserRequest(
                        "Instructor Prueba", "instructor@example.invalid", "ClaveDePrueba2026!",
                        List.of("INSTRUCTOR"), null)));
        assertEquals(422, error.getStatus());
        assertTrue(error.getMessage().contains("laboratorio"));
    }

    private static UserService service(StubUsers repository) {
        UserService service = new UserService();
        service.users = repository;
        service.roles = new RoleRepository() {
            @Override public List<BusinessRole> findRolesForUser(int userId) { return List.of(BusinessRole.ADMIN); }
            @Override public Set<String> findPermissionsForUser(int userId) { return Set.of("USUARIOS"); }
            @Override public Set<Integer> findLaboratoryIdsForUser(int userId) { return Set.of(1); }
        };
        return service;
    }

    private static User account() {
        User account = new User();
        account.id = 1;
        account.firstNames = "Administrador";
        account.lastNames = "USO";
        account.email = "admin@usonsonate.edu.sv";
        account.active = true;
        return account;
    }

    private static class StubUsers extends UserRepository {
        private final User managedAccount;
        StubUsers(User managedAccount) { this.managedAccount = managedAccount; }
        @Override public Optional<User> findByIdOptional(Integer id) { return Optional.of(managedAccount); }
        @Override public Optional<User> findByEmail(String email) { return Optional.empty(); }
        @Override public boolean emailExists(String email) { return false; }
        @Override public void persist(User account) {
            assertSame(managedAccount, account, "Debe utilizarse la cuenta cargada dentro de la transacción.");
        }
    }
}
