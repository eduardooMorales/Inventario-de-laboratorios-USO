package sv.edu.uso.inventario.catalogs.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.AreaDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.ArticleTypeDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.AttributeDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.AttributeUnitDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.CategoryDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.SubcategoryDto;
import sv.edu.uso.inventario.catalogs.models.InventoryCatalogDto.UnitDto;
import sv.edu.uso.inventario.catalogs.repositories.InventoryCatalogRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class InventoryCatalogService {
    @Inject
    InventoryCatalogRepository catalogs;

    public InventoryCatalogDto findInventoryCatalog() {
        Map<Integer, AreaBuilder> areas = new LinkedHashMap<>();
        Map<Integer, SubcategoryBuilder> subcategories = new LinkedHashMap<>();

        for (Object raw : catalogs.findActiveTaxonomy()) {
            Object[] row = (Object[]) raw;
            int areaId = ((Number) row[0]).intValue();
            int categoryId = ((Number) row[2]).intValue();
            int subcategoryId = ((Number) row[4]).intValue();

            AreaBuilder area = areas.computeIfAbsent(areaId,
                    ignored -> new AreaBuilder(areaId, (String) row[1]));
            CategoryBuilder category = area.categories.computeIfAbsent(categoryId,
                    ignored -> new CategoryBuilder(categoryId, (String) row[3]));
            category.subcategories.computeIfAbsent(subcategoryId,
                    ignored -> new SubcategoryBuilder(subcategoryId, (String) row[5]));
            subcategories.put(subcategoryId, category.subcategories.get(subcategoryId));
        }

        for (Object raw : catalogs.findActiveSubcategoryAttributes()) {
            Object[] row = (Object[]) raw;
            int subcategoryId = ((Number) row[0]).intValue();
            SubcategoryBuilder subcategory = subcategories.get(subcategoryId);
            if (subcategory == null) {
                continue;
            }

            AttributeUnitDto unit = row[5] == null ? null
                    : new AttributeUnitDto(
                            String.valueOf(row[5]),
                            (String) row[6],
                            (String) row[7]);
            subcategory.attributes.add(new AttributeDto(
                    String.valueOf(row[1]),
                    (String) row[2],
                    (String) row[3],
                    (Boolean) row[4],
                    unit));
        }

        List<ArticleTypeDto> articleTypes = new ArrayList<>();
        for (Object raw : catalogs.findArticleTypes()) {
            Object[] row = (Object[]) raw;
            articleTypes.add(new ArticleTypeDto(
                    String.valueOf(row[0]),
                    (String) row[1],
                    (Boolean) row[2],
                    (Boolean) row[3]));
        }

        List<UnitDto> units = new ArrayList<>();
        for (Object raw : catalogs.findUnits()) {
            Object[] row = (Object[]) raw;
            units.add(new UnitDto(
                    String.valueOf(row[0]),
                    (String) row[1],
                    (String) row[2],
                    (Boolean) row[3]));
        }

        return new InventoryCatalogDto(
                areas.values().stream().map(AreaBuilder::toDto).toList(),
                List.copyOf(articleTypes),
                List.copyOf(units));
    }

    private static final class AreaBuilder {
        private final String id;
        private final String name;
        private final Map<Integer, CategoryBuilder> categories = new LinkedHashMap<>();

        private AreaBuilder(int id, String name) {
            this.id = String.valueOf(id);
            this.name = name;
        }

        private AreaDto toDto() {
            return new AreaDto(
                    id,
                    name,
                    categories.values().stream().map(CategoryBuilder::toDto).toList());
        }
    }

    private static final class CategoryBuilder {
        private final String id;
        private final String name;
        private final Map<Integer, SubcategoryBuilder> subcategories = new LinkedHashMap<>();

        private CategoryBuilder(int id, String name) {
            this.id = String.valueOf(id);
            this.name = name;
        }

        private CategoryDto toDto() {
            return new CategoryDto(
                    id,
                    name,
                    subcategories.values().stream().map(SubcategoryBuilder::toDto).toList());
        }
    }

    private static final class SubcategoryBuilder {
        private final String id;
        private final String name;
        private final List<AttributeDto> attributes = new ArrayList<>();

        private SubcategoryBuilder(int id, String name) {
            this.id = String.valueOf(id);
            this.name = name;
        }

        private SubcategoryDto toDto() {
            return new SubcategoryDto(id, name, List.copyOf(attributes));
        }
    }
}
