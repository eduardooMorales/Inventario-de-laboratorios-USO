import { useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useInventory } from '../context';
import { service } from '../services';
import { Alert, Badge, Button, Field, PageHeading, SectionHeading } from '../components/ui';
import Users from './Users';

export default function Administrator() {
  const [params, setParams] = useSearchParams();
  const section = params.get('seccion') === 'instructores' ? 'instructores' : 'perfil';
  const setSection = value => setParams(value === 'instructores' ? { seccion: value } : {});
  return <div className="page-stack">
    <PageHeading eyebrow="Mi cuenta" title="Administrador">Administra tu perfil y las cuentas de los instructores.</PageHeading>
    <div className="tabs" role="group" aria-label="Secciones de administración">
      <button className={`tab ${section === 'perfil' ? 'active' : ''}`} aria-pressed={section === 'perfil'} onClick={() => setSection('perfil')}>Mi perfil</button>
      <button className={`tab ${section === 'instructores' ? 'active' : ''}`} aria-pressed={section === 'instructores'} onClick={() => setSection('instructores')}>Instructores</button>
    </div>
    {/* Keep the draft mounted when switching sections. */}
    <div hidden={section !== 'perfil'}><Profile /></div>
    <div hidden={section !== 'instructores'}><Users embedded /></div>
  </div>;
}

function Profile() {
  const { user, setUser, reload, setNotice } = useInventory();
  const [form, setForm] = useState({ name: user.name, email: user.email, photoUrl: user.photoUrl || '' });
  const [error, setError] = useState(''), [busy, setBusy] = useState(false), [reading, setReading] = useState(false);
  const upload = useRef(null);
  const change = key => e => setForm(old => ({ ...old, [key]: e.target.value }));
  async function choosePhoto(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setError('');
    if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type) || file.size > 1024 * 1024) {
      setError('Selecciona una imagen PNG, JPG o WebP de hasta 1 MB.'); e.target.value = ''; return;
    }
    setReading(true);
    try {
      const photoUrl = await new Promise((resolve, reject) => {
        const reader = new FileReader(); reader.onload = () => resolve(reader.result); reader.onerror = reject; reader.readAsDataURL(file);
      });
      await new Promise((resolve, reject) => { const image = new Image(); image.onload = resolve; image.onerror = reject; image.src = photoUrl; });
      setForm(old => ({ ...old, photoUrl }));
    } catch { setError('No se pudo leer esa imagen. Selecciona otra fotografía.'); }
    finally { setReading(false); if (upload.current) upload.current.value = ''; }
  }
  async function save(e) {
    e.preventDefault(); setBusy(true); setError('');
    try { const updated = await service.updateProfile(form); setUser(updated); await reload(); setNotice('Tu perfil se actualizó correctamente.'); }
    catch (e) { setError(e.message); }
    finally { setBusy(false); }
  }
  function cancel() { setForm({ name: user.name, email: user.email, photoUrl: user.photoUrl || '' }); setError(''); }
  return <form className="card form-card profile-card" onSubmit={save}>
    <SectionHeading title="Mi perfil">Actualiza tus datos y la fotografía que aparece en tu cuenta.</SectionHeading>
    {error && <Alert tone="red">{error}</Alert>}
    <div className="profile-photo-row">
      <div className="profile-photo">{form.photoUrl ? <img src={form.photoUrl} alt="Vista previa de tu foto de perfil" /> : <span aria-label="Sin fotografía">{form.name.trim().slice(0, 1).toUpperCase() || 'A'}</span>}</div>
      <div className="page-stack profile-photo-options"><div className="actions">
        <Button secondary onClick={() => upload.current?.click()} disabled={busy || reading}>{reading ? 'Cargando imagen…' : 'Cambiar foto'}</Button>
        {form.photoUrl && <Button secondary disabled={busy || reading} onClick={() => setForm(old => ({ ...old, photoUrl: '' }))}>Quitar foto</Button>}
      </div><p className="muted small">PNG, JPG o WebP · máximo 1 MB. Guarda los cambios para aplicar la foto.</p></div>
      <input ref={upload} type="file" accept="image/png,image/jpeg,image/webp" onChange={choosePhoto} hidden aria-label="Seleccionar foto de perfil" />
    </div>
    <div className="form-grid"><Field label="Nombre completo *" required maxLength={100} value={form.name} onChange={change('name')} autoComplete="name" /><Field label="Correo electrónico *" type="email" required value={form.email} onChange={change('email')} autoComplete="email" /></div>
    <div className="actions"><Badge>Administrador</Badge><span className="muted small">Único administrador del sistema</span></div>
    <div className="actions"><Button type="submit" disabled={busy || reading}>{busy ? 'Guardando…' : 'Guardar cambios'}</Button><Button secondary disabled={busy || reading} onClick={cancel}>Descartar cambios</Button></div>
  </form>;
}
