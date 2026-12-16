-- Campo opcional para la fotografía que ya permite seleccionar el formulario.
BEGIN;
SET LOCAL ROLE inventario_owner;
ALTER TABLE public.usuarios ADD COLUMN IF NOT EXISTS foto_perfil TEXT;
COMMIT;
