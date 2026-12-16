import { useState } from 'react';
import { useInventory } from '../context';
import { isDemo } from '../services';
import { hasExpiredStock, isLow, itemStatus } from '../domain/inventory';
import { downloadCsv } from '../domain/csv';
import { Alert, Button, Field, InventoryTable, MovementTable, PageHeading, SectionHeading } from '../components/ui';

const reports = [{ id: 'inventario', name: 'Inventario actual', description: 'Artículos por laboratorio, categoría y estado.' }, { id: 'alertas', name: 'Existencias bajas', description: 'Consumibles que requieren reposición o revisión.' }, { id: 'movimientos', name: 'Movimientos', description: 'Entradas, consumos, traslados y bajas.' }];
export default function Reports() {
  const { data, setNotice } = useInventory();
  const [lab, setLab] = useState(''), [report, setReport] = useState('inventario');
  const items = data.items.filter(i => (!lab || i.labId === lab) && (report !== 'alertas' || isLow(i) || hasExpiredStock(i)));
  const movements = data.movements.filter(m => !lab || m.labId === lab || m.destinationLabId === lab);
  function exportReport() {
    const rows = report === 'movimientos' ? [['Código', 'Fecha', 'Operación', 'Artículo', 'Laboratorio', 'Cantidad', 'Unidad', 'Responsable', 'Motivo'], ...movements.map(m => [m.code, m.date, m.operation, m.itemName, m.labName, m.quantity, m.unit, m.user, m.reason])] : [['Código', 'Artículo', 'Tipo', 'Área', 'Subcategoría', 'Capacidad', 'Material', 'Contenido del kit', 'Laboratorio', 'Ubicación', 'Cantidad', 'Unidad', 'Estado'], ...items.map(i => [i.code, i.name, i.type, i.area, i.category, i.capacity, i.material, i.kitContents, data.labs.find(l => l.id === i.labId)?.name, i.location, i.quantity, i.unit, itemStatus(i)])];
    downloadCsv(rows, `uso-${report}${isDemo ? '-demostracion' : ''}.csv`); setNotice('El reporte CSV se descargó correctamente.');
  }
  return <div className="page-stack"><PageHeading eyebrow="Reportes" title="Información para tomar decisiones" /><div className="filters two-columns"><Field label="Laboratorio" value={lab} onChange={e => setLab(e.target.value)}><option value="">Todos los laboratorios</option>{data.labs.map(l => <option key={l.id} value={l.id}>{l.name}</option>)}</Field><Field label="Tipo de reporte" value={report} onChange={e => setReport(e.target.value)}>{reports.map(r => <option key={r.id} value={r.id}>{r.name}</option>)}</Field></div><div className="report-grid">{reports.map(r => <section className={`card report-card ${report === r.id ? 'selected' : ''}`} key={r.id}><h2>{r.name}</h2><p className="muted">{r.description}</p><Button secondary onClick={() => setReport(r.id)}>Ver reporte</Button></section>)}</div><div className="report-toolbar"><SectionHeading title={reports.find(r => r.id === report).name}>{report === 'movimientos' ? movements.length : items.length} registros encontrados</SectionHeading><Button onClick={exportReport}>↓ Exportar CSV</Button></div>{report === 'movimientos' ? <MovementTable movements={movements} labs={data.labs} /> : <InventoryTable items={items} />}<Alert>CSV compatible con Excel. {isDemo ? 'El archivo contiene únicamente los datos de demostración de este navegador.' : 'El reporte contiene los datos consultados al servidor.'}</Alert></div>;
}
