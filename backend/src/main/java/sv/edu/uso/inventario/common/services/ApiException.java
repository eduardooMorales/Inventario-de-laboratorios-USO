package sv.edu.uso.inventario.common.services;

import jakarta.ws.rs.core.Response;

public class ApiException extends RuntimeException {
    private final int status;

    public ApiException(Response.Status status, String message) {
        this(status.getStatusCode(), message);
    }

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
