import { isConsumable } from './inventory.js';

export const tracksLots = item => Boolean(item?.tracksLots ?? item?.lot);
export const tracksExpiration = item => Boolean(item?.tracksExpiration ?? item?.expiration);


export function availableOperations(item, admin) {
  if (!admin) return ['Consumo'];
  if (item?.mode === 'individual') return ['Traslado', 'Baja'];
  return ['Entrada', ...(isConsumable(item || {}) ? ['Consumo'] : []), 'Traslado', 'Baja',
    ...(!tracksLots(item) ? ['Ajuste por conteo'] : [])];
}

export function validateEntryLot(item, command) {
  if (command.operation !== 'Entrada' || !tracksLots(item)) return;
  if (!command.lot?.trim()) throw new Error('Indica el número de lote de la entrada.');
  if (tracksExpiration(item) && !command.expiration) throw new Error('Indica el vencimiento del lote.');
}
