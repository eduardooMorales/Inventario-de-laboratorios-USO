package sv.edu.uso.inventario.inventory.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "inventarios")
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_inventario")
    public Integer id;

    @Column(name = "id_articulo", nullable = false)
    public Integer articleId;

    @Column(name = "id_ubicacion", nullable = false)
    public Integer locationId;

    @Column(name = "cantidad_disponible", nullable = false, precision = 18, scale = 6)
    public BigDecimal availableQuantity = BigDecimal.ZERO;

    @Column(name = "cantidad_prestada", nullable = false, precision = 18, scale = 6)
    public BigDecimal loanedQuantity = BigDecimal.ZERO;

    @Column(name = "cantidad_reservada", nullable = false, precision = 18, scale = 6)
    public BigDecimal reservedQuantity = BigDecimal.ZERO;

    @Column(name = "cantidad_no_disponible", nullable = false, precision = 18, scale = 6)
    public BigDecimal unavailableQuantity = BigDecimal.ZERO;

    @Column(name = "stock_minimo", nullable = false, precision = 18, scale = 6)
    public BigDecimal minimumStock = BigDecimal.ZERO;

    @Column(name = "stock_maximo", precision = 18, scale = 6)
    public BigDecimal maximumStock;

    @Column(name = "fecha_actualizacion", nullable = false)
    public Instant updatedAt;
}
