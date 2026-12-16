package sv.edu.uso.inventario.items.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.inventory.models.CreateItemRequest;
import sv.edu.uso.inventario.inventory.models.ItemDto;
import sv.edu.uso.inventario.movements.services.MovementService;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.security.BusinessRole;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ApplicationScoped
public class ItemCreationService {
    private static final Pattern LEADING_NUMBER = Pattern.compile("^\\s*([+-]?\\d+(?:\\.\\d+)?)");

    @PersistenceContext
    EntityManager entityManager;

    @Inject
    MovementService movements;

    @Transactional
    public ItemDto create(AuthUser actor, CreateItemRequest request) {
        String code = request.code().trim();
        Number duplicate = (Number) entityManager.createNativeQuery("""
                SELECT count(*) FROM articulos WHERE lower(codigo) = lower(:code)
                """)
                .setParameter("code", code)
                .getSingleResult();
        if (duplicate.longValue() > 0) {
            throw new ApiException(Response.Status.CONFLICT, "El código del artículo ya existe.");
        }

        BigDecimal quantity = request.quantity();
        BigDecimal minimum = request.minimum();
        boolean individual = "individual".equalsIgnoreCase(request.mode());
        if (!individual && !"cantidad".equalsIgnoreCase(request.mode())) {
            throw new ApiException(422, "El modo debe ser individual o cantidad.");
        }
        if (quantity.scale() > 6 || minimum.scale() > 6) {
            throw new ApiException(422, "Las cantidades admiten hasta seis decimales.");
        }
        if (individual && (quantity.compareTo(BigDecimal.ONE) != 0
                || !unitCode(request.unit()).equals("UND"))) {
            throw new ApiException(422,
                    "Un bien individual debe tener cantidad 1 y unidad unidad.");
        }
        if (!individual && quantity.signum() <= 0) {
            throw new ApiException(422, "La cantidad inicial debe ser mayor que cero.");
        }
        if (!"Disponible".equalsIgnoreCase(request.status())) {
            throw new ApiException(422,
                    "La base de datos actual no persiste el estado inicial de existencias por cantidad.");
        }
        if (isIntegerUnit(request.unit()) && (hasFraction(quantity) || hasFraction(minimum))) {
            throw new ApiException(422, "Esta unidad solo admite cantidades enteras.");
        }

        String kitKind = nullToEmpty(request.kitKind()).trim();
        boolean isKit = "Kit".equalsIgnoreCase(request.type())
                || request.type().toLowerCase(Locale.ROOT).startsWith("kit ");
        if (isKit) {
            if (!individual && !"kit".equalsIgnoreCase(request.unit())) {
                throw new ApiException(422, "Los kits deben utilizar la unidad kit.");
            }
            if (kitKind.isBlank() || nullToEmpty(request.kitContents()).isBlank()) {
                throw new ApiException(422, "El tipo y contenido del kit son obligatorios.");
            }
            if (!kitKind.equalsIgnoreCase("Consumible")
                    && !kitKind.equalsIgnoreCase("Reutilizable")) {
                throw new ApiException(422, "El kit debe ser Consumible o Reutilizable.");
            }
        }

        String lotNumber = nullToEmpty(request.lot()).trim();
        LocalDate expiration = parseExpiration(request.expiration());
        if (expiration != null && lotNumber.isBlank()) {
            throw new ApiException(422, "Debe especificar un lote si el artículo tiene vencimiento.");
        }

        int laboratoryId = resolveLaboratoryId(request.labId());
        int locationId = resolveLocationId(laboratoryId, request.location());
        int subcategoryId = resolveSubcategoryId(request.area(), request.category());
        int typeId = resolveTypeId(request.type(), kitKind);
        int unitId = resolveUnitId(request.unit());
        validateUnitPrecision(unitId, quantity, minimum);

        Number articleIdValue = (Number) entityManager.createNativeQuery("""
                INSERT INTO articulos
                    (id_subcategoria, id_tipo_articulo, id_unidad_medida, codigo, nombre,
                     marca_modelo, descripcion, controla_lote, controla_serie, controla_vencimiento,
                     estado, fecha_creacion)
                VALUES
                    (:subcategoryId, :typeId, :unitId, :code, :name, :brand, :description,
                     :tracksLot, :tracksSerial, :tracksExpiration, TRUE, :createdAt)
                RETURNING id_articulo
                """)
                .setParameter("subcategoryId", subcategoryId)
                .setParameter("typeId", typeId)
                .setParameter("unitId", unitId)
                .setParameter("code", code)
                .setParameter("name", request.name().trim())
                .setParameter("brand", emptyToNull(request.brand()))
                .setParameter("description", emptyToNull(request.description()))
                .setParameter("tracksLot", !lotNumber.isBlank())
                .setParameter("tracksSerial", individual || !nullToEmpty(request.serial()).isBlank())
                .setParameter("tracksExpiration", expiration != null)
                .setParameter("createdAt", Instant.now())
                .getSingleResult();
        int articleId = articleIdValue.intValue();

        insertAttribute(articleId, subcategoryId, "Capacidad", request.capacity(), true);
        insertAttribute(articleId, subcategoryId, "Material", request.material(), false);

        if (isKit) {
            entityManager.createNativeQuery("""
                    INSERT INTO kits (id_articulo, controla_componentes, descripcion, estado)
                    VALUES (:articleId, FALSE, :description, TRUE)
                    """)
                    .setParameter("articleId", articleId)
                    .setParameter("description", request.kitContents().trim())
                    .executeUpdate();
        }

        Number inventoryIdValue = (Number) entityManager.createNativeQuery("""
                INSERT INTO inventarios
                    (id_articulo, id_ubicacion, cantidad_disponible, stock_minimo, fecha_actualizacion)
                VALUES (:articleId, :locationId, :quantity, :minimum, :updatedAt)
                RETURNING id_inventario
                """)
                .setParameter("articleId", articleId)
                .setParameter("locationId", locationId)
                .setParameter("quantity", individual ? BigDecimal.ONE : quantity)
                .setParameter("minimum", minimum)
                .setParameter("updatedAt", Instant.now())
                .getSingleResult();
        int inventoryId = inventoryIdValue.intValue();

        Integer lotId = lotNumber.isBlank() ? null : insertLot(articleId, lotNumber, expiration);
        if (lotId != null) {
            Number inventoryLotValue = (Number) entityManager.createNativeQuery("""
                    INSERT INTO inventarios_lotes (id_inventario, id_lote, cantidad_disponible)
                    VALUES (:inventoryId, :lotId, :quantity)
                    RETURNING id_inventario_lote
                    """)
                    .setParameter("inventoryId", inventoryId)
                    .setParameter("lotId", lotId)
                    .setParameter("quantity", individual ? BigDecimal.ONE : quantity)
                    .getSingleResult();
        }

        Integer individualId = null;
        if (individual) {
            int availableStateId = resolveArticleState("Disponible");
            Number individualIdValue = (Number) entityManager.createNativeQuery("""
                    INSERT INTO articulos_individuales
                        (id_inventario, id_estado_articulo, codigo_inventario,
                         numero_serie, observaciones)
                    VALUES (:inventoryId, :stateId, :inventoryCode, :serial, :notes)
                    RETURNING id_articulo_individual
                    """)
                    .setParameter("inventoryId", inventoryId)
                    .setParameter("stateId", availableStateId)
                    .setParameter("inventoryCode", code)
                    .setParameter("serial", emptyToNull(request.serial()))
                    .setParameter("notes", emptyToNull(request.description()))
                    .getSingleResult();
            individualId = individualIdValue.intValue();
        }

        movements.recordInitial(actor.user().id, inventoryId,
                individualId, lotId, individual ? BigDecimal.ONE : quantity);

        return new ItemDto(
                individualId == null ? "inv-" + inventoryId : "individual-" + individualId,
                code,
                request.name().trim(),
                displayType(request.type(), isKit),
                request.area().trim(),
                request.category().trim(),
                nullToEmpty(request.capacity()).trim(),
                nullToEmpty(request.material()).trim(),
                isKit ? kitKind : null,
                nullToEmpty(request.kitContents()).trim(),
                individual ? "individual" : "cantidad",
                String.valueOf(laboratoryId),
                request.location().trim(),
                individual ? BigDecimal.ONE : quantity,
                displayUnit(request.unit()),
                minimum,
                "Disponible",
                lotNumber,
                expiration == null ? "" : expiration.toString(),
                nullToEmpty(request.serial()),
                nullToEmpty(request.brand()).trim(),
                nullToEmpty(request.description()),
                !lotNumber.isBlank(),
                expiration != null,
                expiration != null && expiration.isBefore(LocalDate.now()) ? BigDecimal.ZERO : quantity,
                expiration != null && expiration.isBefore(LocalDate.now()) ? quantity : BigDecimal.ZERO);
    }

