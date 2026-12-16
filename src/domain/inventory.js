import { CLASSIFICATION, STATES } from '../data/seed.js';

const DECIMALS = new Set(['litro', 'mililitro', 'kilogramo', 'gramo', 'metro']);
export const isConsumable = item => item.type === 'Consumible' || (item.type === 'Kit' && item.kitKind === 'Consumible');
export const isLow = item => isConsumable(item) && consumptionAvailable(item) < item.minimum && item.status !== 'Dado de baja';
export const isExpired = (item, today = new Date().toLocaleDateString('en-CA', { timeZone: 'America/El_Salvador' })) => Number.isFinite(item.expiredQuantity)
  ? item.expiredQuantity > 0 && item.usableQuantity === 0
  : Boolean(item.expiration && item.expiration < today);
export const consumptionAvailable = item => Number.isFinite(item.usableQuantity) ? item.usableQuantity : isExpired(item) ? 0 : item.quantity;
export const hasExpiredStock = item => Number.isFinite(item.expiredQuantity) ? item.expiredQuantity > 0 : isExpired(item);
export const itemStatus = item => item.status === 'Dado de baja' ? item.status : isExpired(item) ? 'Vencido' : item.status !== 'Disponible' ? item.status : isLow(item) ? 'Bajo mínimo' : 'Disponible';
export const quantityLabel = (quantity, unit = 'unidad') => `${new Intl.NumberFormat('es-SV', { maximumFractionDigits: 6 }).format(quantity)} ${Math.abs(quantity) === 1 ? unit : ({ kit: 'kits', unidad: 'unidades', caja: 'cajas', litro: 'litros', mililitro: 'mililitros', kilogramo: 'kilogramos', gramo: 'gramos', metro: 'metros' }[unit] || unit)}`;
export const normalize = value => String(value).normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

export function validateItem(item, items, labs, catalogs) {
  if (!item.name?.trim() || !item.code?.trim() || !item.category?.trim()) throw new Error('Completa nombre, código y categoría.');
  if (!STATES.includes(item.status)) throw new Error('Selecciona un estado válido.');
  const lab = labs.find(l => l.id === item.labId);
  if (!lab || !lab.locations.includes(item.location)) throw new Error('Selecciona un laboratorio y una ubicación válidos.');
  if (items.some(i => normalize(i.code.trim()) === normalize(item.code.trim()))) throw new Error('Ya existe un artículo con ese código de inventario.');
  const area = catalogs?.areas.find(candidate => candidate.name === item.area);
  const subcategoryExists = area?.categories.some(category => category.subcategories.some(subcategory => subcategory.name === item.category));
  if (catalogs ? !subcategoryExists : !CLASSIFICATION[item.area]?.includes(item.category)) throw new Error('Selecciona un área y una subcategoría que correspondan.');
  const typeName = item.type === 'Consumible' ? 'Producto consumible' : item.type === 'Kit' ? `Kit ${item.kitKind}` : item.type;
  const catalogType = catalogs?.articleTypes.find(type => normalize(type.name) === normalize(typeName));
  if (catalogs && !catalogType) throw new Error('Selecciona un tipo de artículo disponible.');
  const unit = catalogs?.units.find(candidate => normalize(candidate.name) === normalize(item.unit) || normalize(candidate.abbreviation) === normalize(item.unit));
  if (catalogs && !unit) throw new Error('Selecciona una unidad de medida disponible.');
  const allowsDecimals = unit ? unit.allowsDecimals : DECIMALS.has(item.unit);
  const isKit = item.type === 'Kit';
  const isConsumableType = catalogType ? catalogType.consumable : item.type === 'Consumible' || (isKit && item.kitKind === 'Consumible');
  if (isConsumableType && item.mode !== 'cantidad') throw new Error('Los consumibles se controlan por cantidad.');
  if (isKit && (item.mode !== 'cantidad' || normalize(unit?.name || item.unit) !== 'kit' || !item.kitContents?.trim())) throw new Error('Registra los kits por cantidad, en kits completos, e indica su contenido.');
  if (!Number.isFinite(item.quantity) || item.quantity < 0 || (!allowsDecimals && !Number.isInteger(item.quantity))) throw new Error('La cantidad no es válida para la unidad seleccionada.');
  if (item.mode === 'individual' && (item.quantity !== 1 || normalize(unit?.name || item.unit) !== 'unidad')) throw new Error('Un bien individual debe registrarse como una unidad.');
  if (!Number.isFinite(item.minimum) || item.minimum < 0 || (!allowsDecimals && !Number.isInteger(item.minimum))) throw new Error('La existencia mínima no es válida.');
  if (item.expiration && !item.lot?.trim()) throw new Error('Indica el lote del artículo con vencimiento.');
}

