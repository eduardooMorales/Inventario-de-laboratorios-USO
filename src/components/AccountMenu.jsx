import { useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { isAdmin, roleLabel } from '../domain/permissions';

export default function AccountMenu({ user, onLogout, exiting }) {
  const [open, setOpen] = useState(false);
  const container = useRef(null), trigger = useRef(null);
  const location = useLocation();
  useEffect(() => { setOpen(false); }, [location.key]);
  useEffect(() => {
    if (!open) return;
    function outside(event) { if (!container.current?.contains(event.target)) setOpen(false); }
    function escape(event) { if (event.key === 'Escape') { setOpen(false); trigger.current?.focus(); } }
    document.addEventListener('pointerdown', outside);
    document.addEventListener('focusin', outside);
    document.addEventListener('keydown', escape);
    return () => { document.removeEventListener('pointerdown', outside); document.removeEventListener('focusin', outside); document.removeEventListener('keydown', escape); };
  }, [open]);
  return <div className="account-menu" ref={container}>
    <button ref={trigger} type="button" className={`account-trigger ${open ? 'account-trigger-open' : ''}`} aria-label="Opciones de mi cuenta" aria-expanded={open} aria-controls="account-options" onClick={() => setOpen(!open)}>
      <span className="avatar">{user?.photoUrl ? <img src={user.photoUrl} alt="" /> : user?.name?.split(' ').map(s => s[0]).slice(0, 2).join('')}</span>
      <span className="account-name">{user?.name}<small>{roleLabel(user)}</small></span>
      <span className="account-chevron" aria-hidden="true">⌄</span>
    </button>
    {open && <nav id="account-options" className="account-dropdown" aria-label="Opciones de cuenta">
      <div className="account-dropdown-heading"><strong>{user?.name}</strong><span>{user?.email}</span></div>
      {isAdmin(user) && <><Link to="/administrador" onClick={() => setOpen(false)}>Mi perfil <small>Datos personales y fotografía</small></Link><Link to="/administrador?seccion=instructores" onClick={() => setOpen(false)}>Registrar instructor <small>Gestionar cuentas de instructores</small></Link></>}
      <button type="button" className="account-signout" disabled={exiting} onClick={() => { setOpen(false); onLogout(); }}>{exiting ? 'Cerrando sesión…' : 'Cerrar sesión'}</button>
    </nav>}
  </div>;
}
