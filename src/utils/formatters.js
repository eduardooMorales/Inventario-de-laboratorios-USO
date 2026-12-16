const capacityNumber = new Intl.NumberFormat('es-SV', {
  maximumFractionDigits: 6,
  useGrouping: false,
});

// Ajusta la presentación; conserva el valor original usado por los formularios y la API.
export function formatCapacity(value) {
  const text = String(value ?? '');
  const match = text.match(/^\s*(\d+(?:\.\d+)?)\s+([^\d].*?)\s*$/);
  return match ? `${capacityNumber.format(Number(match[1]))} ${match[2]}` : text;
}
