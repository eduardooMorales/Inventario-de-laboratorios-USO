package sv.edu.uso.inventario.common.resources;

import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import sv.edu.uso.inventario.common.models.ErrorResponse;

import java.sql.SQLException;

@Provider
public class PersistenceExceptionMapper implements ExceptionMapper<PersistenceException> {
    @Override
    public Response toResponse(PersistenceException exception) {
        String sqlState = findSqlState(exception);
        if ("23505".equals(sqlState)) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(new ErrorResponse("El registro ya existe."))
                    .build();
        }
        if ("23503".equals(sqlState) || "23514".equals(sqlState)) {
            return Response.status(422)
                    .entity(new ErrorResponse("El registro no cumple las relaciones o restricciones de la base de datos."))
                    .build();
        }
        return Response.serverError()
                .entity(new ErrorResponse("No se pudo completar la operación en la base de datos."))
                .build();
    }

    private String findSqlState(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException) {
                return sqlException.getSQLState();
            }
            current = current.getCause();
        }
        return null;
    }
}
