import { useState } from 'react';
import { useInventory } from '../context';
import { OPERATIONS } from '../data/seed';
import { normalize } from '../domain/inventory';
import { Alert, Button, Field, MovementTable, PageHeading } from '../components/ui';

export default function History() {
  const { data } = useInventory();
  const [lab, setLab] = useState(''), [operation, setOperation] = useState(''), [search, setSearch] = useState('');
  const [limit, setLimit] = useState(10);
  const movements = data.movements.filter(m => (!lab || m.labId === lab || m.destinationLabId === lab) && (!operation || m.operation === operation) && normalize(`${m.itemName} ${m.code} ${m.user} ${m.reason}`).includes(normalize(search)));
  return <div className="page-stack"><PageHeading eyebrow="Trazabilidad" title="Historial de movimientos" /><div className="filters"><Field label="Laboratorio" value={lab} onChange={e => { setLab(e.target.value); setLimit(10); }}><option value="">Todos los laboratorios</option>{data.labs.map(l => <option key={l.id} value={l.id}>{l.name}</option>)}</Field><Field label="Operación" value={operation} onChange={e => { setOperation(e.target.value); setLimit(10); }}><option value="">Todas las operaciones</option>{['Existencia inicial', ...OPERATIONS].map(o => <option key={o}>{o}</option>)}</Field><Field label="Buscar en historial" type="search" placeholder="Artículo, código, responsable o motivo" value={search} onChange={e => { setSearch(e.target.value); setLimit(10); }} /></div><MovementTable movements={movements.slice(0, limit)} labs={data.labs} /><div className="pagination"><p className="muted small">Mostrando {Math.min(limit, movements.length)} de {movements.length} movimientos</p>{limit < movements.length && <Button secondary onClick={() => setLimit(limit + 10)}>Ver más movimientos</Button>}</div><Alert><strong>Historial conservado</strong><p>Las correcciones deben registrarse como nuevos movimientos. El historial muestra fecha, motivo y responsable.</p></Alert><div><Button to="/movimientos/nuevo">Registrar movimiento</Button></div></div>;
}
