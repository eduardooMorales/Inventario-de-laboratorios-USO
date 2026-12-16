import { useState } from 'react';
import { useInventory } from '../context';
import { service, isDemo } from '../services';
import { validateInstructor, roleLabel } from '../domain/permissions';
import { Alert, Badge, Button, Field, PageHeading, SectionHeading } from '../components/ui';

export default function Users({ embedded = false }) {
  const { data, reload, setNotice } = useInventory();
  const [form, setForm] = useState({ name: '', email: '', password: '', confirmation: '' });
  const [error, setError] = useState(''), [busy, setBusy] = useState(false);
  const field = key => ({ value: form[key], onChange: e => setForm(old => ({ ...old, [key]: e.target.value })) });
  async function submit(e) {
    e.preventDefault(); setError('');
    try {
      validateInstructor(form, data.users || []);
      if (form.password !== form.confirmation) throw new Error('Las contraseñas no coinciden.');
      setBusy(true);
      await service.createUser({ name: form.name, email: form.email, password: form.password, role: 'instructor', laboratoryIds: data.labs.map(lab => lab.id) });
      await reload(); setForm({ name: '', email: '', password: '', confirmation: '' }); setNotice('La cuenta de instructor se creó correctamente.');
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div className="page-stack">{!embedded && <PageHeading eyebrow="Administración" title="Instructores">Administra las cuentas de tus instructores.</PageHeading>}<Alert>El administrador gestiona el inventario y los usuarios. Los instructores consultan los cuatro laboratorios y registran consumos.</Alert><div className="table-wrap card"><table><caption className="sr-only">Cuentas registradas</caption><thead><tr><th>Nombre</th><th>Correo</th><th>Rol</th><th>Estado</th></tr></thead><tbody>{(data.users || []).map(u => <tr key={u.id}><td>{u.name}</td><td>{u.email}</td><td><Badge tone={u.role === 'admin' ? 'blue' : 'green'}>{roleLabel(u)}</Badge></td><td>{u.active ? 'Activo' : 'Inactivo'}</td></tr>)}</tbody></table></div><form onSubmit={submit} className="card form-card"><SectionHeading title="Registrar instructor">Las nuevas cuentas tienen rol de instructor. No se puede crear otro administrador.</SectionHeading>{error && <Alert tone="red">{error}</Alert>}<div className="form-grid"><Field label="Nombre completo *" autoComplete="off" required maxLength={100} {...field('name')} /><Field label="Correo *" type="email" autoComplete="off" required {...field('email')} /><Field label="Contraseña inicial *" type="password" autoComplete="new-password" minLength={10} required {...field('password')} /><Field label="Confirmar contraseña *" type="password" autoComplete="new-password" minLength={10} required {...field('confirmation')} /></div><div className="actions"><Badge tone="green">Rol: Instructor</Badge><Button type="submit" disabled={busy}>{busy ? 'Creando cuenta…' : 'Crear instructor'}</Button></div>{isDemo && <p className="muted small">Demostración local: usa contraseñas de prueba. La autenticación y los permisos definitivos los validará Quarkus.</p>}</form></div>;
}
