import { useState } from 'react';
import UniversityLogo from '../components/UniversityLogo';
import { Navigate } from 'react-router-dom';
import { useInventory } from '../context';
import { DEMO_USERS } from '../data/seed';
import { isDemo, service } from '../services';
import { Alert, Button, Field } from '../components/ui';

export default function Login() {
  const { user, setUser, error: sessionError } = useInventory();
  const [email, setEmail] = useState(isDemo ? DEMO_USERS[0].email : '');
  const [password, setPassword] = useState('');
  const [show, setShow] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  if (user) return <Navigate to="/resumen" replace />;
  async function submit(e) { e.preventDefault(); setError(''); setBusy(true); try { setUser(await service.login({ email, password })); } catch (e) { setError(e.message); } finally { setBusy(false); } }
  return <main className="login-page"><div className="login-shell">
    <section className="login-brand" aria-labelledby="login-intro-title">
      <UniversityLogo className="login-logo" />
      <div className="login-message">
        <p className="login-eyebrow">Inventario de laboratorios</p>
        <h1 id="login-intro-title">Todo en su lugar.<br /><span>Todo bajo control.</span></h1>
        <p className="login-description">Administra equipos, herramientas y consumibles desde un solo lugar.</p>
        <div className="login-labs" aria-label="Inventario de cuatro laboratorios"><div className="login-labs-heading"><LoginIcon name="grid" /><span>Cuatro laboratorios conectados</span></div><div className="login-lab-grid">{['01', '02', '03', '04'].map(number => <div className="login-lab-tile" key={number}><span>LAB</span><strong>{number}</strong></div>)}</div></div>
      </div>
      <p className="login-brand-footer">Cuatro laboratorios. Una visión compartida.</p>
    </section>
    <section className="login-panel" aria-labelledby="login-title"><form className="login-form" onSubmit={submit}>
      <header className="login-form-header"><div className="login-access"><span className="login-lock"><LoginIcon name="lock" /></span><span>Acceso docente</span></div><h2 id="login-title">Bienvenido de nuevo</h2><p>Ingresa tus credenciales para acceder al inventario.</p></header>
      {(error || sessionError) && <Alert tone="red">{error || sessionError}</Alert>}
      <div className="login-fields"><Field label="Correo institucional" type="email" autoComplete="username" placeholder="nombre@usonsonate.edu.sv" required value={email} onChange={e => setEmail(e.target.value)} />
      <div className="password-field"><Field label="Contraseña" type={show ? 'text' : 'password'} placeholder="Ingresa tu contraseña" required autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} /><button type="button" className="password-toggle" onClick={() => setShow(!show)} aria-label={show ? 'Ocultar contraseña' : 'Mostrar contraseña'} aria-pressed={show} title={show ? 'Ocultar contraseña' : 'Mostrar contraseña'}><LoginIcon name={show ? 'eye-off' : 'eye'} /></button></div></div>
      <Button type="submit" className="login-submit" disabled={busy}><span>{busy ? 'Ingresando…' : 'Iniciar sesión'}</span>{busy ? <span className="spinner" aria-hidden="true" /> : <LoginIcon name="arrow" />}</Button>
      <p className="login-access-note"><LoginIcon name="shield" /><span>Solo para el administrador e instructores autorizados.</span></p>
      {isDemo && <details className="demo-login"><summary>Probar con una cuenta de ejemplo <span aria-hidden="true">+</span></summary><div className="demo-login-content"><div className="demo-account-buttons">{DEMO_USERS.map(u => <button type="button" disabled={busy} key={u.id} onClick={() => { setEmail(u.email); setPassword(''); }}>{u.role === 'admin' ? 'Administrador' : 'Instructor'}</button>)}</div><p>Contraseña: <code>DemoUSO2026!</code></p><p>Datos de prueba guardados en este navegador.</p></div></details>}
    </form></section>
  </div><p className="login-page-footer">Universidad de Sonsonate <span aria-hidden="true">·</span> Gestión interna de recursos</p></main>;
}

function LoginIcon({ name }) {
  const paths = {
    grid: <><rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" /><rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" /></>,
    lock: <><rect x="5" y="10" width="14" height="11" rx="2.5" /><path d="M8 10V7a4 4 0 0 1 8 0v3m-4 5v2" /></>,
    eye: <><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></>,
    'eye-off': <><path d="m3 3 18 18M10.6 5.1 12 5c6.5 0 10 7 10 7a20 20 0 0 1-3 3.9M6.1 6.1A20 20 0 0 0 2 12s3.5 7 10 7a11 11 0 0 0 5.1-1.3M10 10a3 3 0 0 0 4 4" /></>,
    arrow: <path d="M5 12h14m-6-6 6 6-6 6" />,
    shield: <><path d="M12 3 4.5 6v5c0 4.5 3 8 7.5 10 4.5-2 7.5-5.5 7.5-10V6L12 3Z" /><path d="m8.5 12 2.5 2.5 4.5-5" /></>,
  };
  return <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>;
}