// Funciones puras para la demostración. El backend debe repetir las reglas y
// aplicar los cambios en una transacción con control de concurrencia.
export function applyMovement(snapshot, command, user, { id, date }) {
  const state = structuredClone(snapshot);
  const item = state.items.find(i => i.id === command.itemId);
  if (!item) throw new Error('El artículo ya no existe. Actualiza el inventario.');
  if (!command.reason?.trim()) throw new Error('Escribe el motivo del movimiento.');
  if (!['Entrada', 'Consumo', 'Traslado', 'Baja', 'Ajuste por conteo'].includes(command.operation)) throw new Error('Selecciona una operación válida.');
  if (item.status === 'Dado de baja') throw new Error('No se pueden registrar movimientos sobre un artículo dado de baja.');
  const amount = Number(command.quantity);
  const isCount = command.operation === 'Ajuste por conteo';
  if (!Number.isFinite(amount) || (isCount ? amount < 0 : amount <= 0)) throw new Error('Ingresa una cantidad válida.');
  if (!DECIMALS.has(item.unit) && !Number.isInteger(amount)) throw new Error('Esta unidad no admite cantidades decimales.');
  if (item.mode === 'individual' && (isCount || amount !== 1)) throw new Error('Los bienes individuales se mueven de uno en uno; no admiten ajuste por conteo.');
  if (command.operation === 'Entrada' && item.mode === 'individual') throw new Error('Para incorporar otro bien individual, regístralo con un código nuevo.');
  if (command.operation === 'Consumo' && (!isConsumable(item) || isExpired(item) || item.status !== 'Disponible')) throw new Error('Solo se pueden consumir materiales disponibles y no vencidos.');
  if (command.operation === 'Consumo' && amount > consumptionAvailable(item)) throw new Error(`La cantidad supera las existencias disponibles para consumo (${quantityLabel(consumptionAvailable(item), item.unit)}).`);
  const previous = item.quantity;
  let delta = command.operation === 'Entrada' ? amount : isCount ? amount - previous : -amount;
  if (isCount && delta === 0) throw new Error('La cantidad contada coincide con la existencia actual.');
  if (previous + delta < 0) throw new Error(`La cantidad supera las existencias disponibles (${quantityLabel(previous, item.unit)}).`);
  const originLabId = item.labId;
  const originLocation = item.location;
  let destinationId;
  if (command.operation === 'Traslado') {
    const destination = state.labs.find(l => l.id === command.destinationLabId);
    if (!destination || !destination.locations.includes(command.destinationLocation)) throw new Error('Selecciona una ubicación de destino válida.');
    if (destination.id === item.labId && command.destinationLocation === item.location) throw new Error('El origen y el destino deben ser diferentes.');
    if (item.mode === 'individual') {
      item.labId = destination.id;
      item.location = command.destinationLocation;
      delta = 0;
      destinationId = item.id;
    } else {
      let target = state.items.find(i => i.code === item.code && i.labId === destination.id && i.location === command.destinationLocation && i.lot === item.lot && i.status === item.status);
      if (!target) { target = { ...item, id: `${id}-destino`, labId: destination.id, location: command.destinationLocation, quantity: 0 }; state.items.push(target); }
      target.quantity = Number((target.quantity + amount).toFixed(6));
      destinationId = target.id;
    }
  }
  item.quantity = Number((previous + delta).toFixed(6));
  if (command.operation === 'Baja' && item.mode === 'individual') item.status = 'Dado de baja';
  const movement = { id, code: `MOV-${String(state.movements.length + 1).padStart(4, '0')}`, operation: command.operation, itemId: item.id, itemName: item.name, labId: originLabId, labName: state.labs.find(l => l.id === originLabId).name, location: originLocation, destinationLabId: command.destinationLabId || null, destinationLocation: command.destinationLocation || null, destinationItemId: destinationId || null, quantity: amount, delta, unit: item.unit, previous, next: item.quantity, reason: command.reason.trim(), user: user.name, date };
  state.movements.unshift(movement);
  return { snapshot: state, movement };
}
