-- Ejecutar una vez en inventario_laboratorios con inventario_admin o postgres.
-- Añade almacenamiento para el campo ya existente en el formulario.
BEGIN;
SET LOCAL ROLE inventario_owner;
ALTER TABLE public.articulos
    ADD COLUMN IF NOT EXISTS marca_modelo VARCHAR(100);
COMMIT;

-- Campo opcional para la fotografía que ya permite seleccionar el formulario.
BEGIN;
SET LOCAL ROLE inventario_owner;
ALTER TABLE public.usuarios ADD COLUMN IF NOT EXISTS foto_perfil TEXT;
COMMIT;
