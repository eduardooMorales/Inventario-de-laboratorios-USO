export const isAdmin = user => String(user?.role || user?.roles?.[0] || '').toUpperCase() === 'ADMIN';
export const roleLabel = user => isAdmin(user) ? 'Administrador' : 'Instructor';
export function validateProfile(input, users, currentId) {
  if (!input.name?.trim() || input.name.trim().length > 100 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(input.email?.trim() || '')) throw new Error('Escribe un nombre y un correo válidos.');
  if (users.some(u => u.id !== currentId && u.email.toLowerCase() === input.email.trim().toLowerCase())) throw new Error('Ya existe otra cuenta con ese correo.');
  if (input.photoUrl && (input.photoUrl.length > 1450000 || !/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(input.photoUrl))) throw new Error('La foto de perfil no es válida o supera el tamaño permitido.');
}
export function requireAdmin(user) {
  if (!isAdmin(user)) throw new Error('Esta acción está disponible solo para el administrador.');
}
export function requireMovementPermission(user, operation) {
  if (!isAdmin(user) && !(user?.role === 'instructor' && operation === 'Consumo')) {
    throw new Error('El instructor solo puede registrar consumos.');
  }
}
export function validateInstructor(input, users) {
  if (input.role && input.role !== 'instructor') throw new Error('Solo existe un administrador. Las nuevas cuentas son de instructor.');
  if (!input.name?.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(input.email?.trim() || '')) throw new Error('Escribe un nombre y correo válidos.');
  if (users.some(u => u.email.toLowerCase() === input.email.trim().toLowerCase())) throw new Error('Ya existe una cuenta con ese correo.');
  if (!input.password || input.password.length < 10) throw new Error('La contraseña debe tener al menos 10 caracteres.');
}
