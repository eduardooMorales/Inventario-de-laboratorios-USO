import { formatCapacity } from '../utils/formatters';
import { useEffect, useState } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import { useInventory } from '../context';
import { LabCards } from './Dashboard';
import { isAdmin } from '../domain/permissions';
import { isConsumable, isExpired, hasExpiredStock, isLow, itemStatus, normalize, quantityLabel, consumptionAvailable } from '../domain/inventory';
import { Alert, Badge, Button, Empty, Field, InventoryTable, MovementTable, PageHeading, SectionHeading, Status } from '../components/ui';

export default function Inventory() {
  const { data, user } = useInventory();
  const [params, setParams] = useSearchParams();
  const [page, setPage] = useState(1);
  const lab = params.get('lab') || '', type = params.get('tipo') || '', status = params.get('estado') || '', search = params.get('q') || '', area = params.get('area') || '', category = params.get('subcategoria') || '';
  useEffect(() => setPage(1), [lab, type, status, search, area, category]);
  function filter(key, value) {
    const next = new URLSearchParams(params);
    value ? next.set(key, value) : next.delete(key);
    if (key === 'area') next.delete('subcategoria');
    setParams(next, { replace: true });
  }
  const selected = data.labs.find(l => l.id === lab);
  const labIndex = data.labs.findIndex(l => l.id === lab);
  const previousLab = data.labs[labIndex - 1];
  const nextLab = data.labs[labIndex + 1];
  const labItems = selected ? data.items.filter(i => i.labId === selected.id) : [];
  const areas = [...new Set(labItems.map(i => i.area).filter(Boolean))];
  const categories = [...new Set(labItems.filter(i => !area || i.area === area).map(i => i.category).filter(Boolean))];
  const types = [...new Set(labItems.map(item => item.type).filter(Boolean))].sort((a, b) => a.localeCompare(b, 'es'));
  const states = [...new Set(labItems.map(itemStatus))].filter(s => s !== 'Bajo mínimo');
  const items = labItems.filter(i => (!type || i.type === type) && (!area || i.area === area) && (!category || i.category === category) && (!status || (status === 'minimo' ? isLow(i) : status === 'alertas' ? isLow(i) || hasExpiredStock(i) : itemStatus(i) === status)) && normalize(`${i.name} ${i.code} ${i.serial || ''} ${i.capacity || ''} ${i.material || ''}`).includes(normalize(search)));
  const pages = Math.max(1, Math.ceil(items.length / 8));
  const currentPage = Math.min(page, pages);
  if (!selected) return <div className="page-stack">
    <PageHeading eyebrow="Inventario" title="Selecciona un laboratorio">{status === 'minimo' ? 'Consulta las existencias bajo el mínimo de cada laboratorio.' : status === 'alertas' ? 'Revisa las alertas de cada laboratorio.' : 'Entra al laboratorio para consultar sus artículos y existencias.'}</PageHeading>
    <LabCards expanded status={status} />
  </div>;
  return <div className="page-stack">
    <div className="inventory-heading"><PageHeading eyebrow="Inventario" title={selected.name}>Consulta y gestiona los recursos de este laboratorio.</PageHeading><nav className="lab-switcher" aria-label="Cambiar entre laboratorios"><Button secondary className="lab-switch-arrow" to={previousLab ? `/inventario?lab=${previousLab.id}` : undefined} disabled={!previousLab} aria-label="Laboratorio anterior" title={previousLab?.name || 'Primer laboratorio'}><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m14 6-6 6 6 6" /></svg></Button><span className="lab-switch-position" aria-label={`Laboratorio ${labIndex + 1} de ${data.labs.length}`}>{String(labIndex + 1).padStart(2, '0')} <span aria-hidden="true">/</span> {String(data.labs.length).padStart(2, '0')}</span><Button secondary className="lab-switch-arrow" to={nextLab ? `/inventario?lab=${nextLab.id}` : undefined} disabled={!nextLab} aria-label="Laboratorio siguiente" title={nextLab?.name || 'Último laboratorio'}><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="m10 6 6 6-6 6" /></svg></Button></nav></div>
    <div className="actions">{isAdmin(user) && <Button to={`/articulos/nuevo?lab=${lab}`}>+ Registrar artículo</Button>}<Button secondary to={`/movimientos/nuevo?lab=${lab}`}>Registrar movimiento</Button></div>
    <div className="filters inventory-filters"><Field label="Buscar artículo" placeholder="Nombre, código o número de serie" type="search" value={search} onChange={e => filter('q', e.target.value)} /><Field label="Estado" value={status} onChange={e => filter('estado', e.target.value)}><option value="">Todos los estados</option>{states.map(s => <option key={s}>{s}</option>)}{labItems.some(isLow) && <option value="minimo">Bajo de existencia mínima</option>}<option value="alertas">Todas las alertas</option>{status === 'minimo' && !labItems.some(isLow) && <option value="minimo">Bajo de existencia mínima</option>}</Field></div>
    <div className="filters two-columns"><Field label="Área" value={area} onChange={e => filter('area', e.target.value)}><option value="">Todas las áreas</option>{areas.map(a => <option key={a}>{a}</option>)}</Field><Field label="Subcategoría" value={category} onChange={e => filter('subcategoria', e.target.value)}><option value="">Todas las subcategorías</option>{categories.map(c => <option key={c}>{c}</option>)}</Field></div>
    <div className="tabs" role="group" aria-label="Filtrar por tipo">{['', ...types].map(t => <button className={type === t ? 'tab active' : 'tab'} key={t} onClick={() => filter('tipo', t)} aria-pressed={type === t}>{t || 'Todos'}{!t && <span> · {labItems.length}</span>}</button>)}</div>
    <InventoryTable items={items.slice((currentPage - 1) * 8, currentPage * 8)} />
    <div className="pagination"><p className="muted small">{items.length ? `Mostrando ${(currentPage - 1) * 8 + 1}–${Math.min(currentPage * 8, items.length)} de ${items.length} registros` : '0 registros encontrados'}</p><div className="actions"><Button secondary disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}>Anterior</Button><span className="muted small">{currentPage} / {pages}</span><Button secondary disabled={currentPage >= pages} onClick={() => setPage(currentPage + 1)}>Siguiente</Button></div></div>
  </div>;
}

