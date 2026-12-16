package sv.edu.uso.inventario.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BusinessRoleTest {
    @Test
    void mapsDatabaseRoleLabelsAndCodes() {
        assertEquals(BusinessRole.ADMIN,
                BusinessRole.fromDatabaseName("Administrador").orElseThrow());
        assertEquals(BusinessRole.ENCARGADO_INVENTARIO,
                BusinessRole.fromDatabaseName("Encargado de inventario").orElseThrow());
        assertEquals(BusinessRole.ENCARGADO_INVENTARIO,
                BusinessRole.fromDatabaseName("ENCARGADO_DE_INVENTARIO").orElseThrow());
        assertEquals(BusinessRole.AUDITOR,
                BusinessRole.fromDatabaseName("AUDITOR").orElseThrow());
    }

    @Test
    void rejectsUnknownDatabaseRoles() {
        assertTrue(BusinessRole.fromDatabaseName("Supervisor").isEmpty());
    }
}
