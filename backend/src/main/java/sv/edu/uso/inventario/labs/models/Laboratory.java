package sv.edu.uso.inventario.labs.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "laboratorios")
public class Laboratory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_laboratorio")
    public Integer id;

    @Column(name = "codigo", nullable = false, unique = true, length = 20)
    public String code;

    @Column(name = "nombre", nullable = false, unique = true, length = 100)
    public String name;

    @Column(name = "descripcion")
    public String description;

    @Column(name = "estado", nullable = false)
    public boolean active = true;
}
