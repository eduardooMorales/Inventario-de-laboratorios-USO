import { formatCapacity } from '../utils/formatters';
import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useInventory } from '../context';
import { normalize, quantityLabel, validateItem } from '../domain/inventory';
import { isDemo, service } from '../services';
import { Alert, Badge, Button, Field, PageHeading, SectionHeading } from '../components/ui';

function subcategoriesFor(area) {
  return area?.categories.flatMap(category => category.subcategories || []) || [];
}

function itemTypeOptions(articleTypes) {
  const options = [];
  let hasKit = false;
  for (const type of articleTypes) {
    if (/^kit\s+/i.test(type.name)) {
      hasKit = true;
      continue;
    }
    const value = type.name === 'Producto consumible' ? 'Consumible' : type.name;
    if (!options.some(option => option.value === value)) options.push({ value, label: value });
  }
  if (hasKit) options.push({ value: 'Kit', label: 'Kit' });
  return options;
}

function kitKinds(articleTypes) {
  return articleTypes
    .filter(type => /^kit\s+/i.test(type.name))
    .map(type => type.name.replace(/^kit\s+/i, ''))
    .map(name => name.charAt(0).toUpperCase() + name.slice(1).toLowerCase());
}

function findItemType(catalogs, type, kitKind) {
  const name = type === 'Kit'
    ? `Kit ${kitKind}`
    : type === 'Consumible'
      ? 'Producto consumible'
      : type;
  return catalogs.articleTypes.find(candidate => normalize(candidate.name) === normalize(name));
}

function findUnit(catalogs, name) {
  return catalogs.units.find(unit => normalize(unit.name) === normalize(name));
}

function defaultUnit(catalogs, type) {
  const unitName = type === 'Kit' ? 'Kit' : type === 'Consumible' ? 'Caja' : 'Unidad';
  return findUnit(catalogs, unitName) || catalogs.units[0];
}

function validateCatalogs(catalogs) {
  if (!catalogs || !Array.isArray(catalogs.areas) || !Array.isArray(catalogs.articleTypes) || !Array.isArray(catalogs.units)) {
    throw new Error('El servidor devolvió un catálogo de artículos con formato inválido.');
  }
  if (catalogs.areas.some(area => !Array.isArray(area.categories) || area.categories.some(category => !Array.isArray(category.subcategories)))) {
    throw new Error('El servidor devolvió una jerarquía de áreas y subcategorías inválida.');
  }
  if (!catalogs.areas.length || !catalogs.articleTypes.length || !catalogs.units.length) {
    throw new Error('El catálogo de artículos no contiene áreas, tipos o unidades disponibles.');
  }
  if (!catalogs.areas.some(area => subcategoriesFor(area).length)) {
    throw new Error('El catálogo no contiene subcategorías disponibles para registrar artículos.');
  }
  return catalogs;
}

