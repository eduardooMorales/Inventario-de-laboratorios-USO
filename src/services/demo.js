import { createSeed, DEMO_USERS, laboratoryStorage, classifyItem, CLASSIFICATION, TYPES, UNITS, LAB_NAMES } from '../data/seed';
import { applyMovement, validateItem } from '../domain/inventory';
import { requireAdmin, requireMovementPermission, validateInstructor, validateProfile } from '../domain/permissions';

const KEY = 'uso-inventario-demo-v1';
const SESSION_KEY = 'uso-docente-demo';
function save(state) {
  try { localStorage.setItem(KEY, JSON.stringify(state)); }
  catch { throw new Error('El navegador no pudo guardar la demostración. Revisa el almacenamiento disponible.'); }
}
function read() {
  const raw = localStorage.getItem(KEY);
  if (!raw) { const seed = createSeed(); save(seed); return seed; }
  try {
    const data = JSON.parse(raw);
    if (![1, 2].includes(data.version) || !Array.isArray(data.items) || !Array.isArray(data.movements) || !Array.isArray(data.labs)) throw new Error();
    if (data.version === 1) {
      const seed = createSeed();
      data.labs = data.labs.map(laboratoryStorage);
      data.items = data.items.map(classifyItem);
      const extra = seed.items.filter(i => !i.id.startsWith('item-') && !data.items.some(old => old.id === i.id || old.code === i.code));
      for (const item of extra) {
        data.items.push(item);
        data.movements.push({ ...seed.movements.find(m => m.itemId === item.id), id: uid(), code: `MOV-${String(data.movements.length + 1).padStart(4, '0')}` });
      }
      data.users = seed.users; data.version = 2; save(data);
    }
    // Actualiza los ejemplos guardados sin restablecer artículos ni movimientos.
    const previousStatus = data.items.filter(item => item.status === 'En mantenimiento');
    if (previousStatus.length) {
      for (const item of previousStatus) item.status = 'Disponible';
      save(data);
    }
    const renamedLabs = new Map();
    for (const [index, name] of LAB_NAMES.entries()) {
      const lab = data.labs.find(candidate => candidate.id === `lab-${index + 1}`);
      if (lab && [`Laboratorio ${index + 1}`, `Laboratorio 0${index + 1}`].includes(lab.name)) {
        lab.name = name;
        renamedLabs.set(lab.id, name);
      }
    }
    if (renamedLabs.size) {
      for (const movement of data.movements) {
        if (renamedLabs.has(movement.labId)) movement.labName = renamedLabs.get(movement.labId);
      }
      save(data);
    }
    return data;
  }
  catch { throw new Error('Los datos locales no se pudieron leer. Usa «Restablecer demostración» para recuperarlos.'); }
}
const uid = () => crypto.randomUUID();
const publicUser = ({ passwordHash, passwordSalt, ...user }) => user;
function currentUser() { return read().users.find(u => u.id === sessionStorage.getItem(SESSION_KEY) && u.active); }
async function passwordHash(password, salt) {
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey('raw', encoder.encode(password), 'PBKDF2', false, ['deriveBits']);
  const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt: encoder.encode(salt), iterations: 100000, hash: 'SHA-256' }, key, 256);
  return Array.from(new Uint8Array(bits), byte => byte.toString(16).padStart(2, '0')).join('');
}
export const demoService = {
  async session() { try { const user = currentUser(); return user ? publicUser(user) : null; } catch { return null; } },
  async catalogs() {
    const units = {
      unidad: ['Unidad', 'UND', false],
      kit: ['Kit', 'KIT', false],
      caja: ['Caja', 'CJA', false],
      litro: ['Litro', 'L', true],
      mililitro: ['Mililitro', 'mL', true],
      kilogramo: ['Kilogramo', 'kg', true],
      gramo: ['Gramo', 'g', true],
      metro: ['Metro', 'm', true],
    };
    return {
      areas: Object.entries(CLASSIFICATION).map(([name, subcategories], areaIndex) => ({
        id: `demo-area-${areaIndex}`,
        name,
        categories: [{
          id: `demo-category-${areaIndex}`,
          name: 'Demostración',
          subcategories: subcategories.map((subcategory, subcategoryIndex) => ({
            id: `demo-subcategory-${areaIndex}-${subcategoryIndex}`,
            name: subcategory,
            attributes: [],
          })),
        }],
      })),
      articleTypes: TYPES.flatMap((name, index) => {
        if (name === 'Consumible') return [{ id: `demo-type-${index}`, name: 'Producto consumible', allowsLoans: false, consumable: true }];
        if (name === 'Kit') return [
          { id: `demo-type-${index}-reusable`, name: 'Kit reutilizable', allowsLoans: true, consumable: false },
          { id: `demo-type-${index}-consumable`, name: 'Kit consumible', allowsLoans: false, consumable: true },
        ];
        return [{ id: `demo-type-${index}`, name, allowsLoans: name !== 'Mobiliario', consumable: false }];
      }),
      units: UNITS.map((key, index) => {
        const [name, abbreviation, allowsDecimals] = units[key];
        return { id: `demo-unit-${index}`, name, abbreviation, allowsDecimals };
      }),
    };
  },
  async login({ email, password }) {
    const user = read().users.find(u => u.email === email.trim().toLowerCase() && u.active);
    const valid = user && (user.passwordHash ? await passwordHash(password, user.passwordSalt) === user.passwordHash : DEMO_USERS.some(u => u.id === user.id) && password === 'DemoUSO2026!');
    if (!valid) throw new Error('El correo o la contraseña no son válidos.');
    sessionStorage.setItem(SESSION_KEY, user.id); return publicUser(user);
  },
  async logout() { sessionStorage.removeItem(SESSION_KEY); },
  async snapshot() { const state = read(); if (!currentUser()) throw new Error('Inicia sesión para consultar el inventario.'); return { ...state, users: currentUser().role === 'admin' ? state.users.map(publicUser) : [] }; },
  async createItem(item, user) {
    requireAdmin(currentUser());
    user = currentUser();
    const state = read(); validateItem(item, state.items, state.labs);
    const created = { ...item, id: uid(), name: item.name.trim(), code: item.code.trim(), category: item.category.trim() };
    state.items.push(created);
    state.movements.unshift({ id: uid(), code: `MOV-${String(state.movements.length + 1).padStart(4, '0')}`, operation: 'Existencia inicial', itemId: created.id, itemName: created.name, labId: created.labId, labName: state.labs.find(l => l.id === created.labId).name, quantity: created.quantity, delta: created.quantity, unit: created.unit, previous: 0, next: created.quantity, reason: 'Registro inicial del artículo', user: user.name, date: new Date().toISOString() });
    save(state); return created;
  },
  async recordMovement(command) { const user = currentUser(); requireMovementPermission(user, command.operation); const result = applyMovement(read(), command, user, { id: uid(), date: new Date().toISOString() }); save(result.snapshot); return result.movement; },
  async createUser(input) {
    requireAdmin(currentUser());
    validateInstructor(input, read().users);
    const salt = uid(); const hash = await passwordHash(input.password, salt);
    const state = read(); validateInstructor(input, state.users);
    const user = { id: uid(), name: input.name.trim(), email: input.email.trim().toLowerCase(), role: 'instructor', active: true, passwordHash: hash, passwordSalt: salt };
    state.users.push(user); save(state); return publicUser(user);
  },
  async updateProfile(input) {
    const current = currentUser(); requireAdmin(current);
    const state = read(); validateProfile(input, state.users, current.id);
    const updated = state.users.find(u => u.id === current.id);
    Object.assign(updated, { name: input.name.trim(), email: input.email.trim().toLowerCase(), photoUrl: input.photoUrl || '' });
    save(state); return publicUser(updated);
  },
  async reset() { requireAdmin(currentUser()); save(createSeed()); },
};
