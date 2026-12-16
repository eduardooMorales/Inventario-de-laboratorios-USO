import test from 'node:test';
import assert from 'node:assert/strict';
import { tracksLots, tracksExpiration, validateEntryLot } from '../src/domain/movementLots.js';

test('los indicadores del servidor permiten pedir lote aunque todavía no haya existencias de lotes', () => {
  const item = { tracksLots: true, tracksExpiration: true, lot: '', expiration: '' };
  assert.equal(tracksLots(item), true);
  assert.equal(tracksExpiration(item), true);
  assert.throws(() => validateEntryLot(item, { operation: 'Entrada', lot: '' }), /número de lote/);
  assert.throws(() => validateEntryLot(item, { operation: 'Entrada', lot: 'L-01' }), /vencimiento/);
  assert.doesNotThrow(() => validateEntryLot(item, { operation: 'Entrada', lot: 'L-01', expiration: '2029-12-31' }));
});

test('un artículo por lote sin vencimiento no exige una fecha', () => {
  const item = { tracksLots: true, tracksExpiration: false };
  assert.doesNotThrow(() => validateEntryLot(item, { operation: 'Entrada', lot: 'L-02' }));
  assert.doesNotThrow(() => validateEntryLot(item, { operation: 'Consumo' }));
});

test('los artículos sin lotes y los datos de demostración conservan su comportamiento', () => {
  assert.equal(tracksLots({ tracksLots: false, lot: 'dato anterior' }), false);
  assert.doesNotThrow(() => validateEntryLot({ tracksLots: false }, { operation: 'Entrada' }));
  assert.equal(tracksLots({ lot: 'DEMO-01' }), true);
  assert.equal(tracksExpiration({ expiration: '2029-01-01' }), true);
});