export default function ItemForm() {
  const { data, user, reload, setNotice } = useInventory();
  const [params] = useSearchParams();
  const initialLab = data.labs.find(l => l.id === params.get('lab')) || data.labs[0];
  const [catalogs, setCatalogs] = useState(null);
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [form, setForm] = useState({
    name: '', code: '', area: '', categoryId: '', capacity: '', material: '',
    kitKind: 'Reutilizable', kitContents: '', type: 'Equipo', mode: 'individual',
    unitId: '', quantity: '1', minimum: '0', labId: initialLab?.id || '',
    location: initialLab?.locations?.[0] || '', status: 'Disponible', serial: '',
    brand: '', lot: '', expiration: '', description: '',
  });
  const [review, setReview] = useState(false), [busy, setBusy] = useState(false), [error, setError] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    let active = true;
    service.catalogs()
      .then(result => {
        const available = validateCatalogs(result);
        if (!active) return;
        const area = available.areas.find(candidate => candidate.name === 'Química') || available.areas[0];
        const firstSubcategory = subcategoriesFor(area)[0];
        const options = itemTypeOptions(available.articleTypes);
        const type = options.find(option => option.value === 'Equipo')?.value || options[0]?.value || '';
        const kinds = kitKinds(available.articleTypes);
        const kitKind = kinds.find(kind => kind === 'Reutilizable') || kinds[0] || 'Reutilizable';
        const selectedType = findItemType(available, type, kitKind);
        const isQuantityControlled = type === 'Kit' || Boolean(selectedType?.consumable);
        const unit = defaultUnit(available, type);
        setCatalogs(available);
        setForm(current => ({
          ...current,
          area: area?.name || '',
          categoryId: firstSubcategory?.id || '',
          type,
          kitKind,
          mode: isQuantityControlled ? 'cantidad' : 'individual',
          unitId: unit?.id || '',
          quantity: isQuantityControlled ? '0' : '1',
          labId: initialLab?.id || '',
          location: initialLab?.locations?.[0] || '',
        }));
      })
      .catch(catalogError => {
        if (active) setError(catalogError.message);
      })
      .finally(() => {
        if (active) setCatalogLoading(false);
      });
    return () => { active = false; };
  }, []);

  const area = catalogs?.areas.find(candidate => candidate.name === form.area);
  const subcategories = subcategoriesFor(area);
  const subcategory = subcategories.find(candidate => candidate.id === form.categoryId);
  const itemTypes = catalogs ? itemTypeOptions(catalogs.articleTypes) : [];
  const kitKindOptions = catalogs ? kitKinds(catalogs.articleTypes) : [];
  const selectedType = catalogs ? findItemType(catalogs, form.type, form.kitKind) : null;
  const isKit = form.type === 'Kit';
  const isConsumable = Boolean(selectedType?.consumable);
  const selectedUnit = catalogs?.units.find(unit => unit.id === form.unitId);
  const unitName = selectedUnit?.name.toLowerCase() || '';
  const lab = data.labs.find(l => l.id === form.labId);

  function payload() {
    return {
      name: form.name,
      code: form.code,
      type: form.type,
      area: area?.name || '',
      category: subcategory?.name || '',
      capacity: form.capacity,
      material: form.material,
      kitKind: form.kitKind,
      kitContents: form.kitContents,
      mode: form.mode,
      unit: unitName,
      quantity: Number(form.quantity),
      minimum: Number(form.minimum),
      labId: form.labId,
      location: form.location,
      status: form.status,
      serial: form.serial,
      brand: form.brand,
      lot: form.lot,
      expiration: form.expiration,
      description: form.description,
    };
  }

  function change(key, value) {
    setForm(old => {
      const next = { ...old, [key]: value };
      if (key === 'area') next.categoryId = subcategoriesFor(catalogs.areas.find(candidate => candidate.name === value))[0]?.id || '';
      if (key === 'type') {
        const kindOptions = kitKinds(catalogs.articleTypes);
        if (value === 'Kit') next.kitKind = kindOptions.find(kind => kind === old.kitKind) || kindOptions[0] || '';
        const typeRecord = findItemType(catalogs, value, next.kitKind);
        if (value === 'Kit' || typeRecord?.consumable) {
          next.mode = 'cantidad';
          next.unitId = defaultUnit(catalogs, value)?.id || '';
          next.quantity = '0';
        } else if (old.type === 'Kit') {
          next.unitId = findUnit(catalogs, 'Unidad')?.id || '';
          next.kitContents = '';
        }
        if (value !== 'Kit') next.kitContents = '';
      }
      if (key === 'kitKind') next.unitId = findUnit(catalogs, 'Kit')?.id || next.unitId;
      if (key === 'labId') next.location = data.labs.find(l => l.id === value)?.locations?.[0] || '';
      if (key === 'mode' && value === 'individual') {
        next.quantity = '1';
        next.unitId = findUnit(catalogs, 'Unidad')?.id || '';
        next.minimum = '0';
        next.lot = '';
        next.expiration = '';
      }
      return next;
    }); setError('');
  }

  const field = key => ({ value: form[key], onChange: e => change(key, e.target.value) });
  function submit(event) {
    event.preventDefault();
    try {
      if (form.quantity === '' || form.minimum === '') throw new Error('Completa las cantidades.');
      validateItem(payload(), data.items, data.labs, catalogs);
      setError('');
      setReview(true);
      window.scrollTo(0, 0);
    } catch (validationError) {
      setError(validationError.message);
    }
  }

  async function save() {
    setBusy(true);
    setError('');
    try {
      const item = payload();
      if (!isDemo) item.unit = selectedUnit.abbreviation;
      const created = await service.createItem(item, user);
      await reload();
      setNotice('El artículo se registró correctamente.');
      navigate(`/inventario/${created.id}`);
    } catch (saveError) {
      setError(saveError.message);
    } finally {
      setBusy(false);
    }
  }

  if (catalogLoading) {
    return <div className="page-stack"><PageHeading eyebrow="Alta de inventario" title="Registrar artículo" /><Alert>Cargando catálogos del servidor…</Alert></div>;
  }
  if (!catalogs) {
    return <div className="page-stack"><PageHeading eyebrow="Alta de inventario" title="Registrar artículo" /><Alert tone="red">{error || 'No se pudieron cargar los catálogos.'}</Alert><Button secondary to={`/inventario?lab=${initialLab?.id || ''}`}>Volver al inventario</Button></div>;
  }
  if (!lab) {
    return <div className="page-stack"><PageHeading eyebrow="Alta de inventario" title="Registrar artículo" /><Alert tone="red">No hay un laboratorio seleccionado disponible.</Alert></div>;
  }

  const item = payload();
  const integerStep = selectedUnit?.allowsDecimals ? '0.000001' : '1';
  return (
    <div className="page-stack">
      <PageHeading eyebrow={`${lab.name} / Alta de inventario`} title={review ? 'Revisar alta de artículo' : 'Registrar artículo'} />
      {error && <Alert tone="red">{error}</Alert>}
      {review ? (
        <>
          <section className="card review-card">
            <Badge>PASO FINAL</Badge>
            <h2>{form.name} · {form.code}</h2>
            <dl className="definition-list">
              {[
                ['Tipo', item.type],
                ['Área', item.area],
                ['Subcategoría', item.category],
                ['Capacidad', formatCapacity(form.capacity)],
                ['Material', form.material],
                ['Tipo de kit', isKit ? form.kitKind : ''],
                ['Contenido del kit', isKit ? form.kitContents : ''],
                ['Control', form.mode],
                ['Existencia inicial', quantityLabel(item.quantity, item.unit)],
                ['Ubicación', `${lab.name} / ${form.location}`],
                ['Estado', form.status],
                ['Serie', form.serial],
                ['Marca / modelo', form.brand],
                ['Lote', form.lot],
                ['Vencimiento', form.expiration],
              ].filter(([, value]) => value).map(([label, value]) => (
                <div key={label}><dt>{label}</dt><dd>{value}</dd></div>
              ))}
            </dl>
            <Alert>El alta inicial quedará registrada a nombre de {user.name}.</Alert>
          </section>
          <div className="actions">
            <Button secondary onClick={() => setReview(false)} disabled={busy}>Volver y corregir</Button>
            <Button onClick={save} disabled={busy}>{busy ? 'Registrando…' : 'Confirmar registro'}</Button>
          </div>
        </>
      ) : (
        <form onSubmit={submit} className="page-stack">
          <section className="card form-card">
            <SectionHeading title="Datos generales">Área → subcategoría → características. Los kits se contabilizan completos.</SectionHeading>
            <div className="form-grid">
              <Field label="Nombre *" {...field('name')} maxLength={150} required placeholder="Ej. Multímetro digital" />
              <Field label="Código de inventario *" {...field('code')} maxLength={40} required placeholder="Ej. EQ-010" />
              <Field label="Tipo *" {...field('type')}>
                {itemTypes.map(type => <option key={type.value} value={type.value}>{type.label}</option>)}
              </Field>
              <Field label="Área *" {...field('area')}>
                {catalogs.areas.map(candidate => <option key={candidate.id} value={candidate.name}>{candidate.name}</option>)}
              </Field>
              <Field label="Subcategoría *" value={form.categoryId} onChange={event => change('categoryId', event.target.value)}>
                {subcategories.map(candidate => <option key={candidate.id} value={candidate.id}>{candidate.name}</option>)}
              </Field>
              <Field label="Capacidad (si aplica)" {...field('capacity')} maxLength={60} placeholder="Ej. 100 mL, 250 mL" />
              <Field label="Material (si aplica)" {...field('material')} maxLength={100} placeholder="Ej. vidrio, plástico, acero" />
              <Field label="Modo de control *" {...field('mode')} disabled={isConsumable || isKit}>
                <option value="individual">Individual · código único</option>
                <option value="cantidad">Por cantidad</option>
              </Field>
              <Field label="Unidad de medida *" value={form.unitId} onChange={event => change('unitId', event.target.value)} disabled={form.mode === 'individual' || isKit}>
                {catalogs.units.map(unit => <option key={unit.id} value={unit.id}>{unit.name} ({unit.abbreviation})</option>)}
              </Field>
              {isKit && (
                <>
                  <Field label="Tipo de kit *" {...field('kitKind')}>
                    {kitKindOptions.map(kind => <option key={kind} value={kind}>{kind}</option>)}
                  </Field>
                  <Field label="Contenido del kit *" required {...field('kitContents')} maxLength={500} placeholder="Ej. conjunto de tornillos para una práctica" />
                </>
              )}
              <Field label="Laboratorio *" {...field('labId')}>
                {data.labs.map(candidate => <option value={candidate.id} key={candidate.id}>{candidate.name}</option>)}
              </Field>
              <Field label="Ubicación *" {...field('location')}>
                {lab.locations.map(location => <option key={location}>{location}</option>)}
              </Field>
              <Field label="Existencia inicial *" type="number" min="0" step={integerStep} required {...field('quantity')} disabled={form.mode === 'individual'} />
              <Field label="Estado inicial *" value="Disponible" disabled>
                <option value="Disponible">Disponible</option>
              </Field>
              {form.mode === 'individual' ? (
                <>
                  <Field label="Número de serie" {...field('serial')} maxLength={100} />
                  <Field label="Marca / modelo" {...field('brand')} maxLength={100} />
                </>
              ) : (
                <>
                  <Field label="Existencia mínima *" type="number" min="0" step={integerStep} required {...field('minimum')} />
                  <Field label="Lote (si aplica)" {...field('lot')} maxLength={60} />
                  <Field label="Vencimiento (si aplica)" type="date" {...field('expiration')} />
                </>
              )}
            </div>
            <label className="textarea-label">Descripción / observaciones
              <textarea value={form.description} onChange={event => change('description', event.target.value)} rows={3} maxLength={1000} />
            </label>
          </section>
          <div className="actions">
            <Button secondary to={`/inventario?lab=${form.labId}`}>Cancelar</Button>
            <Button type="submit">Revisar alta</Button>
          </div>
        </form>
      )}
    </div>
  );
}