    private int resolveSubcategoryId(String areaName, String categoryName) {
        List<?> matches = entityManager.createNativeQuery("""
                SELECT sc.id_subcategoria
                FROM subcategorias sc
                JOIN categorias c ON c.id_categoria = sc.id_categoria
                JOIN areas a ON a.id_area = c.id_area
                WHERE lower(a.nombre) = lower(:area)
                  AND lower(sc.nombre) = lower(:category)
                  AND a.estado = TRUE AND c.estado = TRUE AND sc.estado = TRUE
                """)
                .setParameter("area", areaName.trim())
                .setParameter("category", categoryName.trim())
                .getResultList();
        if (matches.isEmpty()) {
            throw new ApiException(422, "La subcategoría no pertenece al área indicada o está inactiva.");
        }
        return ((Number) matches.get(0)).intValue();
    }

    private int resolveTypeId(String type, String kitKind) {
        String lookup = type.trim();
        if (lookup.equalsIgnoreCase("Kit") || lookup.toLowerCase(Locale.ROOT).startsWith("kit ")) {
            lookup = kitKind.equalsIgnoreCase("Consumible")
                    ? "Kit consumible"
                    : "Kit reutilizable";
        } else if (lookup.equalsIgnoreCase("Consumible")) {
            lookup = "Producto consumible";
        }
        return findId("""
                SELECT id_tipo_articulo FROM tipos_articulo WHERE lower(nombre) = lower(:value)
                """, "value", lookup, "El tipo de artículo no existe en el catálogo.");
    }