export function ItemDetail() {
  const { data } = useInventory();
  const { id } = useParams();
  const item = data.items.find(i => i.id === id);
  if (!item) return <div className="card"><Empty title="Artículo no encontrado">Es posible que los datos de demostración se hayan restablecido.</Empty><Button to="/inventario">Volver al inventario</Button></div>;
  const lab = data.labs.find(l => l.id === item.labId);
  const history = data.movements.filter(m => m.itemId === id || m.destinationItemId === id);
  return <div className="page-stack"><PageHeading eyebrow={`Inventario / ${item.code}`} title={item.name} /><div className="actions"><Button secondary to={`/inventario?lab=${item.labId}`}>← Volver al inventario</Button>{item.status !== 'Dado de baja' && <Button to={`/movimientos/nuevo?articulo=${id}`}>Registrar movimiento</Button>}</div><div className="detail-grid"><section className="card detail-card"><Badge>{item.type.toUpperCase()}</Badge><SectionHeading title={item.name}>{item.mode === 'individual' ? 'Bien individual / código de inventario único' : `Control por cantidad / unidad base: ${item.unit}`}</SectionHeading><dl className="definition-list">{[['Código', item.code], ['Área', item.area], ['Subcategoría', item.category], ['Capacidad', formatCapacity(item.capacity)], ['Material', item.material], ['Tipo de kit', item.type === 'Kit' ? item.kitKind : ''], ['Contenido del kit', item.type === 'Kit' ? item.kitContents : ''], ['Uso', lab?.storageType === 'uso_directo' ? 'Uso diario' : 'Inventario del laboratorio'], ['Laboratorio', lab?.name], ['Ubicación', item.location], ['Serie', item.serial], ['Marca / modelo', item.brand], ['Lote', item.lot], ['Vencimiento', item.expiration]].filter(([, v]) => v).map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}</dl>{item.description && <p className="muted small">{item.description}</p>}</section><section className="card stock-card"><p className="muted">Existencia actual</p><strong className={`stock-number ${isLow(item) ? 'low-stock-text' : ''}`}>{quantityLabel(item.quantity, item.unit)}</strong><Status item={item} />{isConsumable(item) && <><p className="muted">Mínimo recomendado: {quantityLabel(item.minimum, item.unit)}</p>{isLow(item) && <p className="low-stock-text">Faltan {quantityLabel(Number((item.minimum - consumptionAvailable(item)).toFixed(6)), item.unit)} para alcanzar el mínimo.</p>}</>}{hasExpiredStock(item) && <Alert tone="red">Hay existencias vencidas que no pueden consumirse.</Alert>}{isConsumable(item) && item.tracksLots && <p className="muted small">Disponibles para consumo: {quantityLabel(consumptionAvailable(item), item.unit)}.</p>}</section></div><SectionHeading title="Historial del artículo">Todos los cambios conservan su responsable.</SectionHeading><MovementTable movements={history} labs={data.labs} /></div>;
}
