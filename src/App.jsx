import { Component } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { InventoryProvider, useInventory } from './context';
import Layout from './components/Layout';
import Login from './pages/Login';
import Dashboard, { Laboratories } from './pages/Dashboard';
import Inventory, { ItemDetail } from './pages/Inventory';
import ItemForm from './pages/ItemForm';
import MovementForm from './pages/MovementForm';
import History from './pages/History';
import Reports from './pages/Reports';
import Administrator from './pages/Administrator';
import { isAdmin } from './domain/permissions';
import { Button, Empty } from './components/ui';

function ApplicationRoutes() {
  const { user, sessionReady } = useInventory();
  if (!sessionReady) return <main className="loading fullscreen" role="status"><span className="spinner" /> Preparando sesión…</main>;
  return <Routes><Route path="/login" element={<Login />} /><Route element={user ? <Layout /> : <Navigate to="/login" replace />}><Route index element={<Navigate to="/resumen" replace />} /><Route path="/resumen" element={<Dashboard />} /><Route path="/laboratorios" element={<Laboratories />} /><Route path="/inventario" element={<Inventory />} /><Route path="/inventario/:id" element={<ItemDetail />} /><Route path="/articulos/nuevo" element={<AdminOnly><ItemForm /></AdminOnly>} /><Route path="/movimientos" element={<History />} /><Route path="/movimientos/nuevo" element={<MovementForm />} /><Route path="/usuarios" element={<Navigate to="/administrador" replace />} /><Route path="/administrador" element={<AdminOnly><Administrator /></AdminOnly>} /><Route path="/reportes" element={<Reports />} /><Route path="*" element={<div className="card"><Empty title="Página no encontrada">La dirección que buscas no está disponible.</Empty><Button to="/resumen">Volver al resumen</Button></div>} /></Route></Routes>;
}
function AdminOnly({children}) { const { user } = useInventory(); return isAdmin(user) ? children : <Navigate to="/resumen" replace />; }
class ErrorBoundary extends Component {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() { return this.state.failed ? <main className="error-page"><h1>No pudimos mostrar esta pantalla</h1><p>Recarga la página para volver a intentarlo.</p><Button onClick={() => window.location.reload()}>Recargar</Button></main> : this.props.children; }
}
export default function App() { return <ErrorBoundary><InventoryProvider><ApplicationRoutes /></InventoryProvider></ErrorBoundary>; }
