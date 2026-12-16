package sv.edu.uso.inventario.items.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "articulos")
public class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_articulo")
    public Integer id;

    @Column(name = "id_subcategoria", nullable = false)
    public Integer subcategoryId;

    @Column(name = "id_tipo_articulo", nullable = false)
    public Integer articleTypeId;

    @Column(name = "id_unidad_medida", nullable = false)
    public Integer unitId;

    @Column(name = "codigo", nullable = false, unique = true, length = 40)
    public String code;

    @Column(name = "nombre", nullable = false, length = 150)
    public String name;

    @Column(name = "marca_modelo", length = 100)
    public String brand;

    @Column(name = "descripcion")
    public String description;

    @Column(name = "controla_lote", nullable = false)
    public boolean tracksLots;

    @Column(name = "controla_serie", nullable = false)
    public boolean tracksSerial;

    @Column(name = "controla_vencimiento", nullable = false)
    public boolean tracksExpiration;

    @Column(name = "imagen_url", length = 500)
    public String imageUrl;

    @Column(name = "estado", nullable = false)
    public boolean active = true;

    @Column(name = "fecha_creacion", nullable = false)
    public Instant createdAt;
}
