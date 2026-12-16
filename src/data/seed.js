export const LAB_NAMES = ['Laboratorio 01 LATI', 'Laboratorio 02 LABIOT', 'Laboratorio 03 LABI40', 'Laboratorio 04 LABSTEAM'];
export const TYPES = ['Equipo', 'Herramienta', 'Consumible', 'Kit', 'Mobiliario'];
export const UNITS = ['unidad', 'kit', 'caja', 'litro', 'mililitro', 'kilogramo', 'gramo', 'metro'];
export const CLASSIFICATION = {
  'Química': ['Cristalería', 'Material plástico', 'Reactivos químicos', 'Material de protección', 'Limpieza y desinfección'],
  'Mecánica': ['Herramientas eléctricas', 'Herramientas manuales', 'Elementos de fijación', 'Kits de trabajo'],
  'Electricidad': ['Medición eléctrica', 'Alimentación eléctrica'],
  'Electrónica': ['Componentes', 'Instrumentación'],
  'Informática': ['Equipos de cómputo', 'Accesorios'],
  'General': ['Mesas y estaciones', 'Almacenamiento'],
};
export const STATES = ['Disponible', 'Dañado', 'Dado de baja'];
export const OPERATIONS = ['Entrada', 'Consumo', 'Traslado', 'Baja', 'Ajuste por conteo'];
export const DEMO_USERS = [
  { id: 'docente-1', name: 'Administrador', email: 'admin@usonsonate.edu.sv', role: 'admin' },
  { id: 'docente-2', name: 'Instructor 01', email: 'instructor1@usonsonate.edu.sv', role: 'instructor' },
];

export function laboratoryStorage(lab, index) {
  return { ...lab, storageName: index < 3 ? `Bodega 0${index + 1}` : 'Área de uso diario', storageType: index < 3 ? 'bodega' : 'uso_directo', description: index < 3 ? `Bodega del ${lab.name.toLowerCase()}` : 'Sin bodega · inventario de uso directo en el laboratorio' };
}

export function classifyItem(item) {
  const area = Object.keys(CLASSIFICATION).find(a => CLASSIFICATION[a].includes(item.category)) || 'Mecánica';
  return { area, capacity: '', material: '', kitKind: 'Reutilizable', kitContents: '', ...item };
}

export function createSeed() {
  const labs = Array.from({ length: 4 }, (_, i) => laboratoryStorage({ id: `lab-${i + 1}`, name: LAB_NAMES[i], code: `LAB / 0${i + 1}`, locations: ['Mesa 01', 'Mesa 03', 'Estante A', 'Gabinete B', 'Zona central'] }, i));
  const templates = [
    { name: 'Multímetro digital', code: 'EQ', type: 'Equipo', category: 'Medición eléctrica', mode: 'individual', quantity: 1, unit: 'unidad', minimum: 0, location: 'Mesa 01', status: 'Disponible', serial: 'SN-2026' },
    { name: 'Guantes de nitrilo', code: 'CO', type: 'Consumible', category: 'Material de protección', mode: 'cantidad', quantity: 8, unit: 'caja', minimum: 10, location: 'Estante A', status: 'Disponible', lot: 'GN-2026-08', expiration: '2028-08-30' },
    { name: 'Juego de pinzas', code: 'HE', type: 'Herramienta', category: 'Herramientas manuales', mode: 'cantidad', quantity: 12, unit: 'unidad', minimum: 0, location: 'Gabinete B', status: 'Disponible' },
    { name: 'Mesa de trabajo', code: 'MO', type: 'Mobiliario', category: 'Mesas y estaciones', mode: 'individual', quantity: 1, unit: 'unidad', minimum: 0, location: 'Zona central', status: 'Disponible' },
    { name: 'Fuente de alimentación', code: 'FA', type: 'Equipo', category: 'Alimentación eléctrica', mode: 'individual', quantity: 1, unit: 'unidad', minimum: 0, location: 'Mesa 03', status: 'Disponible' },
    { name: 'Alcohol al 70 %', code: 'AL', type: 'Consumible', category: 'Limpieza y desinfección', mode: 'cantidad', quantity: 6, unit: 'litro', minimum: 5, location: 'Estante A', status: 'Disponible', lot: 'AC-2026', expiration: '2028-05-20' },
  ];
  const items = labs.flatMap((lab, index) => templates.map((template, i) => ({ ...template, id: `item-${index + 1}-${i + 1}`, code: `${template.code}-${index + 1}${String(i + 1).padStart(2, '0')}`, labId: lab.id, quantity: i === 1 && index > 0 ? 15 : i === 5 && index === 2 ? 2 : template.quantity, serial: template.serial ? `${template.serial}-${index + 1}` : '', description: 'Artículo de ejemplo para la demostración del inventario.' })));
  items.push(
    { id: 'probeta-100', code: 'QUI-100', name: 'Probeta de 100 mL', type: 'Herramienta', area: 'Química', category: 'Cristalería', mode: 'cantidad', unit: 'unidad', quantity: 12, minimum: 0, labId: 'lab-1', location: 'Estante A', status: 'Disponible', capacity: '100 mL', material: 'Vidrio borosilicato' },
    { id: 'probeta-250', code: 'QUI-250', name: 'Probeta de 250 mL', type: 'Herramienta', area: 'Química', category: 'Material plástico', mode: 'cantidad', unit: 'unidad', quantity: 8, minimum: 0, labId: 'lab-1', location: 'Estante A', status: 'Disponible', capacity: '250 mL', material: 'Polipropileno' },
    { id: 'kit-tornillos', code: 'KIT-001', name: 'Kit de tornillos', type: 'Kit', area: 'Mecánica', category: 'Elementos de fijación', mode: 'cantidad', unit: 'kit', quantity: 20, minimum: 5, labId: 'lab-2', location: 'Gabinete B', status: 'Disponible', kitKind: 'Consumible', kitContents: 'Conjunto de tornillos y tuercas para una práctica. Se contabiliza el kit completo.' },
    { id: 'taladro-001', code: 'MEC-001', name: 'Taladro eléctrico', type: 'Herramienta', area: 'Mecánica', category: 'Herramientas eléctricas', mode: 'individual', unit: 'unidad', quantity: 1, minimum: 0, labId: 'lab-2', location: 'Gabinete B', status: 'Disponible', brand: 'Modelo de ejemplo', serial: 'TAL-2026-01', material: 'Metal y polímero' }
  );
  const classifiedItems = items.map(classifyItem);
  const movements = classifiedItems.map((item, i) => ({ id: `initial-${i}`, code: `MOV-${String(i + 1).padStart(4, '0')}`, operation: 'Existencia inicial', itemId: item.id, itemName: item.name, labId: item.labId, labName: labs.find(l => l.id === item.labId).name, quantity: item.quantity, delta: item.quantity, unit: item.unit, previous: 0, next: item.quantity, reason: 'Carga inicial de demostración', user: 'Administrador', date: '2026-11-01T14:00:00.000Z' }));
  return { version: 2, labs, items: classifiedItems, movements, users: DEMO_USERS.map(u => ({ ...u, active: true })) };
}
