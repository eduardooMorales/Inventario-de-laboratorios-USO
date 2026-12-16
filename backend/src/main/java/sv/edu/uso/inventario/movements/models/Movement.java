package sv.edu.uso.inventario.movements.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "movimientos_inventario")
public class Movement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimiento")
    public Long id;

    @Column(name = "id_tipo_movimiento", nullable = false)
    public Integer movementTypeId;

    @Column(name = "id_usuario", nullable = false)
    public Integer userId;

    @Column(name = "codigo", nullable = false, unique = true, length = 50)
    public String code;

    @Column(name = "fecha_movimiento", nullable = false)
    public Instant date;

    @Column(name = "motivo")
    public String reason;

    @Column(name = "observaciones")
    public String notes;

    @Column(name = "estado", nullable = false, length = 30)
    public String status;
}
