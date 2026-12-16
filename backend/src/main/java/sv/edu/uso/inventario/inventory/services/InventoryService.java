package sv.edu.uso.inventario.inventory.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.inventory.models.InventorySnapshotDto;
import sv.edu.uso.inventario.inventory.models.ItemDto;
import sv.edu.uso.inventario.inventory.models.LaboratoryDto;
import sv.edu.uso.inventario.inventory.models.MovementDto;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.security.BusinessRole;
import sv.edu.uso.inventario.users.models.PublicUserDto;
import sv.edu.uso.inventario.users.services.UserService;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ApplicationScoped
public class InventoryService {
    @PersistenceContext
    EntityManager entityManager;

    @Inject
    UserService users;

    public InventorySnapshotDto snapshot(AuthUser actor) {
        boolean globalScope = actor.hasRole(BusinessRole.ADMIN);
        Set<Integer> laboratoryIds = actor.laboratoryIds();
        if (!globalScope && laboratoryIds.isEmpty()) {
            return new InventorySnapshotDto(List.of(), List.of(), List.of(), List.of());
        }

        List<LaboratoryDto> labs = findLaboratories(globalScope, laboratoryIds);
        List<ItemDto> items = findItems(globalScope, laboratoryIds);
        List<MovementDto> movements = actor.hasPermission("TRAZABILIDAD")
                ? findMovements(globalScope, laboratoryIds)
                : List.of();
        List<PublicUserDto> publicUsers = actor.hasPermission("USUARIOS")
                ? users.findActivePublicUsers()
                : List.of();
        return new InventorySnapshotDto(labs, items, movements, publicUsers);
    }

    private List<LaboratoryDto> findLaboratories(boolean globalScope, Set<Integer> labIds) {
        String scope = globalScope ? "" : "WHERE l.id_laboratorio IN (:labIds)";
        var query = entityManager.createNativeQuery("""
                SELECT l.id_laboratorio, l.nombre, l.codigo, l.descripcion,
                       COALESCE(
                           MAX(CASE WHEN lower(tu.nombre) = 'bodega física' THEN u.nombre END),
                           MAX(u.nombre), ''
                       ) AS storage_name,
                       CASE WHEN bool_or(lower(tu.nombre) = 'bodega física')
                            THEN 'bodega' ELSE 'uso_directo' END AS storage_type,
                       COALESCE(string_agg(DISTINCT u.nombre, '|' ORDER BY u.nombre), '') AS locations
                FROM laboratorios l
                LEFT JOIN ubicaciones u ON u.id_laboratorio = l.id_laboratorio AND u.estado = TRUE
                LEFT JOIN tipos_ubicacion tu ON tu.id_tipo_ubicacion = u.id_tipo_ubicacion
                """ + scope + """
                GROUP BY l.id_laboratorio, l.nombre, l.codigo, l.descripcion
                ORDER BY l.id_laboratorio
                """);
        if (!globalScope) {
            query.setParameter("labIds", labIds);
        }
        List<LaboratoryDto> result = new ArrayList<>();
        for (Object row : query.getResultList()) {
            Object[] values = (Object[]) row;
            String locations = (String) values[6];
            result.add(new LaboratoryDto(
                    String.valueOf(values[0]),
                    (String) values[1],
                    (String) values[2],
                    (String) values[3],
                    (String) values[4],
                    (String) values[5],
                    locations.isBlank() ? List.of() : List.of(locations.split("\\|"))));
        }
        return result;
    }