    private int resolveUnitId(String unit) {
        String abbreviation = unitCode(unit);
        return findId("""
                SELECT id_unidad_medida FROM unidades_medida
                WHERE lower(abreviatura) = lower(:value)
                """, "value", abbreviation, "La unidad de medida no existe en el catálogo.");
    }

    private int resolveLaboratoryId(String value) {
        String candidate = value.trim();
        try {
            int id = Integer.parseInt(candidate);
            if (exists("""
                    SELECT count(*) FROM laboratorios
                    WHERE id_laboratorio = :value AND estado = TRUE
                    """, "value", id)) {
                return id;
            }
        } catch (NumberFormatException ignored) {
        }

        String code = candidate.toUpperCase(Locale.ROOT);
        if (code.matches("LAB-\\d{1,2}")) {
            code = "LAB-" + String.format(Locale.ROOT, "%02d",
                    Integer.parseInt(code.substring(4)));
        } else if (code.matches("LAB\\d{1,2}")) {
            code = "LAB-" + String.format(Locale.ROOT, "%02d",
                    Integer.parseInt(code.substring(3)));
        }
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_laboratorio FROM laboratorios
                WHERE lower(codigo) = lower(:code) AND estado = TRUE
                """)
                .setParameter("code", code)
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(Response.Status.NOT_FOUND, "El laboratorio no existe o está inactivo.");
        }
        return ((Number) rows.get(0)).intValue();
    }

    private int resolveLocationId(int labId, String name) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_ubicacion FROM ubicaciones
                WHERE id_laboratorio = :labId AND lower(nombre) = lower(:name) AND estado = TRUE
                """)
                .setParameter("labId", labId)
                .setParameter("name", name.trim())
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(Response.Status.NOT_FOUND,
                    "La ubicación no existe en el laboratorio indicado.");
        }
        return ((Number) rows.get(0)).intValue();
    }

    private Integer insertLot(int articleId, String lot, LocalDate expiration) {
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO lotes (id_articulo, numero_lote, fecha_vencimiento, estado)
                VALUES (:articleId, :lot, :expiration, 'ACTIVO')
                RETURNING id_lote
                """)
                .setParameter("articleId", articleId)
                .setParameter("lot", lot)
                .setParameter("expiration", expiration)
                .getSingleResult();
        return id.intValue();
    }

    private int resolveArticleState(String state) {
        return findId("""
                SELECT id_estado_articulo FROM estados_articulo
                WHERE lower(nombre) = lower(:value)
                """, "value", state, "Falta el estado de artículo requerido.");
    }

    private void insertAttribute(
            int articleId,
            int subcategoryId,
            String attributeName,
            String value,
            boolean numeric) {
        if (value == null || value.isBlank()) {
            return;
        }
        List<?> rows = entityManager.createNativeQuery("""
                SELECT a.id_atributo, a.tipo_dato
                FROM subcategorias_atributos sa
                JOIN atributos a ON a.id_atributo = sa.id_atributo
                WHERE sa.id_subcategoria = :subcategoryId
                  AND lower(a.nombre) = lower(:name) AND a.estado = TRUE
                """)
                .setParameter("subcategoryId", subcategoryId)
                .setParameter("name", attributeName)
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(422,
                    "La subcategoría no tiene configurado el atributo " + attributeName + ".");
        }
        Object[] attribute = (Object[]) rows.get(0);
        int attributeId = ((Number) attribute[0]).intValue();
        String dataType = ((String) attribute[1]).toUpperCase(Locale.ROOT);
        String textValue = null;
        BigDecimal numericValue = null;
        if (numeric && dataType.equals("NUMERICO")) {
            Matcher matcher = LEADING_NUMBER.matcher(value);
            if (!matcher.find()) {
                throw new ApiException(422, "La capacidad debe comenzar con un valor numérico.");
            }
            numericValue = new BigDecimal(matcher.group(1));
            if (numericValue.scale() > 6) {
                throw new ApiException(422, "El atributo admite hasta seis decimales.");
            }
        } else if (!numeric && dataType.equals("TEXTO")) {
            textValue = value.trim();
        } else {
            throw new ApiException(422,
                    "El tipo de dato del atributo " + attributeName + " no es compatible.");
        }
        entityManager.createNativeQuery("""
                INSERT INTO articulos_atributos
                    (id_articulo, id_atributo, valor_texto, valor_numerico)
                VALUES (:articleId, :attributeId, :textValue, :numericValue)
                """)
                .setParameter("articleId", articleId)
                .setParameter("attributeId", attributeId)
                .setParameter("textValue", textValue)
                .setParameter("numericValue", numericValue)
                .executeUpdate();
    }

    private void validateUnitPrecision(int unitId, BigDecimal quantity, BigDecimal minimum) {
        Object value = entityManager.createNativeQuery("""
                SELECT permite_decimales FROM unidades_medida WHERE id_unidad_medida = :unitId
                """)
                .setParameter("unitId", unitId)
                .getSingleResult();
        boolean decimalsAllowed = (Boolean) value;
        if (!decimalsAllowed && (hasFraction(quantity) || hasFraction(minimum))) {
            throw new ApiException(422, "La unidad seleccionada solo permite cantidades enteras.");
        }
    }

    private int findId(String sql, String parameter, Object value, String message) {
        List<?> rows = entityManager.createNativeQuery(sql)
                .setParameter(parameter, value)
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(422, message);
        }
        return ((Number) rows.get(0)).intValue();
    }

    private boolean exists(String sql, String parameter, Object value) {
        Number count = (Number) entityManager.createNativeQuery(sql)
                .setParameter(parameter, value)
                .getSingleResult();
        return count.longValue() > 0;
    }

    private String unitCode(String unit) {
        return switch (unit.trim().toLowerCase(Locale.ROOT)) {
            case "unidad", "und" -> "UND";
            case "kit" -> "KIT";
            case "caja", "cja" -> "CJA";
            case "litro", "l" -> "L";
            case "mililitro", "ml" -> "mL";
            case "kilogramo", "kg" -> "kg";
            case "gramo", "g" -> "g";
            case "metro", "m" -> "m";
            default -> unit.trim();
        };
    }

    private String displayUnit(String unit) {
        return switch (unitCode(unit).toLowerCase(Locale.ROOT)) {
            case "und" -> "unidad";
            case "kit" -> "kit";
            case "cja" -> "caja";
            case "l" -> "litro";
            case "ml" -> "mililitro";
            case "kg" -> "kilogramo";
            case "g" -> "gramo";
            case "m" -> "metro";
            default -> unit;
        };
    }

    private boolean isIntegerUnit(String unit) {
        String code = unitCode(unit).toLowerCase(Locale.ROOT);
        return code.equals("und") || code.equals("kit") || code.equals("cja");
    }

    private boolean hasFraction(BigDecimal value) {
        return value.stripTrailingZeros().scale() > 0;
    }

    private LocalDate parseExpiration(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (RuntimeException exception) {
            throw new ApiException(422, "La fecha de vencimiento debe tener formato AAAA-MM-DD.");
        }
    }

    private String displayType(String type, boolean kit) {
        return kit ? "Kit" : type.trim();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
