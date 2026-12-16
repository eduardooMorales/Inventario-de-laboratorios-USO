import { formatCapacity } from '../utils/formatters';
import { useId } from 'react';
import { Link } from 'react-router-dom';
import { isLow, itemStatus, quantityLabel, isConsumable, consumptionAvailable } from '../domain/inventory';

export function Button({ to, secondary = false, danger = false, children, className = '', ...props }) {
  const classes = `button ${secondary ? 'button-secondary' : ''} ${danger ? 'button-danger' : ''} ${className}`;
  return to ? <Link className={classes} to={to} {...props}>{children}</Link> : <button type="button" className={classes} {...props}>{children}</button>;
}
export function Field({ label, children, error, hint, className = '', ...props }) {
  const id = useId();
  return <div className={`field ${className}`}><label htmlFor={id}>{label}</label>{children ? <select id={id} aria-invalid={Boolean(error)} aria-describedby={error || hint ? `${id}-help` : undefined} {...props}>{children}</select> : <input id={id} aria-invalid={Boolean(error)} aria-describedby={error || hint ? `${id}-help` : undefined} {...props} />}{(error || hint) && <small id={`${id}-help`} className={error ? 'error-text' : ''}>{error || hint}</small>}</div>;
}
export function Badge({ children, tone = 'blue' }) { return <span className={`badge badge-${tone}`}>{children}</span>; }
export function Status({ item }) { const status = itemStatus(item); return <Badge tone={status === 'Disponible' ? 'green' : 'red'}>{status}</Badge>; }
export function PageHeading({ eyebrow, title, children }) { return <header className="page-heading"><p className="eyebrow">{eyebrow}</p><h1 tabIndex={-1}>{title}</h1><p className="muted">{children || 'Universidad de Sonsonate · Gestión de inventario'}</p></header>; }
export function SectionHeading({ title, children }) { return <div className="section-heading"><h2>{title}</h2>{children && <p className="muted">{children}</p>}</div>; }
export function Empty({ title = 'No hay resultados', children }) { return <div className="empty"><span className="empty-symbol" aria-hidden="true">⌕</span><h3>{title}</h3><p className="muted">{children || 'Prueba con otros filtros o registra un artículo.'}</p></div>; }
export function Alert({ children, tone = 'blue' }) { return <div className={`alert alert-${tone}`} role={tone === 'red' ? 'alert' : undefined}>{children}</div>; }
export function InventoryTable({ items }) {
  if (!items.length) return <div className="card"><Empty /></div>;
  return <div className="table-wrap card"><table><caption className="sr-only">Artículos del inventario</caption><thead><tr><th>Artículo / código</th><th>Área / subcategoría</th><th>Ubicación</th><th>Existencia</th><th>Estado</th><th><span className="sr-only">Acciones</span></th></tr></thead><tbody>{items.map(item => <tr key={item.id}><td><Link className="item-link" to={`/inventario/${item.id}`}>{item.name}</Link><small className="table-code">{item.code} · {item.type}{item.capacity ? ` · ${formatCapacity(item.capacity)}` : ''}</small></td><td>{item.area}<small className="table-code">{item.category}</small></td><td>{item.location}</td><td className={`nowrap ${isLow(item) ? 'low-stock-text' : ''}`}>{quantityLabel(item.quantity, item.unit)}{isConsumable(item) && consumptionAvailable(item) !== item.quantity && <small className="table-code">Para consumo: {quantityLabel(consumptionAvailable(item), item.unit)}</small>}</td><td><Status item={item} /></td><td><Link className="text-link" to={`/inventario/${item.id}`} aria-label={`Ver ${item.name}`}>Ver →</Link></td></tr>)}</tbody></table></div>;
}
export function formatDate(date) { return new Intl.DateTimeFormat('es-SV', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'America/El_Salvador' }).format(new Date(date)); }
export function MovementTable({ movements, labs = [] }) {
  if (!movements.length) return <div className="card"><Empty title="Sin movimientos">Los movimientos registrados aparecerán aquí.</Empty></div>;
  return <div className="table-wrap card"><table><caption className="sr-only">Historial de movimientos</caption><thead><tr><th>Fecha / código</th><th>Operación / artículo</th><th>Cantidad</th><th>Responsable</th><th>Motivo</th></tr></thead><tbody>{movements.map(m => <tr key={m.id}><td className="nowrap">{formatDate(m.date)}<small className="table-code">{m.code}</small></td><td><strong className="cell-title">{m.operation} · {m.itemName}</strong><small className="table-code">{m.labName}{m.destinationLabId ? ` → ${labs.find(l => l.id === m.destinationLabId)?.name || ''}` : ''}</small></td><td className={m.delta < 0 ? 'negative nowrap' : 'positive nowrap'}>{m.delta > 0 ? '+' : ''}{quantityLabel(m.operation === 'Traslado' ? m.quantity : m.delta, m.unit)}</td><td>{m.user}</td><td className="reason-cell">{m.reason}</td></tr>)}</tbody></table></div>;
}
