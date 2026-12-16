import test from 'node:test';
import assert from 'node:assert/strict';
import { createSeed } from '../src/data/seed.js';
import { applyMovement, validateItem } from '../src/domain/inventory.js';
import { toCsv } from '../src/domain/csv.js';

const user = { name: 'Catedrático 01' };
const meta = { id: 'test-movement', date: '2026-11-26T18:00:00Z' };
const command = overrides => ({ itemId: 'item-1-2', operation: 'Consumo', quantity: 2, reason: 'Práctica del grupo A', ...overrides });
test('un consumo actualiza existencia e historial sin modificar el estado original', () => {
  const state = createSeed();
  const { snapshot, movement } = applyMovement(state, command(), user, meta);
  assert.equal(snapshot.items.find(i => i.id === 'item-1-2').quantity, 6);
  assert.equal(state.items.find(i => i.id === 'item-1-2').quantity, 8);
  assert.deepEqual([movement.previous, movement.delta, movement.next], [8, -2, 6]);
  assert.equal(snapshot.movements[0].user, user.name);
});
test('impide consumir por encima del saldo, fracciones de caja y cantidades negativas', () => {
  for (const quantity of [9, 1.5, -1, 0, NaN]) assert.throws(() => applyMovement(createSeed(), command({ quantity }), user, meta));
});
test('rechaza el consumo de lotes vencidos y equipos', () => {
  const state = createSeed(); state.items.find(i => i.id === 'item-1-2').expiration = '2000-01-01';
  assert.throws(() => applyMovement(state, command(), user, meta), /vencidos/);
  assert.throws(() => applyMovement(createSeed(), command({ itemId: 'item-1-1', quantity: 1 }), user, meta), /consumir/);
});
test('un traslado por cantidad conserva el total y registra ambos extremos', () => {
  const { snapshot, movement } = applyMovement(createSeed(), command({ operation: 'Traslado', quantity: 3, destinationLabId: 'lab-2', destinationLocation: 'Estante A' }), user, meta);
  const parts = snapshot.items.filter(i => i.code === 'CO-102');
  assert.equal(parts.reduce((n, i) => n + i.quantity, 0), 8);
  assert.equal(parts.find(i => i.labId === 'lab-1').quantity, 5);
  assert.equal(parts.find(i => i.labId === 'lab-2').quantity, 3);
  assert.equal(movement.destinationItemId, 'test-movement-destino');
});
test('un traslado individual conserva identidad y una unidad', () => {
  const { snapshot } = applyMovement(createSeed(), command({ itemId: 'item-1-1', operation: 'Traslado', quantity: 1, destinationLabId: 'lab-3', destinationLocation: 'Mesa 03' }), user, meta);
  const item = snapshot.items.find(i => i.id === 'item-1-1');
  assert.equal(item.labId, 'lab-3'); assert.equal(item.quantity, 1);
  assert.equal(snapshot.items.filter(i => i.code === item.code).length, 1);
});
test('rechaza traslado al mismo lugar sin cambiar las existencias', () => {
  const state = createSeed(); const before = JSON.stringify(state);
  assert.throws(() => applyMovement(state, command({ operation: 'Traslado', destinationLabId: 'lab-1', destinationLocation: 'Estante A' }), user, meta), /diferentes/);
  assert.equal(JSON.stringify(state), before);
});
test('un ajuste acepta conteo cero y registra la diferencia', () => {
  const { movement } = applyMovement(createSeed(), command({ operation: 'Ajuste por conteo', quantity: 0 }), user, meta);
  assert.deepEqual([movement.previous, movement.delta, movement.next], [8, -8, 0]);
});
test('baja individual bloquea nuevos movimientos y no permite entradas al mismo código', () => {
  const state = createSeed();
  assert.throws(() => applyMovement(state, command({ itemId: 'item-1-1', operation: 'Entrada', quantity: 1 }), user, meta), /código nuevo/);
  const { snapshot } = applyMovement(state, command({ itemId: 'item-1-1', operation: 'Baja', quantity: 1 }), user, meta);
  assert.equal(snapshot.items.find(i => i.id === 'item-1-1').status, 'Dado de baja');
  assert.throws(() => applyMovement(snapshot, command({ itemId: 'item-1-1', operation: 'Traslado', quantity: 1 }), user, meta), /dado de baja/);
});
test('alta rechaza códigos repetidos y bienes individuales con más de una unidad', () => {
  const state = createSeed(); const item = { ...state.items[0], code: 'eq-101' };
  assert.throws(() => validateItem(item, state.items, state.labs), /Ya existe/);
  assert.throws(() => validateItem({ ...item, code: 'NUEVO', quantity: 2 }, state.items, state.labs), /una unidad/);
});
test('alta valida subcategorías y precisión usando el catálogo recibido de la API', () => {
  const state = createSeed();
  const catalogs = {
    areas: [{ name: 'Química', categories: [{ subcategories: [{ name: 'Disolventes' }] }] }],
    articleTypes: [{ name: 'Producto consumible', consumable: true }],
    units: [{ name: 'Mililitro', abbreviation: 'mL', allowsDecimals: true }],
  };
  const item = {
    ...state.items[1],
    code: 'API-ITEM-001',
    type: 'Consumible',
    area: 'Química',
    category: 'Disolventes',
    mode: 'cantidad',
    unit: 'mililitro',
    quantity: 1.5,
    minimum: 0.5,
  };
  assert.doesNotThrow(() => validateItem(item, state.items, state.labs, catalogs));
  assert.throws(() => validateItem({ ...item, quantity: 1.5 }, state.items, state.labs, {
    ...catalogs,
    units: [{ ...catalogs.units[0], allowsDecimals: false }],
  }), /no es válida/);
});
test('CSV escapa comillas y neutraliza celdas que podrían interpretarse como fórmulas', () => {
  const csv = toCsv([['Nombre', 'Motivo'], ['Pinza "A"', '=1+1']]);
  assert.match(csv, /Pinza ""A""/); assert.match(csv, /'\=1\+1/);
});
