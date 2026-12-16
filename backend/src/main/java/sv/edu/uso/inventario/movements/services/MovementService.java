package sv.edu.uso.inventario.movements.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import sv.edu.uso.inventario.common.services.ApiException;
import sv.edu.uso.inventario.inventory.models.MovementDto;
import sv.edu.uso.inventario.movements.models.MovementRequest;
import sv.edu.uso.inventario.security.AuthUser;
import sv.edu.uso.inventario.security.BusinessRole;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@ApplicationScoped
public class MovementService {
    @PersistenceContext
    EntityManager entityManager;

    @Transactional
    public MovementDto create(AuthUser actor, MovementRequest request) {
        String operation = request.operation().trim();
        String permission = permissionFor(operation);
        if (!actor.hasPermission(permission)) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "No tiene permiso para registrar esta operación.");
        }
        BigDecimal quantity = request.quantity();
        if (quantity.scale() > 6) {
            throw new ApiException(422, "Las cantidades admiten hasta seis decimales.");
        }
        if ("Ajuste por conteo".equalsIgnoreCase(operation)) {
            if (quantity.signum() < 0) {
                throw new ApiException(422, "El conteo no puede ser negativo.");
            }
        } else if (quantity.signum() <= 0) {
            throw new ApiException(422, "La cantidad debe ser mayor que cero.");
        }

        ItemState item = lockItem(request.itemId());
        if (!item.unitAllowsDecimals && hasFraction(quantity)) {
            throw new ApiException(422, "La unidad de medida solo permite cantidades enteras.");
        }
        if (!item.active) {
            throw new ApiException(Response.Status.CONFLICT, "El artículo está dado de baja.");
        }
        ensureLaboratoryAccess(actor, item.laboratoryId);
        if (item.individualId != null && quantity.compareTo(BigDecimal.ONE) != 0) {
            throw new ApiException(422, "Los bienes individuales se mueven de uno en uno.");
        }

        String reason = request.reason().trim();
        if (reason.isEmpty()) {
            throw new ApiException(422, "El motivo del movimiento es obligatorio.");
        }
        return switch (operation.toLowerCase(Locale.ROOT)) {
            case "entrada" -> registerEntry(actor, item, quantity, reason, request);
            case "consumo" -> registerConsumption(actor, item, quantity, reason);
            case "traslado" -> registerTransfer(actor, item, quantity, reason, request);
            case "baja" -> registerWriteOff(actor, item, quantity, reason);
            case "ajuste por conteo" -> registerAdjustment(actor, item, quantity, reason);
            default -> throw new ApiException(422, "La operación de inventario no está permitida.");
        };
    }

    @Transactional
    public void recordInitial(
            int userId,
            int inventoryId,
            Integer individualId,
            Integer lotId,
            BigDecimal quantity) {
        ItemState item = lockInventory(inventoryId, individualId);
        BigDecimal previous = BigDecimal.ZERO;
        long movementId = insertMovement(userId, "ENTRADA", "Registro inicial del artículo");
        Integer inventoryLotId = lotId == null ? null : findInventoryLot(inventoryId, lotId);
        recordDetail(movementId, inventoryId, inventoryLotId, individualId,
                quantity, quantity, previous, quantity);
        insertAudit(userId, movementId, "INSERT", item.name, previous, quantity);
    }

    private MovementDto registerEntry(
            AuthUser actor,
            ItemState item,
            BigDecimal quantity,
            String reason,
            MovementRequest request) {
        if (item.individualId != null || item.individualTracking) {
            throw new ApiException(422,
                    "Los bienes individuales se registran individualmente, no mediante entradas.");
        }
        BigDecimal previous = item.available;
        BigDecimal next = previous.add(quantity);
        Integer lotId = null;
        Integer inventoryLotId = null;
        if (item.tracksLots) {
            String lotNumber = emptyToNull(request.lot());
            if (lotNumber == null) {
                throw new ApiException(422, "Debe especificar el número de lote para este artículo.");
            }
            LocalDate expiration = parseDate(request.expiration());
            if (item.tracksExpiration && expiration == null) {
                throw new ApiException(422, "Debe especificar el vencimiento para este artículo.");
            }
            if (!item.tracksExpiration && expiration != null) {
                throw new ApiException(422, "El artículo no está configurado para controlar vencimiento.");
            }
            lotId = findOrCreateLot(item.articleId, lotNumber, request.expiration());
            inventoryLotId = findOrCreateInventoryLot(item.inventoryId, lotId);
            updateLotBalance(inventoryLotId, quantity);
        } else if ((request.lot() != null && !request.lot().isBlank())
                || (request.expiration() != null && !request.expiration().isBlank())) {
            throw new ApiException(422, "El artículo no está configurado para controlar lotes.");
        }
        updateAvailable(item.inventoryId, next);
        long movementId = insertMovement(actor.user().id, "ENTRADA", reason);
        recordDetail(movementId, item.inventoryId, inventoryLotId, null,
                quantity, quantity, previous, next);
        insertAudit(actor.user().id, movementId, "ENTRADA", item.name, previous, next);
        return dto(actor, item, movementId, reason, "Entrada", quantity, quantity, previous, next,
                null, null, null);
    }

    private MovementDto registerConsumption(
            AuthUser actor, ItemState item, BigDecimal quantity, String reason) {
        if (item.individualId != null || item.individualTracking) {
            throw new ApiException(422, "No se puede consumir un bien individual.");
        }
        if (!item.consumable) {
            throw new ApiException(422, "Solo se pueden consumir artículos consumibles.");
        }
        BigDecimal previous = item.available;
        if (quantity.compareTo(previous) > 0) {
            throw new ApiException(Response.Status.CONFLICT,
                    "La cantidad supera las existencias disponibles.");
        }
        BigDecimal next = previous.subtract(quantity);
        List<LotAllocation> allocations = item.tracksLots
                ? allocateLots(item.inventoryId, quantity, true)
                : List.of(new LotAllocation(null, quantity));
        if (item.tracksLots && allocations.isEmpty()) {
            throw new ApiException(Response.Status.CONFLICT,
                    "No hay saldo suficiente en lotes activos y no vencidos.");
        }

        updateAvailable(item.inventoryId, next);
        long movementId = insertMovement(actor.user().id, "CONSUMO", reason);
        BigDecimal detailBalance = previous;
        for (LotAllocation allocation : allocations) {
            if (allocation.inventoryLotId != null) {
                updateLotBalance(allocation.inventoryLotId, allocation.quantity.negate());
            }
            BigDecimal detailNext = detailBalance.subtract(allocation.quantity);
            recordDetail(movementId, item.inventoryId, allocation.inventoryLotId, null,
                    allocation.quantity, allocation.quantity.negate(), detailBalance, detailNext);
            detailBalance = detailNext;
        }
        insertAudit(actor.user().id, movementId, "CONSUMO", item.name, previous, next);
        return dto(actor, item, movementId, reason, "Consumo", quantity, quantity.negate(),
                previous, next, null, null, null);
    }

    private MovementDto registerTransfer(
            AuthUser actor,
            ItemState item,
            BigDecimal quantity,
            String reason,
            MovementRequest request) {
        if (request.destinationLabId() == null || request.destinationLocation() == null) {
            throw new ApiException(422, "Debe especificar el laboratorio y la ubicación destino.");
        }
        int destinationLabId = resolveLaboratoryId(request.destinationLabId());
        int destinationLocationId = resolveLocationId(
                destinationLabId, request.destinationLocation());
        ensureLaboratoryAccess(actor, destinationLabId);
        if (destinationLabId == item.laboratoryId && destinationLocationId == item.locationId) {
            throw new ApiException(422, "El origen y el destino del traslado deben ser diferentes.");
        }
        if (item.individualTracking && item.individualId == null) {
            throw new ApiException(422,
                    "Seleccione el bien individual específico que desea trasladar.");
        }
        BigDecimal previous = item.available;
        if (quantity.compareTo(previous) > 0) {
            throw new ApiException(Response.Status.CONFLICT,
                    "La cantidad supera las existencias disponibles.");
        }

        List<LotAllocation> allocations = item.tracksLots
                ? allocateLots(item.inventoryId, quantity, false)
                : List.of(new LotAllocation(null, quantity));
        if (item.tracksLots && allocations.isEmpty()) {
            throw new ApiException(Response.Status.CONFLICT,
                    "No hay saldo suficiente para trasladar en los lotes.");
        }

        int destinationInventoryId = findOrCreateInventory(item.articleId, destinationLocationId);
        BigDecimal destinationPrevious = inventoryAvailable(destinationInventoryId, true);
        BigDecimal destinationNext = destinationPrevious.add(quantity);
        BigDecimal sourceNext = previous.subtract(quantity);
        updateAvailable(item.inventoryId, sourceNext);
        updateAvailable(destinationInventoryId, destinationNext);

        List<LotAllocation> targetAllocations = new ArrayList<>();
        for (LotAllocation allocation : allocations) {
            if (allocation.inventoryLotId == null) {
                targetAllocations.add(allocation);
                continue;
            }
            int lotId = lotIdForInventoryLot(allocation.inventoryLotId);
            int targetLotId = findOrCreateInventoryLot(destinationInventoryId, lotId);
            updateLotBalance(allocation.inventoryLotId, allocation.quantity.negate());
            updateLotBalance(targetLotId, allocation.quantity);
            targetAllocations.add(new LotAllocation(targetLotId, allocation.quantity));
        }

        long movementId = insertMovement(actor.user().id, "TRASLADO", reason);
        BigDecimal sourceBalance = previous;
        for (LotAllocation allocation : allocations) {
            BigDecimal detailNext = sourceBalance.subtract(allocation.quantity);
            recordDetail(movementId, item.inventoryId, allocation.inventoryLotId, item.individualId,
                    allocation.quantity, allocation.quantity.negate(), sourceBalance, detailNext);
            sourceBalance = detailNext;
        }
        BigDecimal targetBalance = destinationPrevious;
        for (LotAllocation allocation : targetAllocations) {
            BigDecimal detailNext = targetBalance.add(allocation.quantity);
            recordDetail(movementId, destinationInventoryId, allocation.inventoryLotId,
                    item.individualId, allocation.quantity, allocation.quantity,
                    targetBalance, detailNext);
            targetBalance = detailNext;
        }
        if (item.individualId != null) {
            entityManager.createNativeQuery("""
                    UPDATE articulos_individuales
                    SET id_inventario = :destinationInventoryId
                    WHERE id_articulo_individual = :individualId
                    """)
                    .setParameter("destinationInventoryId", destinationInventoryId)
                    .setParameter("individualId", item.individualId)
                    .executeUpdate();
        }
        insertAudit(actor.user().id, movementId, "TRASLADO", item.name, previous, sourceNext);
        return dto(actor, item, movementId, reason, "Traslado", quantity,
                item.individualId == null ? quantity.negate() : BigDecimal.ZERO,
                item.individualId == null ? previous : BigDecimal.ONE,
                item.individualId == null ? sourceNext : BigDecimal.ONE,
                String.valueOf(destinationLabId),
                request.destinationLocation(),
                item.individualId == null ? "inv-" + destinationInventoryId
                        : "individual-" + item.individualId);
    }

    private MovementDto registerWriteOff(
            AuthUser actor, ItemState item, BigDecimal quantity, String reason) {
        BigDecimal previous = item.available;
        if (quantity.compareTo(previous) > 0) {
            throw new ApiException(Response.Status.CONFLICT,
                    "La cantidad supera las existencias disponibles.");
        }
        BigDecimal next = previous.subtract(quantity);
        Integer stateId = null;
        if (item.individualId != null) {
            stateId = findArticleState("Dado de baja");
        } else if (item.individualTracking) {
            throw new ApiException(422, "Seleccione el bien individual que desea dar de baja.");
        }
        List<LotAllocation> allocations = item.tracksLots
                ? allocateLots(item.inventoryId, quantity, false)
                : List.of(new LotAllocation(null, quantity));
        if (item.tracksLots && allocations.isEmpty()) {
            throw new ApiException(Response.Status.CONFLICT,
                    "No hay saldo suficiente en los lotes.");
        }
        updateAvailable(item.inventoryId, next);
        long movementId = insertMovement(actor.user().id, "BAJA", reason);
        BigDecimal detailBalance = previous;
        for (LotAllocation allocation : allocations) {
            if (allocation.inventoryLotId != null) {
                updateLotBalance(allocation.inventoryLotId, allocation.quantity.negate());
            }
            BigDecimal detailNext = detailBalance.subtract(allocation.quantity);
            recordDetail(movementId, item.inventoryId, allocation.inventoryLotId, item.individualId,
                    allocation.quantity, allocation.quantity.negate(), detailBalance, detailNext);
            detailBalance = detailNext;
        }
        if (stateId != null) {
            entityManager.createNativeQuery("""
                    UPDATE articulos_individuales
                    SET id_estado_articulo = :stateId
                    WHERE id_articulo_individual = :individualId
                    """)
                    .setParameter("stateId", stateId)
                    .setParameter("individualId", item.individualId)
                    .executeUpdate();
        }
        insertAudit(actor.user().id, movementId, "BAJA", item.name, previous, next);
        return dto(actor, item, movementId, reason, "Baja", quantity, quantity.negate(),
                previous, next, null, null, null);
    }

    private MovementDto registerAdjustment(
            AuthUser actor, ItemState item, BigDecimal counted, String reason) {
        if (item.individualId != null || item.individualTracking) {
            throw new ApiException(422, "El ajuste por conteo no está permitido para bienes individuales.");
        }
        if (item.tracksLots) {
            throw new ApiException(422,
                    "El ajuste de artículos por lote debe especificar el lote; no se puede ajustar el total.");
        }
        BigDecimal previous = item.available;
        if (counted.compareTo(previous) == 0) {
            throw new ApiException(422, "El conteo debe ser diferente al saldo actual.");
        }
        BigDecimal delta = counted.subtract(previous);
        String movementType = delta.signum() > 0 ? "AJUSTE_POS" : "AJUSTE_NEG";
        long movementId = insertMovement(actor.user().id, movementType, reason);
        updateAvailable(item.inventoryId, counted);
        recordDetail(movementId, item.inventoryId, null, null,
                delta.abs(), delta, previous, counted);
        insertAudit(actor.user().id, movementId, "AJUSTE", item.name, previous, counted);
        return dto(actor, item, movementId, reason, "Ajuste por conteo", delta.abs(), delta,
                previous, counted, null, null, null);
    }

    private ItemState lockItem(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            throw new ApiException(422, "Debe especificar el artículo.");
        }
        Integer individualId = null;
        Integer inventoryId;
        if (itemId.startsWith("individual-")) {
            individualId = parseId(itemId.substring("individual-".length()));
            List<?> inventoryRows = entityManager.createNativeQuery("""
                    SELECT id_inventario FROM articulos_individuales
                    WHERE id_articulo_individual = :individualId
                    """)
                    .setParameter("individualId", individualId)
                    .getResultList();
            if (inventoryRows.isEmpty()) {
                throw new ApiException(Response.Status.NOT_FOUND, "El bien individual no existe.");
            }
            inventoryId = ((Number) inventoryRows.get(0)).intValue();
        } else {
            String rawId = itemId.startsWith("inv-") ? itemId.substring(4) : itemId;
            inventoryId = parseId(rawId);
        }
        return lockInventory(inventoryId, individualId);
    }

    private ItemState lockInventory(int inventoryId, Integer individualId) {
        String individualClause = individualId == null ? "ai.id_articulo_individual IS NULL"
                : "ai.id_articulo_individual = :individualId";
        var query = entityManager.createNativeQuery("""
                SELECT inv.id_inventario, inv.id_articulo, inv.id_ubicacion,
                       inv.cantidad_disponible, a.estado, a.nombre, a.codigo,
                       a.controla_lote, a.controla_vencimiento, a.controla_serie,
                       ta.es_consumible, u.id_laboratorio, u.nombre, l.nombre,
                       um.abreviatura, um.permite_decimales,
                       ai.id_articulo_individual, ea.nombre,
                       (SELECT count(*) FROM articulos_individuales all_ai
                        WHERE all_ai.id_inventario = inv.id_inventario)
                FROM inventarios inv
                JOIN articulos a ON a.id_articulo = inv.id_articulo
                JOIN tipos_articulo ta ON ta.id_tipo_articulo = a.id_tipo_articulo
                JOIN unidades_medida um ON um.id_unidad_medida = a.id_unidad_medida
                JOIN ubicaciones u ON u.id_ubicacion = inv.id_ubicacion
                JOIN laboratorios l ON l.id_laboratorio = u.id_laboratorio
                LEFT JOIN articulos_individuales ai ON ai.id_inventario = inv.id_inventario
                LEFT JOIN estados_articulo ea ON ea.id_estado_articulo = ai.id_estado_articulo
                WHERE inv.id_inventario = :inventoryId
                """ + " AND " + individualClause + " FOR UPDATE OF inv")
                .setParameter("inventoryId", inventoryId);
        if (individualId != null) {
            query.setParameter("individualId", individualId);
        }
        List<?> rows = query.getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(Response.Status.NOT_FOUND, "El artículo no existe.");
        }
        Object[] row = (Object[]) rows.get(0);
        boolean available = individualId == null || "Disponible".equalsIgnoreCase((String) row[17]);
        if (individualId != null && !available) {
            throw new ApiException(Response.Status.CONFLICT,
                    "El bien individual no está disponible.");
        }
        return new ItemState(
                ((Number) row[0]).intValue(),
                ((Number) row[1]).intValue(),
                ((Number) row[2]).intValue(),
                (BigDecimal) row[3],
                (Boolean) row[4],
                (String) row[5],
                (String) row[6],
                (Boolean) row[7],
                (Boolean) row[8],
                (Boolean) row[9],
                (Boolean) row[10],
                ((Number) row[11]).intValue(),
                (String) row[12],
                (String) row[13],
                (String) row[14],
                (Boolean) row[15],
                individualId,
                ((Number) row[18]).longValue() > 0);
    }

    private long insertMovement(int userId, String typeCode, String reason) {
        List<?> typeRows = entityManager.createNativeQuery("""
                SELECT id_tipo_movimiento FROM tipos_movimiento WHERE codigo = :code
                """)
                .setParameter("code", typeCode)
                .getResultList();
        if (typeRows.isEmpty()) {
            throw new ApiException(422,
                    "No existe el tipo de movimiento requerido en el catálogo.");
        }
        Number typeId = (Number) typeRows.get(0);
        String code = "MOV-" + UUID.randomUUID().toString().replace("-", "");
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO movimientos_inventario
                    (id_tipo_movimiento, id_usuario, codigo, fecha_movimiento, motivo, estado)
                VALUES (:typeId, :userId, :code, :date, :reason, 'CONFIRMADO')
                RETURNING id_movimiento
                """)
                .setParameter("typeId", typeId.intValue())
                .setParameter("userId", userId)
                .setParameter("code", code)
                .setParameter("date", Instant.now())
                .setParameter("reason", reason)
                .getSingleResult();
        return id.longValue();
    }

    private void recordDetail(
            long movementId,
            int inventoryId,
            Integer inventoryLotId,
            Integer individualId,
            BigDecimal quantity,
            BigDecimal delta,
            BigDecimal previous,
            BigDecimal next) {
        entityManager.createNativeQuery("""
                INSERT INTO movimientos_inventario_detalle
                    (id_movimiento, id_inventario, id_inventario_lote, id_articulo_individual,
                     cantidad, variacion_disponible, saldo_disponible_anterior,
                     saldo_disponible_posterior)
                VALUES (:movementId, :inventoryId, :lotId, :individualId,
                        :quantity, :delta, :previous, :next)
                """)
                .setParameter("movementId", movementId)
                .setParameter("inventoryId", inventoryId)
                .setParameter("lotId", inventoryLotId)
                .setParameter("individualId", individualId)
                .setParameter("quantity", quantity)
                .setParameter("delta", delta)
                .setParameter("previous", previous)
                .setParameter("next", next)
                .executeUpdate();
    }

    private void insertAudit(
            int userId, long movementId, String action, String description,
            BigDecimal previous, BigDecimal next) {
        String before = "{\"saldoDisponible\":" + previous.toPlainString() + "}";
        String after = "{\"saldoDisponible\":" + next.toPlainString()
                + ",\"descripcion\":\"" + jsonEscape(description) + "\"}";
        entityManager.createNativeQuery("""
                INSERT INTO auditoria
                    (id_usuario, tabla_afectada, id_registro, accion,
                     datos_anteriores, datos_nuevos)
                VALUES (:userId, 'movimientos_inventario', :recordId, :action,
                        CAST(:before AS jsonb), CAST(:after AS jsonb))
                """)
                .setParameter("userId", userId)
                .setParameter("recordId", String.valueOf(movementId))
                .setParameter("action", action)
                .setParameter("before", before)
                .setParameter("after", after)
                .executeUpdate();
    }

    private void updateAvailable(int inventoryId, BigDecimal quantity) {
        entityManager.createNativeQuery("""
                UPDATE inventarios
                SET cantidad_disponible = :quantity, fecha_actualizacion = :updatedAt
                WHERE id_inventario = :inventoryId
                """)
                .setParameter("quantity", quantity)
                .setParameter("updatedAt", Instant.now())
                .setParameter("inventoryId", inventoryId)
                .executeUpdate();
    }

    private List<LotAllocation> allocateLots(int inventoryId, BigDecimal needed, boolean forConsumption) {
        String expiryClause = forConsumption
                ? "AND lo.estado = 'ACTIVO' AND (lo.fecha_vencimiento IS NULL OR lo.fecha_vencimiento >= CURRENT_DATE)"
                : "";
        List<?> rows = entityManager.createNativeQuery("""
                SELECT il.id_inventario_lote, il.cantidad_disponible
                FROM inventarios_lotes il
                JOIN lotes lo ON lo.id_lote = il.id_lote
                WHERE il.id_inventario = :inventoryId
                  AND il.cantidad_disponible > 0
                """ + expiryClause + """
                ORDER BY lo.fecha_vencimiento NULLS LAST, lo.id_lote
                FOR UPDATE OF il
                """)
                .setParameter("inventoryId", inventoryId)
                .getResultList();
        BigDecimal remaining = needed;
        List<LotAllocation> allocations = new ArrayList<>();
        for (Object raw : rows) {
            Object[] row = (Object[]) raw;
            BigDecimal balance = (BigDecimal) row[1];
            BigDecimal take = balance.min(remaining);
            if (take.signum() > 0) {
                allocations.add(new LotAllocation(((Number) row[0]).intValue(), take));
                remaining = remaining.subtract(take);
            }
            if (remaining.signum() == 0) {
                break;
            }
        }
        if (remaining.signum() > 0) {
            return List.of();
        }
        return allocations;
    }

    private void updateLotBalance(int inventoryLotId, BigDecimal delta) {
        int updated = entityManager.createNativeQuery("""
                UPDATE inventarios_lotes
                SET cantidad_disponible = cantidad_disponible + :delta
                WHERE id_inventario_lote = :inventoryLotId
                  AND cantidad_disponible + :delta >= 0
                """)
                .setParameter("delta", delta)
                .setParameter("inventoryLotId", inventoryLotId)
                .executeUpdate();
        if (updated != 1) {
            throw new ApiException(Response.Status.CONFLICT,
                    "El saldo del lote cambió durante la operación.");
        }
    }

    private int findOrCreateLot(int articleId, String lotNumber, String expirationValue) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_lote FROM lotes
                WHERE id_articulo = :articleId AND lower(numero_lote) = lower(:lotNumber)
                """)
                .setParameter("articleId", articleId)
                .setParameter("lotNumber", lotNumber)
                .getResultList();
        if (!rows.isEmpty()) {
            int existingLotId = ((Number) rows.get(0)).intValue();
            if (expirationValue != null && !expirationValue.isBlank()) {
                Object existingExpiration = entityManager.createNativeQuery("""
                        SELECT fecha_vencimiento FROM lotes WHERE id_lote = :lotId
                        """)
                        .setParameter("lotId", existingLotId)
                        .getSingleResult();
                LocalDate requestedExpiration = parseDate(expirationValue);
                LocalDate storedExpiration = existingExpiration == null ? null
                        : existingExpiration instanceof java.sql.Date date
                                ? date.toLocalDate()
                                : (LocalDate) existingExpiration;
                if (!requestedExpiration.equals(storedExpiration)) {
                    throw new ApiException(Response.Status.CONFLICT,
                            "El lote ya existe con otra fecha de vencimiento.");
                }
            }
            return existingLotId;
        }
        LocalDate expiration = parseDate(expirationValue);
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO lotes (id_articulo, numero_lote, fecha_vencimiento, estado)
                VALUES (:articleId, :lotNumber, :expiration, 'ACTIVO')
                RETURNING id_lote
                """)
                .setParameter("articleId", articleId)
                .setParameter("lotNumber", lotNumber)
                .setParameter("expiration", expiration)
                .getSingleResult();
        return id.intValue();
    }

    private int findOrCreateInventoryLot(int inventoryId, int lotId) {
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO inventarios_lotes (id_inventario, id_lote, cantidad_disponible)
                VALUES (:inventoryId, :lotId, 0)
                ON CONFLICT (id_inventario, id_lote)
                DO UPDATE SET id_lote = EXCLUDED.id_lote
                RETURNING id_inventario_lote
                """)
                .setParameter("inventoryId", inventoryId)
                .setParameter("lotId", lotId)
                .getSingleResult();
        return id.intValue();
    }

    private Integer findInventoryLot(int inventoryId, int lotId) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_inventario_lote FROM inventarios_lotes
                WHERE id_inventario = :inventoryId AND id_lote = :lotId
                """)
                .setParameter("inventoryId", inventoryId)
                .setParameter("lotId", lotId)
                .getResultList();
        return rows.isEmpty() ? null : ((Number) rows.get(0)).intValue();
    }

    private int lotIdForInventoryLot(int inventoryLotId) {
        return ((Number) entityManager.createNativeQuery("""
                SELECT id_lote FROM inventarios_lotes
                WHERE id_inventario_lote = :inventoryLotId
                """)
                .setParameter("inventoryLotId", inventoryLotId)
                .getSingleResult()).intValue();
    }

    private int findOrCreateInventory(int articleId, int locationId) {
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO inventarios
                    (id_articulo, id_ubicacion, cantidad_disponible, stock_minimo, fecha_actualizacion)
                VALUES (:articleId, :locationId, 0, 0, :updatedAt)
                ON CONFLICT (id_articulo, id_ubicacion)
                DO UPDATE SET id_articulo = EXCLUDED.id_articulo
                RETURNING id_inventario
                """)
                .setParameter("articleId", articleId)
                .setParameter("locationId", locationId)
                .setParameter("updatedAt", Instant.now())
                .getSingleResult();
        return id.intValue();
    }

    private BigDecimal inventoryAvailable(int inventoryId, boolean lock) {
        var query = entityManager.createNativeQuery("""
                SELECT cantidad_disponible FROM inventarios WHERE id_inventario = :inventoryId
                """ + (lock ? " FOR UPDATE" : ""));
        Object value = query.setParameter("inventoryId", inventoryId).getSingleResult();
        return (BigDecimal) value;
    }

    private int findArticleState(String name) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_estado_articulo FROM estados_articulo
                WHERE lower(nombre) = lower(:name)
                """)
                .setParameter("name", name)
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(422, "No existe el estado de artículo " + name + ".");
        }
        return ((Number) rows.get(0)).intValue();
    }

    private int resolveLaboratoryId(String value) {
        try {
            int id = Integer.parseInt(value);
            if (count("""
                    SELECT count(*) FROM laboratorios
                    WHERE id_laboratorio = :id AND estado = TRUE
                    """, "id", id) > 0) {
                return id;
            }
        } catch (NumberFormatException exception) {
            String code = value.trim().toUpperCase(Locale.ROOT);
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
            if (!rows.isEmpty()) {
                return ((Number) rows.get(0)).intValue();
            }
        }
        throw new ApiException(Response.Status.NOT_FOUND, "El laboratorio destino no existe.");
    }

    private int resolveLocationId(int labId, String locationName) {
        List<?> rows = entityManager.createNativeQuery("""
                SELECT id_ubicacion FROM ubicaciones
                WHERE id_laboratorio = :labId AND lower(nombre) = lower(:name) AND estado = TRUE
                """)
                .setParameter("labId", labId)
                .setParameter("name", locationName.trim())
                .getResultList();
        if (rows.isEmpty()) {
            throw new ApiException(Response.Status.NOT_FOUND,
                    "La ubicación destino no existe en el laboratorio indicado.");
        }
        return ((Number) rows.get(0)).intValue();
    }

    private long count(String sql, String parameter, Object value) {
        Number result = (Number) entityManager.createNativeQuery(sql)
                .setParameter(parameter, value)
                .getSingleResult();
        return result.longValue();
    }

    private void ensureLaboratoryAccess(AuthUser actor, int laboratoryId) {
        if (!actor.hasRole(BusinessRole.ADMIN) && !actor.laboratoryIds().contains(laboratoryId)) {
            throw new ApiException(Response.Status.FORBIDDEN,
                    "No tiene acceso al laboratorio de esta operación.");
        }
    }

    private String permissionFor(String operation) {
        return switch (operation.toLowerCase(Locale.ROOT)) {
            case "entrada" -> "ARTICULOS";
            case "consumo" -> "CONSUMOS";
            case "traslado", "baja", "ajuste por conteo" -> "AJUSTAR";
            default -> throw new ApiException(422, "La operación de inventario no está permitida.");
        };
    }

    private boolean hasFraction(BigDecimal value) {
        return value.stripTrailingZeros().scale() > 0;
    }

    private MovementDto dto(
            AuthUser actor,
            ItemState item,
            long movementId,
            String reason,
            String operation,
            BigDecimal quantity,
            BigDecimal delta,
            BigDecimal previous,
            BigDecimal next,
            String destinationLabId,
            String destinationLocation,
            String destinationItemId) {
        String fullName = (actor.user().firstNames + " " + actor.user().lastNames).trim();
        return new MovementDto(
                String.valueOf(movementId),
                movementCode(movementId),
                Instant.now(),
                operation,
                item.individualId == null ? "inv-" + item.inventoryId
                        : "individual-" + item.individualId,
                item.name,
                String.valueOf(item.laboratoryId),
                item.laboratoryName,
                item.locationName,
                quantity,
                delta,
                displayUnit(item.unit),
                previous,
                next,
                reason,
                fullName,
                destinationLabId,
                destinationLocation,
                destinationItemId);
    }

    private int parseId(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException exception) {
            throw new ApiException(422, "El identificador del artículo no es válido.");
        }
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (RuntimeException exception) {
            throw new ApiException(422, "La fecha de vencimiento debe tener formato AAAA-MM-DD.");
        }
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String displayUnit(String abbreviation) {
        return switch (abbreviation.toLowerCase(Locale.ROOT)) {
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

    private record ItemState(
            int inventoryId,
            int articleId,
            int locationId,
            BigDecimal available,
            boolean active,
            String name,
            String code,
            boolean tracksLots,
            boolean tracksExpiration,
            boolean individualTracking,
            boolean consumable,
            int laboratoryId,
            String locationName,
            String laboratoryName,
            String unit,
            boolean unitAllowsDecimals,
            Integer individualId,
            boolean hasIndividuals) {
    }

    private record LotAllocation(Integer inventoryLotId, BigDecimal quantity) {
    }

    private String movementCode(long movementId) {
        return (String) entityManager.createNativeQuery("""
                SELECT codigo FROM movimientos_inventario WHERE id_movimiento = :movementId
                """)
                .setParameter("movementId", movementId)
                .getSingleResult();
    }
}