    private List<ItemDto> findItems(boolean globalScope, Set<Integer> labIds) {
        String scope = globalScope ? "" : "AND l.id_laboratorio IN (:labIds)";
        var query = entityManager.createNativeQuery("""
                SELECT
                    CASE WHEN ai.id_articulo_individual IS NULL
                         THEN 'inv-' || inv.id_inventario::text
                         ELSE 'individual-' || ai.id_articulo_individual::text END,
                    a.codigo,
                    a.nombre,
                    CASE WHEN ta.nombre ILIKE 'Kit%' THEN 'Kit'
                         WHEN ta.es_consumible THEN 'Consumible' ELSE ta.nombre END,
                    ar.nombre,
                    sc.nombre,
                    COALESCE(cap.value, ''),
                    COALESCE(mat.value, ''),
                    CASE WHEN ta.nombre ILIKE 'Kit%'
                         THEN CASE WHEN ta.es_consumible THEN 'Consumible' ELSE 'Reutilizable' END
                         ELSE NULL END,
                    COALESCE(kit.contents, ''),
                    CASE WHEN ai.id_articulo_individual IS NOT NULL OR a.controla_serie
                         THEN 'individual' ELSE 'cantidad' END,
                    l.id_laboratorio,
                    u.nombre,
                    CASE WHEN ai.id_articulo_individual IS NOT NULL
                         THEN CASE WHEN ea.nombre = 'Dado de baja' THEN 0 ELSE 1 END
                         ELSE inv.cantidad_disponible END,
                    CASE lower(um.abreviatura)
                        WHEN 'und' THEN 'unidad' WHEN 'caja' THEN 'caja'
                        WHEN 'cja' THEN 'caja' WHEN 'l' THEN 'litro' WHEN 'litro' THEN 'litro'
                        WHEN 'ml' THEN 'mililitro' WHEN 'kg' THEN 'kilogramo'
                        WHEN 'g' THEN 'gramo' WHEN 'm' THEN 'metro'
                        WHEN 'kit' THEN 'kit' ELSE um.abreviatura END,
                    inv.stock_minimo,
                    CASE WHEN ai.id_articulo_individual IS NOT NULL THEN ea.nombre
                         ELSE 'Disponible' END,
                    COALESCE(lot.numero_lote, ''),
                    lot.fecha_vencimiento,
                    COALESCE(ai.numero_serie, ''),
                    COALESCE(a.marca_modelo, ''),
                    COALESCE(a.descripcion, ''),
                    a.controla_lote,
                    a.controla_vencimiento,
                    CASE WHEN a.controla_lote THEN COALESCE(lot_balance.usable, 0)
                         ELSE inv.cantidad_disponible END,
                    COALESCE(lot_balance.expired, 0)
                FROM inventarios inv
                JOIN articulos a ON a.id_articulo = inv.id_articulo
                JOIN tipos_articulo ta ON ta.id_tipo_articulo = a.id_tipo_articulo
                JOIN unidades_medida um ON um.id_unidad_medida = a.id_unidad_medida
                JOIN subcategorias sc ON sc.id_subcategoria = a.id_subcategoria
                JOIN categorias c ON c.id_categoria = sc.id_categoria
                JOIN areas ar ON ar.id_area = c.id_area
                JOIN ubicaciones u ON u.id_ubicacion = inv.id_ubicacion
                JOIN laboratorios l ON l.id_laboratorio = u.id_laboratorio
                LEFT JOIN articulos_individuales ai ON ai.id_inventario = inv.id_inventario
                LEFT JOIN estados_articulo ea ON ea.id_estado_articulo = ai.id_estado_articulo
                LEFT JOIN LATERAL (
                    SELECT COALESCE(aa.valor_texto, aa.valor_numerico::text, aa.valor_booleano::text)
                           || CASE WHEN um_attr.abreviatura IS NULL THEN ''
                                   ELSE ' ' || um_attr.abreviatura END AS value
                    FROM articulos_atributos aa
                    JOIN atributos at ON at.id_atributo = aa.id_atributo
                    LEFT JOIN unidades_medida um_attr ON um_attr.id_unidad_medida = at.id_unidad_medida
                    WHERE aa.id_articulo = a.id_articulo AND lower(at.nombre) = 'capacidad'
                    LIMIT 1
                ) cap ON TRUE
                LEFT JOIN LATERAL (
                    SELECT COALESCE(aa.valor_texto, aa.valor_numerico::text, aa.valor_booleano::text) AS value
                    FROM articulos_atributos aa
                    JOIN atributos at ON at.id_atributo = aa.id_atributo
                    WHERE aa.id_articulo = a.id_articulo AND lower(at.nombre) = 'material'
                    LIMIT 1
                ) mat ON TRUE
                LEFT JOIN LATERAL (
                    SELECT COALESCE(k.descripcion, string_agg(component.nombre || ' x ' || kd.cantidad::text, ', '))
                           AS contents
                    FROM kits k
                    LEFT JOIN kits_detalle kd ON kd.id_kit = k.id_kit
                    LEFT JOIN articulos component ON component.id_articulo = kd.id_articulo_componente
                    WHERE k.id_articulo = a.id_articulo
                    GROUP BY k.id_kit, k.descripcion
                    LIMIT 1
                ) kit ON TRUE
                LEFT JOIN LATERAL (
                    SELECT lo.numero_lote, lo.fecha_vencimiento
                    FROM inventarios_lotes il
                    JOIN lotes lo ON lo.id_lote = il.id_lote
                    WHERE il.id_inventario = inv.id_inventario
                    ORDER BY (il.cantidad_disponible > 0 AND lo.estado = 'ACTIVO'
                              AND (lo.fecha_vencimiento IS NULL OR lo.fecha_vencimiento >= CURRENT_DATE)) DESC,
                             (il.cantidad_disponible > 0) DESC,
                             lo.fecha_vencimiento NULLS LAST, lo.id_lote
                    LIMIT 1
                ) lot ON TRUE
                LEFT JOIN LATERAL (
                    SELECT SUM(il.cantidad_disponible) FILTER (
                               WHERE lo.estado = 'ACTIVO'
                                 AND (lo.fecha_vencimiento IS NULL OR lo.fecha_vencimiento >= CURRENT_DATE)) AS usable,
                           SUM(il.cantidad_disponible) FILTER (
                               WHERE lo.fecha_vencimiento < CURRENT_DATE) AS expired
                    FROM inventarios_lotes il
                    JOIN lotes lo ON lo.id_lote = il.id_lote
                    WHERE il.id_inventario = inv.id_inventario
                      AND il.cantidad_disponible > 0
                ) lot_balance ON TRUE
                WHERE a.estado = TRUE AND u.estado = TRUE AND l.estado = TRUE
                  AND (NOT a.controla_serie OR ai.id_articulo_individual IS NOT NULL)
                """ + scope + """
                ORDER BY l.id_laboratorio, a.id_articulo, inv.id_inventario,
                         ai.id_articulo_individual
                """);
        if (!globalScope) {
            query.setParameter("labIds", labIds);
        }
        List<ItemDto> result = new ArrayList<>();
        for (Object row : query.getResultList()) {
            Object[] values = (Object[]) row;
            result.add(new ItemDto(
                    (String) values[0],
                    (String) values[1],
                    (String) values[2],
                    (String) values[3],
                    (String) values[4],
                    (String) values[5],
                    (String) values[6],
                    (String) values[7],
                    (String) values[8],
                    (String) values[9],
                    (String) values[10],
                    String.valueOf(values[11]),
                    (String) values[12],
                    (BigDecimal) values[13],
                    (String) values[14],
                    (BigDecimal) values[15],
                    (String) values[16],
                    (String) values[17],
                    values[18] == null ? "" : values[18].toString(),
                    (String) values[19],
                    (String) values[20],
                    (String) values[21],
                    (Boolean) values[22],
                    (Boolean) values[23],
                    (BigDecimal) values[24],
                    (BigDecimal) values[25]));
        }
        return result;
    }

