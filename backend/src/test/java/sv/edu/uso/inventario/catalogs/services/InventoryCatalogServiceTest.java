package sv.edu.uso.inventario.catalogs.services;

import org.junit.jupiter.api.Test;
import sv.edu.uso.inventario.catalogs.repositories.InventoryCatalogRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryCatalogServiceTest {
    @Test
    void buildsNestedCatalogAndPreservesOptionalAttributeUnit() {
        InventoryCatalogService service = new InventoryCatalogService();
        service.catalogs = new StubInventoryCatalogRepository();

        var catalog = service.findInventoryCatalog();
        var area = catalog.areas().get(0);
        var category = area.categories().get(0);
        var subcategory = category.subcategories().get(0);

        assertEquals("1", area.id());
        assertEquals("Química", area.name());
        assertEquals("Material de laboratorio", category.name());
        assertEquals("Cristalería", subcategory.name());
        assertEquals("Capacidad", subcategory.attributes().get(0).name());
        assertEquals("5", subcategory.attributes().get(0).unit().id());
        assertEquals("Material", subcategory.attributes().get(1).name());
        assertNull(subcategory.attributes().get(1).unit());
        assertTrue(catalog.articleTypes().get(0).allowsLoans());
        assertFalse(catalog.articleTypes().get(0).consumable());
        assertTrue(catalog.units().get(0).allowsDecimals());
    }

    private static final class StubInventoryCatalogRepository extends InventoryCatalogRepository {
        @Override
        public List<?> findActiveTaxonomy() {
            return List.<Object[]>of(
                    new Object[] {1, "Química", 2, "Material de laboratorio", 3, "Cristalería"});
        }

        @Override
        public List<?> findActiveSubcategoryAttributes() {
            return List.<Object[]>of(
                    new Object[] {3, 4, "Capacidad", "NUMERICO", true, 5, "Mililitro", "mL"},
                    new Object[] {3, 6, "Material", "TEXTO", true, null, null, null});
        }

        @Override
        public List<?> findArticleTypes() {
            return List.<Object[]>of(new Object[] {7, "Equipo", true, false});
        }

        @Override
        public List<?> findUnits() {
            return List.<Object[]>of(new Object[] {5, "Mililitro", "mL", true});
        }
    }
}
