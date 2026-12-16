import test from 'node:test';
import assert from 'node:assert/strict';
import { applyMovement, isExpired, hasExpiredStock, consumptionAvailable, isLow } from '../src/domain/inventory.js';
import { availableOperations } from '../src/domain/movementLots.js';

const mixed = { id: 'mixed', code: 'MIX', name: 'Material', type: 'Consumible', mode: 'cantidad', quantity: 25, usableQuantity: 20, expiredQuantity: 5, minimum: 21, unit: 'mililitro', status: 'Disponible', tracksLots: true, lot: 'VIGENTE', expiration: '2029-12-31', labId: '1' };
const state = item => ({ items: [item], labs: [{ id: '1', name: 'LATI', locations: ['Mesa'] }], movements: [] });
const command = quantity => ({ itemId: 'mixed', operation: 'Consumo', quantity, reason: 'Práctica' });

test('un lote vencido no bloquea las existencias vigentes y sigue generando alerta', () => {
  assert.equal(isExpired(mixed), false);
  assert.equal(hasExpiredStock(mixed), true);
  assert.equal(isLow(mixed), true);
  assert.equal(consumptionAvailable(mixed), 20);
  const result = applyMovement(state(mixed), command(2), { name: 'Instructor' }, { id: 'consume', date: '2026-12-14' });
  assert.equal(result.snapshot.items[0].quantity, 23);
});

test('la revisión rechaza consumir más de lo vigente aunque haya mayor saldo total', () => {
  assert.throws(() => applyMovement(state(mixed), command(21), {}, { id: 'x', date: '' }), /disponibles para consumo/);
  assert.throws(() => applyMovement(state({ ...mixed, usableQuantity: 0, expiredQuantity: 25 }), command(1), {}, { id: 'x', date: '' }), /vencidos/);
});

test('los artículos sin lotes y el modo de demostración mantienen su validación', () => {
  assert.equal(consumptionAvailable({ quantity: 10, expiration: '' }), 10);
  assert.equal(hasExpiredStock({ quantity: 10, expiration: '2000-01-01' }), true);
});

test('solo se ofrecen movimientos compatibles con el artículo y el rol', () => {
  assert.deepEqual(availableOperations({ mode: 'individual', type: 'Equipo' }, true), ['Traslado', 'Baja']);
  assert.equal(availableOperations({ mode: 'cantidad', type: 'Equipo' }, true).includes('Consumo'), false);
  assert.equal(availableOperations({ mode: 'cantidad', type: 'Consumible', tracksLots: true }, true).includes('Ajuste por conteo'), false);
  assert.equal(availableOperations({ mode: 'cantidad', type: 'Consumible', tracksLots: false }, true).includes('Ajuste por conteo'), true);
  assert.deepEqual(availableOperations(mixed, false), ['Consumo']);
});