    private List<MovementDto> findMovements(boolean globalScope, Set<Integer> labIds) {
        String scope = globalScope ? "" : "AND l.id_laboratorio IN (:labIds)";
        var query = entityManager.createNativeQuery("""
                SELECT m.id_movimiento, m.codigo, m.fecha_movimiento, tm.codigo, tm.nombre,
                       inv.id_inventario, md.id_articulo_individual,
                       a.codigo, a.nombre, l.id_laboratorio, l.nombre, u.nombre,
                       md.cantidad, md.variacion_disponible, md.saldo_disponible_anterior,
                       md.saldo_disponible_posterior, COALESCE(m.motivo, ''),
                       usr.nombres, usr.apellidos, um.abreviatura
                FROM movimientos_inventario m
                JOIN tipos_movimiento tm ON tm.id_tipo_movimiento = m.id_tipo_movimiento
                JOIN usuarios usr ON usr.id_usuario = m.id_usuario
                JOIN movimientos_inventario_detalle md ON md.id_movimiento = m.id_movimiento
                JOIN inventarios inv ON inv.id_inventario = md.id_inventario
                JOIN articulos a ON a.id_articulo = inv.id_articulo
                JOIN unidades_medida um ON um.id_unidad_medida = a.id_unidad_medida
                JOIN ubicaciones u ON u.id_ubicacion = inv.id_ubicacion
                JOIN laboratorios l ON l.id_laboratorio = u.id_laboratorio
                WHERE m.estado = 'CONFIRMADO'
                """ + scope + """
                ORDER BY m.fecha_movimiento DESC, m.id_movimiento DESC, md.id_movimiento_detalle
                """);
        if (!globalScope) {
            query.setParameter("labIds", labIds);
        }
        Map<String, List<Object[]>> grouped = new LinkedHashMap<>();
        for (Object raw : query.getResultList()) {
            Object[] row = (Object[]) raw;
            String group = row[0] + "|" + row[7] + "|"
                    + ("TRASLADO".equals(row[3]) ? row[6] : row[5] + "|" + row[6]);
            grouped.computeIfAbsent(group, ignored -> new ArrayList<>()).add(row);
        }
        Map<Long, Integer> groupsPerMovement = new LinkedHashMap<>();
        for (List<Object[]> rows : grouped.values()) {
            groupsPerMovement.merge(((Number) rows.get(0)[0]).longValue(), 1, Integer::sum);
        }

        List<MovementDto> result = new ArrayList<>();
        for (List<Object[]> rows : grouped.values()) {
            Object[] first = rows.get(0);
            boolean transfer = "TRASLADO".equals(first[3]);
            List<Object[]> sourceRows = transfer
                    ? rows.stream().filter(row -> ((BigDecimal) row[13]).signum() < 0).toList()
                    : rows;
            if (sourceRows.isEmpty()) {
                sourceRows = rows;
            }
            Object[] origin = sourceRows.get(0);
            Object[] destination = rows.stream()
                    .filter(row -> ((BigDecimal) row[13]).signum() > 0 && row != origin)
                    .findFirst()
                    .orElse(null);
            long movementId = ((Number) origin[0]).longValue();
            int inventoryId = ((Number) origin[5]).intValue();
            String individualId = origin[6] == null ? null : String.valueOf(origin[6]);
            String rowId = groupsPerMovement.get(movementId) == 1 ? String.valueOf(movementId)
                    : movementId + "-" + inventoryId + (individualId == null ? "" : "-" + individualId);
            BigDecimal delta = sourceRows.stream()
                    .map(row -> (BigDecimal) row[13])
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal quantity = sourceRows.stream()
                    .map(row -> ((BigDecimal) row[12]).abs())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Object[] lastSource = sourceRows.get(sourceRows.size() - 1);
            String code = (String) origin[3];
            String operation = operationName(code, (String) origin[4]);
            result.add(new MovementDto(
                    rowId,
                    (String) origin[1],
                    instant(origin[2]),
                    operation,
                    individualId == null ? "inv-" + inventoryId : "individual-" + individualId,
                    (String) origin[8],
                    String.valueOf(origin[9]),
                    (String) origin[10],
                    (String) origin[11],
                    quantity,
                    "TRASLADO".equals(code) && individualId != null ? BigDecimal.ZERO : delta,
                    displayUnit((String) origin[19]),
                    transfer && individualId != null ? BigDecimal.ONE : (BigDecimal) origin[14],
                    transfer && individualId != null ? BigDecimal.ONE : (BigDecimal) lastSource[15],
                    (String) origin[16],
                    (origin[17] + " " + origin[18]).toString().trim(),
                    destination == null ? null : String.valueOf(destination[9]),
                    destination == null ? null : (String) destination[11],
                    destination == null ? null : destination[6] == null
                            ? "inv-" + destination[5] : "individual-" + destination[6]));
        }
        return result;
    }

    private String operationName(String code, String databaseName) {
        return switch (code) {
            case "ENTRADA" -> "Entrada";
            case "CONSUMO" -> "Consumo";
            case "TRASLADO" -> "Traslado";
            case "BAJA" -> "Baja";
            case "AJUSTE_POS", "AJUSTE_NEG" -> "Ajuste por conteo";
            default -> databaseName;
        };
    }

    private Instant instant(Object value) {
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof java.time.OffsetDateTime offsetDateTime) {
            return offsetDateTime.toInstant();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        }
        if (value instanceof LocalDate date) {
            return date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        }
        throw new ApiException(Response.Status.INTERNAL_SERVER_ERROR,
                "La base de datos devolvió un formato de fecha no compatible.");
    }

    private String displayUnit(String abbreviation) {
        return switch (abbreviation.toLowerCase(java.util.Locale.ROOT)) {
            case "und" -> "unidad";
            case "cja" -> "caja";
            case "l" -> "litro";
            case "ml" -> "mililitro";
            case "kg" -> "kilogramo";
            case "g" -> "gramo";
            case "m" -> "metro";
            case "kit" -> "kit";
            default -> abbreviation;
        };
    }
}
