BEGIN;
SET LOCAL ROLE inventario_owner;
SET LOCAL search_path TO public;

INSERT INTO laboratorios(codigo,nombre) VALUES ('LAB-01','Laboratorio 01 LATI'),('LAB-02','Laboratorio 02 LABIOT'),('LAB-03','Laboratorio 03 LABI40'),('LAB-04','Laboratorio 04 LABSTEAM');
INSERT INTO tipos_ubicacion(nombre) VALUES ('Bodega física'),('Área de uso directo');
INSERT INTO ubicaciones(id_laboratorio,id_tipo_ubicacion,codigo,nombre) VALUES (1,1,'BOD-01','Bodega 1'),(2,1,'BOD-02','Bodega 2'),(3,1,'BOD-03','Bodega 3'),(4,2,'USO-04','Área de trabajo');
INSERT INTO roles(nombre) VALUES ('Administrador'),('Instructor'),('Encargado de inventario'),('Auditor');
INSERT INTO permisos(codigo,nombre) VALUES ('USUARIOS','Gestionar usuarios'),('CONSULTAR','Consultar inventario'),('ARTICULOS','Registrar artículos'),('PRACTICAS','Registrar prácticas'),('CONSUMOS','Registrar consumos'),('SOLICITAR','Solicitar préstamos'),('ENTREGAR','Entregar herramientas'),('DEVOLVER','Registrar devoluciones'),('AJUSTAR','Ajustar inventario'),('TRAZABILIDAD','Consultar trazabilidad');
INSERT INTO roles_permisos SELECT 1,id_permiso FROM permisos;
INSERT INTO roles_permisos VALUES (2,2),(2,4),(2,5),(2,6),(2,10),(3,2),(3,3),(3,5),(3,7),(3,8),(3,9),(3,10),(4,2),(4,10);
INSERT INTO areas(nombre) VALUES ('Química'),('Mecánica'),('Electricidad'),('Electrónica'),('Informática');
INSERT INTO categorias(id_area,nombre) VALUES (1,'Material de laboratorio'),(1,'Reactivos químicos'),(2,'Herramientas'),(2,'Materiales de fijación'),(3,'Instrumentos');
INSERT INTO subcategorias(id_categoria,nombre) VALUES (1,'Cristalería'),(1,'Material plástico'),(2,'Disolventes'),(2,'Sales'),(3,'Herramientas eléctricas'),(3,'Herramientas manuales'),(4,'Tornillos'),(5,'Medición');
INSERT INTO tipos_articulo(nombre,permite_prestamo,es_consumible) VALUES ('Herramienta',true,false),('Equipo',true,false),('Material reutilizable',true,false),('Producto consumible',false,true),('Kit reutilizable',true,false),('Kit consumible',false,true);
INSERT INTO unidades_medida(nombre,abreviatura,permite_decimales) VALUES ('Unidad','UND',false),('Kit','KIT',false),('Caja','CJA',false),('Litro','L',true),('Mililitro','mL',true),('Kilogramo','kg',true),('Gramo','g',true),('Metro','m',true),('Voltio','V',true),('Vatio','W',true);
INSERT INTO atributos(nombre,tipo_dato,id_unidad_medida) VALUES ('Capacidad','NUMERICO',5),('Material','TEXTO',NULL),('Voltaje','NUMERICO',9),('Potencia','NUMERICO',10);
INSERT INTO subcategorias_atributos VALUES (1,1,true),(1,2,true),(2,1,true),(2,2,true),(5,3,true),(5,4,true);
INSERT INTO estados_articulo(id_estado_articulo,nombre) VALUES
    (1,'Disponible'), (2,'Prestado'), (3,'Reservado'),
    (4,'Dañado'), (6,'Extraviado'), (7,'Dado de baja');
INSERT INTO tipos_movimiento(codigo,nombre) VALUES ('ENTRADA','Entrada'),('CONSUMO','Consumo'),('PRESTAMO','Préstamo'),('DEVOLUCION','Devolución'),('TRASLADO','Traslado'),('AJUSTE_POS','Ajuste positivo'),('AJUSTE_NEG','Ajuste negativo'),('BAJA','Baja'),('RESERVA','Reserva'),('LIB_RESERVA','Liberación'),('DANIO','Daño'),('PERDIDA','Pérdida'),('MANTENIMIENTO','Mantenimiento'),('RECUPERACION','Recuperación'),('ARMADO_KIT','Armado de kit'),('DESARMADO_KIT','Desarmado de kit');
SELECT setval(pg_get_serial_sequence('public.estados_articulo', 'id_estado_articulo'), (SELECT max(id_estado_articulo) FROM public.estados_articulo), true);
COMMIT;
