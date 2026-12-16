\set ON_ERROR_STOP on
DO $verificar$
BEGIN
    IF (SELECT count(*) FROM pg_tables WHERE schemaname='public' AND tableowner='inventario_owner') <> 39 THEN
        RAISE EXCEPTION 'La estructura no contiene las 39 tablas esperadas.';
    END IF;
    IF (SELECT count(*) FROM public.laboratorios) <> 4 OR (SELECT count(*) FROM public.ubicaciones) <> 4 THEN
        RAISE EXCEPTION 'Faltan laboratorios o ubicaciones.';
    END IF;
    IF EXISTS (SELECT 1 FROM public.usuarios) OR EXISTS (SELECT 1 FROM public.articulos) OR EXISTS (SELECT 1 FROM public.movimientos_inventario) THEN
        RAISE EXCEPTION 'La instalación inicial debe estar limpia.';
    END IF;
    IF has_database_privilege('inventario_app','inventario_laboratorios','CREATE')
       OR has_schema_privilege('inventario_app','public','CREATE') THEN
        RAISE EXCEPTION 'El rol de aplicación tiene permisos de creación inesperados.';
    END IF;
END;
$verificar$;
