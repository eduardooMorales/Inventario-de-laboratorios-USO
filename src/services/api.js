const BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080/api').replace(/\/$/, '');

function readCookie(name) {
  if (typeof document === 'undefined') return null;
  const entry = document.cookie
    .split('; ')
    .find(cookie => cookie.startsWith(`${name}=`));
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : null;
}

function expireSession() {
  if (typeof window !== 'undefined') window.dispatchEvent(new Event('inventario:session-expired'));
}

function normalizeRole(user) {
  if (!user) return user;
  const roleCode = String(user.role || user.roles?.[0] || '').toUpperCase();
  return {
    ...user,
    role: roleCode === 'ADMIN' ? 'admin' : 'instructor',
  };
}

function normalizeSnapshot(snapshot) {
  return {
    ...snapshot,
    users: (snapshot.users || []).map(normalizeRole),
  };
}

async function request(path, options = {}) {
  let response;
  const method = String(options.method || 'GET').toUpperCase();
  const headers = new Headers({
    Accept: 'application/json',
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...options.headers,
  });
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method) && path !== '/auth/login') {
    const csrf = readCookie('XSRF-TOKEN');
    if (!csrf) {
      expireSession();
      throw new Error('Tu sesión terminó. Inicia sesión nuevamente.');
    }
    headers.set('X-XSRF-TOKEN', csrf);
  }
  try { response = await fetch(`${BASE}${path}`, { ...options, method, headers, credentials: 'include' }); }
  catch { throw new Error('No se pudo conectar con el servidor. Comprueba que Quarkus esté disponible.'); }
  if (response.status === 401 && path !== '/auth/login' && path !== '/auth/me') expireSession();
  if (response.status === 204) return null;
  const contentType = response.headers.get('content-type') || '';
  const body = contentType.includes('application/json')
    ? await response.json().catch(() => null)
    : await response.text();
  if (!response.ok) { const error = new Error(response.status === 401 && path !== '/auth/login' ? 'Tu sesión terminó. Inicia sesión nuevamente.' : body?.message || 'No fue posible completar la operación.'); error.status = response.status; throw error; }
  return body;
}
export const apiService = {
  async session() { try { return normalizeRole(await request('/auth/me')); } catch (error) { if (error.status === 401) return null; throw error; } },
  login: async credentials => normalizeRole(await request('/auth/login', { method: 'POST', body: JSON.stringify(credentials) })),
  logout: () => request('/auth/logout', { method: 'POST' }),
  createUser: user => request('/users', {
    method: 'POST',
    body: JSON.stringify({
      name: user.name,
      email: user.email,
      password: user.password,
      roles: ['INSTRUCTOR'],
      laboratoryIds: user.laboratoryIds,
    }),
  }),
  updateProfile: async profile => normalizeRole(await request('/auth/profile', {
    method: 'PUT',
    body: JSON.stringify({
      name: profile.name,
      email: profile.email,
      photoUrl: profile.photoUrl ?? '',
    }),
  })),
  snapshot: async () => normalizeSnapshot(await request('/inventory/snapshot')),
  catalogs: () => request('/catalogs/inventory'),
  createItem: item => request('/items', {
    method: 'POST',
    body: JSON.stringify({
      ...item,
      type: item.type === 'Kit'
        ? `Kit ${String(item.kitKind || 'Reutilizable').toLowerCase()}`
        : item.type === 'Consumible'
          ? 'Producto consumible'
          : item.type,
      serial: item.mode === 'individual' ? item.serial : '',
    }),
  }),
  recordMovement: command => request('/movements', { method: 'POST', body: JSON.stringify(command) }),
};
