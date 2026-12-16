import { Link } from 'react-router-dom';
import { useInventory } from '../context';
import { hasExpiredStock, isLow, isConsumable, quantityLabel, consumptionAvailable } from '../domain/inventory';
import { Badge, Button, Empty, formatDate, PageHeading, SectionHeading } from '../components/ui';

export function LabCards({ expanded = false, status = '' }) {
  const { data } = useInventory();
  return <div className={`lab-grid ${expanded ? 'lab-grid-expanded' : ''}`}>{data.labs.map(lab => {
    const items = data.items.filter(i => i.labId === lab.id && i.status !== 'Dado de baja');
    const low = items.filter(isLow).length;
    const consumableCount = items.filter(isConsumable).length;
    const cardCode = lab.code.replace(/^LAB\s*[-/]\s*/i, 'LABORATORIO-');
    const cardName = lab.name.replace(/^Laboratorio\s+\d+\s+/i, '');
    return <Link className="card lab-card" key={lab.id} to={`/inventario?lab=${lab.id}${status ? `&estado=${encodeURIComponent(status)}` : ''}`}><Badge>{cardCode}</Badge><h3>{cardName}</h3>{expanded && <p className="muted">{lab.storageType === 'uso_directo' ? 'Inventario de uso diario' : 'Equipos, herramientas y consumibles'}</p>}<p className="muted lab-counts"><span>{items.length} {items.length === 1 ? 'artículo registrado' : 'artículos registrados'}</span><span>{consumableCount} {consumableCount === 1 ? 'consumible' : 'consumibles'}</span></p><p className={low ? 'low-stock-text' : 'muted'}>{low ? `${low} consumible${low === 1 ? '' : 's'} bajo el mínimo` : 'Inventario actualizado'}</p><span className="text-link">Ver inventario <span aria-hidden="true">→</span></span></Link>;
  })}</div>;
}
export default function Dashboard() {
  const { data } = useInventory();
  const active = data.items.filter(i => i.status !== 'Dado de baja');
  const alerts = active.filter(i => isLow(i) || hasExpiredStock(i));
  const lowCount = active.filter(isLow).length;
  return <div className="page-stack"><PageHeading eyebrow="Vista general" title="Todo tu inventario, a la vista." /><section className={`low-stock-banner ${lowCount ? '' : 'low-stock-clear'}`} aria-labelledby="low-stock-title"><strong className="low-stock-count">{lowCount}</strong><div className="low-stock-copy"><h2 id="low-stock-title">Bajo de existencia mínima</h2><p>{lowCount ? `${lowCount === 1 ? 'Un consumible requiere' : `${lowCount} consumibles requieren`} reposición.` : 'Las existencias de consumibles están al día.'}</p></div><Button secondary to="/inventario?estado=minimo">Revisar por laboratorio <span aria-hidden="true">→</span></Button></section><SectionHeading title="Tus laboratorios">Selecciona un espacio para consultar sus recursos.</SectionHeading><LabCards /><div className="dashboard-bottom"><section className="card priority"><h2>Requieren tu atención</h2><p className="muted small">Existencias bajas y vencimientos</p>{alerts.length ? alerts.slice(0, 3).map(item => <Link className="alert-item" to={`/inventario/${item.id}`} key={item.id}><span>{item.name} · {data.labs.find(l => l.id === item.labId)?.name}</span><small className={isLow(item) ? 'low-stock-text' : ''}>{hasExpiredStock(item) ? 'Existencias vencidas' : `${quantityLabel(consumptionAvailable(item), item.unit)} / mínimo ${item.minimum}`}</small></Link>) : <p className="positive">No hay alertas pendientes.</p>}<Button to="/inventario?estado=alertas" secondary>Revisar alertas</Button></section><section className="card recent"><h2>Últimos movimientos</h2>{data.movements.length ? <ul className="recent-list">{data.movements.slice(0, 3).map(m => <li key={m.id}><time>{formatDate(m.date)}</time><span>{m.operation} · {m.itemName}</span><strong className={m.delta < 0 ? 'negative' : 'positive'}>{m.delta > 0 ? '+' : ''}{quantityLabel(m.operation === 'Traslado' ? m.quantity : m.delta, m.unit)}</strong></li>)}</ul> : <Empty title="Sin movimientos" />}<Button secondary to="/movimientos">Ver historial</Button></section></div></div>;
}
export function Laboratories() { return <div className="page-stack"><PageHeading eyebrow="Laboratorios" title="Cuatro espacios, un solo control." /><LabCards expanded /><p className="muted small">Consulta los artículos y existencias de cada laboratorio. El laboratorio 4 mantiene su inventario de uso diario.</p></div>; }
