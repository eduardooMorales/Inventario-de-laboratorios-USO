package sv.edu.uso.inventario.catalogs.models;

import java.util.List;

public record InventoryCatalogDto(
        List<AreaDto> areas,
        List<ArticleTypeDto> articleTypes,
        List<UnitDto> units) {

    public record AreaDto(
            String id,
            String name,
            List<CategoryDto> categories) {
    }

    public record CategoryDto(
            String id,
            String name,
            List<SubcategoryDto> subcategories) {
    }

    public record SubcategoryDto(
            String id,
            String name,
            List<AttributeDto> attributes) {
    }

    public record AttributeDto(
            String id,
            String name,
            String dataType,
            boolean required,
            AttributeUnitDto unit) {
    }

    public record AttributeUnitDto(
            String id,
            String name,
            String abbreviation) {
    }

    public record ArticleTypeDto(
            String id,
            String name,
            boolean allowsLoans,
            boolean consumable) {
    }

    public record UnitDto(
            String id,
            String name,
            String abbreviation,
            boolean allowsDecimals) {
    }
}
