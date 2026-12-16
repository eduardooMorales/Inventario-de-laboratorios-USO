package sv.edu.uso.inventario.catalogs.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@ApplicationScoped
public class InventoryCatalogRepository {
    @PersistenceContext
    EntityManager entityManager;

    public List<?> findActiveTaxonomy() {
        return entityManager.createNativeQuery("""
                SELECT a.id_area, a.nombre,
                       c.id_categoria, c.nombre,
                       sc.id_subcategoria, sc.nombre
                FROM areas a
                JOIN categorias c
                  ON c.id_area = a.id_area AND c.estado = TRUE
                JOIN subcategorias sc
                  ON sc.id_categoria = c.id_categoria AND sc.estado = TRUE
                WHERE a.estado = TRUE
                ORDER BY lower(a.nombre), lower(c.nombre), lower(sc.nombre)
                """)
                .getResultList();
    }

    public List<?> findActiveSubcategoryAttributes() {
        return entityManager.createNativeQuery("""
                SELECT sa.id_subcategoria, at.id_atributo, at.nombre,
                       at.tipo_dato, sa.obligatorio,
                       um.id_unidad_medida, um.nombre, um.abreviatura
                FROM subcategorias_atributos sa
                JOIN subcategorias sc
                  ON sc.id_subcategoria = sa.id_subcategoria AND sc.estado = TRUE
                JOIN categorias c
                  ON c.id_categoria = sc.id_categoria AND c.estado = TRUE
                JOIN areas ar
                  ON ar.id_area = c.id_area AND ar.estado = TRUE
                JOIN atributos at
                  ON at.id_atributo = sa.id_atributo AND at.estado = TRUE
                LEFT JOIN unidades_medida um
                  ON um.id_unidad_medida = at.id_unidad_medida
                ORDER BY sa.id_subcategoria, lower(at.nombre)
                """)
                .getResultList();
    }

    public List<?> findArticleTypes() {
        return entityManager.createNativeQuery("""
                SELECT id_tipo_articulo, nombre, permite_prestamo, es_consumible
                FROM tipos_articulo
                ORDER BY lower(nombre)
                """)
                .getResultList();
    }

    public List<?> findUnits() {
        return entityManager.createNativeQuery("""
                SELECT id_unidad_medida, nombre, abreviatura, permite_decimales
                FROM unidades_medida
                ORDER BY lower(nombre), lower(abreviatura)
                """)
                .getResultList();
    }
}
