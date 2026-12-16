-- Ejecutar en inventario_laboratorios. Cambia únicamente los nombres de los cuatro laboratorios.
-- Conserva identificadores, códigos, ubicaciones, artículos y movimientos.
BEGIN;
DO $verificar$
BEGIN
  IF current_database() <> 'inventario_laboratorios' THEN
    RAISE EXCEPTION 'Selecciona la base inventario_laboratorios.';
  END IF;
  IF (SELECT count(*) FROM public.laboratorios
      WHERE (id_laboratorio, codigo) IN ((1,'LAB-01'),(2,'LAB-02'),(3,'LAB-03'),(4,'LAB-04'))) <> 4 THEN
    RAISE EXCEPTION 'Los identificadores y códigos no coinciden con los cuatro laboratorios esperados.';
  END IF;
END;
$verificar$;
WITH nombres(id_laboratorio, codigo, nombre) AS (
  VALUES
    (1, 'LAB-01', 'Laboratorio 01 LATI'),
    (2, 'LAB-02', 'Laboratorio 02 LABIOT'),
    (3, 'LAB-03', 'Laboratorio 03 LABI40'),
    (4, 'LAB-04', 'Laboratorio 04 LABSTEAM')
)
UPDATE public.laboratorios AS laboratorio
SET nombre = nombres.nombre
FROM nombres
WHERE laboratorio.id_laboratorio = nombres.id_laboratorio
  AND laboratorio.codigo = nombres.codigo;
COMMIT;
