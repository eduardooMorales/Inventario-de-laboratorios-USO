-- Ejecutar como postgres en inventario_laboratorios.
-- Tercera etapa: permisos del README de Cristian, secciones 7, 8 y 9.
-- No carga registros ni contiene contraseñas.
BEGIN;

DO $verificacion$
BEGIN
    IF current_database() <> 'inventario_laboratorios' OR current_user <> 'postgres' THEN
        RAISE EXCEPTION 'Ejecuta este archivo como postgres en inventario_laboratorios.';
    END IF;
    IF (SELECT count(*) FROM pg_tables WHERE schemaname = 'public') <> 39
       OR EXISTS (SELECT 1 FROM pg_tables WHERE schemaname = 'public' AND tableowner <> 'inventario_owner') THEN
        RAISE EXCEPTION 'Revisar las 39 tablas y su propietario antes de asignar permisos.';
    END IF;
END;
$verificacion$;

ALTER ROLE inventario_app WITH LOGIN NOSUPERUSER NOCREATEDB
    NOCREATEROLE NOREPLICATION NOBYPASSRLS NOINHERIT;
REVOKE ALL PRIVILEGES ON DATABASE inventario_laboratorios FROM PUBLIC, inventario_app;
GRANT CONNECT ON DATABASE inventario_laboratorios TO inventario_app, inventario_admin;
REVOKE ALL PRIVILEGES ON SCHEMA public FROM PUBLIC, inventario_app;
GRANT USAGE ON SCHEMA public TO inventario_app;
REVOKE ALL PRIVILEGES ON ALL TABLES IN SCHEMA public FROM PUBLIC, inventario_app;
REVOKE ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public FROM PUBLIC, inventario_app;
REVOKE ALL PRIVILEGES ON ALL ROUTINES IN SCHEMA public FROM PUBLIC, inventario_app;

GRANT SELECT ON TABLE
    public.tipos_ubicacion,
    public.roles,
    public.permisos,
    public.roles_permisos,
    public.tipos_articulo,
    public.unidades_medida,
    public.estados_articulo,
    public.tipos_movimiento
TO inventario_app;

GRANT SELECT, INSERT, UPDATE ON TABLE
    public.laboratorios,
    public.ubicaciones,
    public.usuarios,
    public.usuarios_laboratorios,
    public.areas,
    public.categorias,
    public.subcategorias,
    public.articulos,
    public.atributos,
    public.kits,
    public.inventarios,
    public.lotes,
    public.inventarios_lotes,
    public.articulos_individuales,
    public.practicas,
    public.practicas_detalle,
    public.prestamos,
    public.prestamos_detalle,
    public.incidencias_prestamo
TO inventario_app;

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE
    public.subcategorias_atributos,
    public.articulos_atributos,
    public.kits_detalle
TO inventario_app;

GRANT SELECT, INSERT, DELETE ON TABLE
    public.usuarios_roles
TO inventario_app;

GRANT SELECT, INSERT ON TABLE
    public.consumos_practica,
    public.consumos_practica_detalle,
    public.devoluciones,
    public.devoluciones_detalle,
    public.movimientos_inventario,
    public.movimientos_inventario_detalle,
    public.movimientos_referencias,
    public.auditoria
TO inventario_app;

ALTER DEFAULT PRIVILEGES FOR ROLE inventario_owner
    REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC;
ALTER DEFAULT PRIVILEGES FOR ROLE inventario_owner
    REVOKE ALL ON TABLES FROM inventario_app;
ALTER DEFAULT PRIVILEGES FOR ROLE inventario_owner
    REVOKE ALL ON SEQUENCES FROM inventario_app;
ALTER DEFAULT PRIVILEGES FOR ROLE inventario_owner IN SCHEMA public
    REVOKE ALL ON TABLES FROM inventario_app;
ALTER DEFAULT PRIVILEGES FOR ROLE inventario_owner IN SCHEMA public
    REVOKE ALL ON SEQUENCES FROM inventario_app;

ALTER ROLE inventario_app IN DATABASE inventario_laboratorios
    SET search_path TO pg_catalog, public;
