import test from 'node:test';
import assert from 'node:assert/strict';
import { createSeed } from '../src/data/seed.js';
import { applyMovement, isConsumable, validateItem } from '../src/domain/inventory.js';
import { requireMovementPermission, requireAdmin, validateInstructor, validateProfile } from '../src/domain/permissions.js';

test('hay tres bodegas y el cuarto laboratorio conserva inventario sin bodega', () => {
  const state = createSeed();
  assert.equal(state.labs.filter(l => l.storageType === 'bodega').length, 3);
  assert.equal(state.labs[3].storageType, 'uso_directo');
  assert.ok(state.items.some(i => i.labId === state.labs[3].id));
});
test('solo hay un administrador y las nuevas cuentas deben ser de instructor', () => {
  const state = createSeed();
  assert.equal(state.users.filter(u => u.role === 'admin').length, 1);
  assert.throws(() => validateInstructor({ role: 'admin' }, state.users), /Solo existe un administrador/);
  assert.doesNotThrow(() => validateInstructor({ role: 'instructor', name: 'Docente de prueba', email: 'docente@example.invalid', password: 'ClaveDePrueba2026!' }, state.users));
});
test('el instructor puede consumir pero no gestionar altas, traslados ni usuarios', () => {
  const user = { role: 'instructor' };
  assert.doesNotThrow(() => requireMovementPermission(user, 'Consumo'));
  for (const operation of ['Entrada', 'Traslado', 'Baja', 'Ajuste por conteo']) assert.throws(() => requireMovementPermission(user, operation));
  assert.throws(() => requireAdmin(user));
});
test('los kits consumibles se descuentan completos, nunca en fracciones', () => {
  const state = createSeed();
  const command = { itemId: 'kit-tornillos', operation: 'Consumo', quantity: 2, reason: 'Práctica de mecánica' };
  const { snapshot } = applyMovement(state, command, { name: 'Instructor' }, { id: 'kit-test', date: new Date().toISOString() });
  assert.equal(snapshot.items.find(i => i.id === 'kit-tornillos').quantity, 18);
  assert.throws(() => applyMovement(state, { ...command, quantity: 0.5 }, { name: 'Instructor' }, { id: 'x', date: '' }), /decimales/);
  assert.equal(isConsumable({ type: 'Kit', kitKind: 'Reutilizable' }), false);
});
test('la capacidad y el material distinguen probetas sin cambiar su unidad de inventario', () => {
  const state = createSeed();
  const p100 = state.items.find(i => i.id === 'probeta-100'), p250 = state.items.find(i => i.id === 'probeta-250');
  assert.notEqual(p100.capacity, p250.capacity); assert.notEqual(p100.material, p250.material);
  assert.equal(p100.unit, 'unidad'); assert.equal(p250.unit, 'unidad');
  assert.throws(() => validateItem({ ...p100, code: 'QUI-NUEVO', area: 'Mecánica' }, state.items, state.labs), /subcategoría/);
});

test('editar el perfil permite conservar el correo propio pero rechaza duplicados y fotos inválidas', () => {
  const { users } = createSeed(); const admin = users.find(u => u.role === 'admin');
  assert.doesNotThrow(() => validateProfile({ name: admin.name, email: admin.email, photoUrl: '' }, users, admin.id));
  assert.throws(() => validateProfile({ name: admin.name, email: users[1].email }, users, admin.id), /otra cuenta/);
  assert.throws(() => validateProfile({ name: admin.name, email: admin.email, photoUrl: 'data:image/svg+xml;base64,AAAA' }, users, admin.id), /foto/);
});
