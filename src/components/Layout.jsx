import { useEffect, useState } from 'react';
import { isAdmin } from '../domain/permissions';
import UniversityLogo from './UniversityLogo';
import AccountMenu from './AccountMenu';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useInventory } from '../context';
import { isDemo, service } from '../services';
import { Alert, Button } from './ui';

const NAV = [['/resumen', 'Resumen'], ['/laboratorios', 'Laboratorios'], ['/inventario', 'Inventario'], ['/movimientos', 'Movimientos'], ['/reportes', 'Reportes']];
export default function Layout() {
  const { user, setUser, data, error, loading, reload, notice, setNotice } = useInventory();
  const [open, setOpen] = useState(false);
  const [reset, setReset] = useState(false);
  const [logoutError, setLogoutError] = useState('');
  const [exiting, setExiting] = useState(false);
  const location = useLocation(), navigate = useNavigate();
  const [lastLab, setLastLab] = useState('');
  const query = new URLSearchParams(location.search);
  const currentLab = query.get('lab') || data?.items.find(i => location.pathname === `/inventario/${i.id}` || query.get('articulo') === i.id)?.labId;
  useEffect(() => { if (data?.labs.some(l => l.id === currentLab)) setLastLab(currentLab); }, [currentLab, data]);
  useEffect(() => { setOpen(false); window.scrollTo(0, 0); document.querySelector('h1')?.focus(); }, [location.pathname]);
  async function logout() { setExiting(true); try { await service.logout(); setUser(null); navigate('/login'); } catch (e) { setLogoutError(e.message); } finally { setExiting(false); } }
  async function resetData() { try { await service.reset(); await reload(); setReset(false); setNotice('Se restablecieron los datos de demostración.'); navigate('/resumen'); } catch (e) { setLogoutError(e.message); } }
  return <div className="app-shell"><a className="skip-link" href="#contenido">Saltar al contenido</a>{open && <button className="nav-scrim" aria-label="Cerrar menú" onClick={() => setOpen(false)} />}
    <aside className={`sidebar ${open ? 'sidebar-open' : ''}`}><div className="brand"><UniversityLogo className="sidebar-logo" /><small>INVENTARIO · LABORATORIOS</small></div><nav aria-label="Navegación principal">{NAV.map(([to, label]) => <NavLink key={to} to={to === '/inventario' && data?.labs.some(l => l.id === lastLab) ? `/inventario?lab=${lastLab}` : to} className={({ isActive }) => isActive ? 'nav-link active' : 'nav-link'}>{label}</NavLink>)}</nav><div className="sidebar-info"><p>Control interno</p><span>4 laboratorios<br />1 administrador e instructores</span></div><button className="logout" onClick={logout} disabled={exiting}>Cerrar sesión <span aria-hidden="true">↗</span></button>{isDemo && isAdmin(user) && <button className="reset-link" onClick={() => setReset(true)}>Restablecer demostración</button>}</aside>
    <div className="app-main"><div className="topbar"><div className="topbar-left"><button className="menu-toggle" aria-label="Abrir menú" aria-expanded={open} onClick={() => setOpen(!open)}>☰</button><span>Gestión de laboratorios</span></div><div className="topbar-user">{isDemo && <BadgeDemo />}<AccountMenu user={user} onLogout={logout} exiting={exiting} /></div></div>
      <main id="contenido" className="workspace" aria-busy={loading}>{notice && <div className="toast" role="status">{notice}<button aria-label="Cerrar aviso" onClick={() => setNotice('')}>×</button></div>}{logoutError && <Alert tone="red">{logoutError}</Alert>}{error ? <div className="stack"><Alert tone="red">{error}</Alert><Button onClick={reload}>Reintentar</Button></div> : !data ? <div className="loading" role="status"><span className="spinner" /> Cargando inventario…</div> : <Outlet />}</main>
    </div>{reset && <div className="modal-backdrop" onClick={() => setReset(false)}><section className="modal card" role="dialog" aria-modal="true" aria-labelledby="reset-title" onClick={e => e.stopPropagation()}><h2 id="reset-title">Restablecer demostración</h2><p>Se eliminarán las altas y movimientos de ejemplo guardados en este navegador y se recuperarán los datos iniciales.</p><div className="actions"><Button secondary onClick={() => setReset(false)} autoFocus>Cancelar</Button><Button danger onClick={resetData}>Restablecer</Button></div></section></div>}
  </div>;
}
function BadgeDemo() { return <span className="demo-indicator"><span />Modo demostración</span>; }