ALTER ROLE inventario_app IN DATABASE inventario_laboratorios
    SET statement_timeout TO '30s';
ALTER ROLE inventario_app IN DATABASE inventario_laboratorios
    SET lock_timeout TO '5s';
ALTER ROLE inventario_app IN DATABASE inventario_laboratorios
    SET idle_in_transaction_session_timeout TO '60s';
ALTER ROLE inventario_app IN DATABASE inventario_laboratorios
    SET timezone TO 'America/El_Salvador';
ALTER ROLE inventario_app CONNECTION LIMIT 20;

COMMIT;

-- Verificar los privilegios efectivos de las 39 tablas contra la matriz del README.
WITH esperado(tabla, lectura, insercion, actualizacion, eliminacion) AS (
  VALUES
    ('areas', true, true, true, false),
    ('articulos', true, true, true, false),
    ('articulos_atributos', true, true, true, true),
    ('articulos_individuales', true, true, true, false),
    ('atributos', true, true, true, false),
    ('auditoria', true, true, false, false),
    ('categorias', true, true, true, false),
    ('consumos_practica', true, true, false, false),
    ('consumos_practica_detalle', true, true, false, false),
    ('devoluciones', true, true, false, false),
    ('devoluciones_detalle', true, true, false, false),
    ('estados_articulo', true, false, false, false),
    ('incidencias_prestamo', true, true, true, false),
    ('inventarios', true, true, true, false),
    ('inventarios_lotes', true, true, true, false),
    ('kits', true, true, true, false),
    ('kits_detalle', true, true, true, true),
    ('laboratorios', true, true, true, false),
    ('lotes', true, true, true, false),
    ('movimientos_inventario', true, true, false, false),
    ('movimientos_inventario_detalle', true, true, false, false),
    ('movimientos_referencias', true, true, false, false),
    ('permisos', true, false, false, false),
    ('practicas', true, true, true, false),
    ('practicas_detalle', true, true, true, false),
    ('prestamos', true, true, true, false),
    ('prestamos_detalle', true, true, true, false),
    ('roles', true, false, false, false),
    ('roles_permisos', true, false, false, false),
    ('subcategorias', true, true, true, false),
    ('subcategorias_atributos', true, true, true, true),
    ('tipos_articulo', true, false, false, false),
    ('tipos_movimiento', true, false, false, false),
    ('tipos_ubicacion', true, false, false, false),
    ('ubicaciones', true, true, true, false),
    ('unidades_medida', true, false, false, false),
    ('usuarios', true, true, true, false),
    ('usuarios_laboratorios', true, true, true, false),
    ('usuarios_roles', true, true, false, true)
), comprobacion AS (
  SELECT *,
    has_table_privilege('inventario_app', format('public.%I',tabla), 'SELECT') = lectura
    AND has_table_privilege('inventario_app', format('public.%I',tabla), 'INSERT') = insercion
    AND has_table_privilege('inventario_app', format('public.%I',tabla), 'UPDATE') = actualizacion
    AND has_table_privilege('inventario_app', format('public.%I',tabla), 'DELETE') = eliminacion AS permisos_correctos,
    has_table_privilege('inventario_app', format('public.%I',tabla), 'TRUNCATE') AS puede_truncar
  FROM esperado
)
SELECT count(*) AS tablas_revisadas,
       count(*) FILTER (WHERE permisos_correctos) AS permisos_correctos,
       count(*) FILTER (WHERE puede_truncar) AS tablas_con_truncate,
       has_database_privilege('inventario_app','inventario_laboratorios','CONNECT') AS puede_conectar,
       has_database_privilege('inventario_app','inventario_laboratorios','CREATE') AS puede_crear_esquemas,
       has_schema_privilege('inventario_app','public','CREATE') AS puede_crear_tablas,
       EXISTS (
           SELECT 1 FROM pg_auth_members m
           JOIN pg_roles r ON r.oid = m.member
           WHERE r.rolname = 'inventario_app'
       ) AS app_con_otras_membresias
FROM comprobacion;
