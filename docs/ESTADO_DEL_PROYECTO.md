# Estado del proyecto al 16 de diciembre de 2026

## Versión de trabajo

El repositorio reúne el frontend actualizado, el servicio de inventario integrado y los scripts para crear una base limpia con cuatro laboratorios. Se incluyen las correcciones locales de existencias utilizables, lotes, historial, marca/modelo, perfil, sesiones y registro de instructores.

## Comprobaciones documentadas

- Se realizaron pruebas unitarias del frontend y del backend y compilaciones de ambos componentes.
- La instalación inicial del paquete compilado en Ubuntu inició PostgreSQL, API y web con estado saludable.
- En el VPS de prueba se comprobó el inicio de sesión, la consulta de los cuatro laboratorios, el registro de un artículo, su permanencia al recargar y la separación del inventario entre laboratorios.
- En las comprobaciones previas y en una base temporal aislada se revisaron registros de artículos, movimientos, perfil e instructores.

El paquete inicial del VPS utilizó artefactos compilados. Los Dockerfiles de este repositorio compilan desde los fuentes y requieren una comprobación completa en Ubuntu antes de actualizar la instalación existente.

## Pendientes de validación institucional

- Confirmar la distribución, unidades y condiciones de los 91 registros del inventario recibido antes de importarlos.
- Completar las pruebas de operación con los datos validados y el personal responsable.
- Acordar el acceso institucional, HTTPS y las cuentas de administración.
- Comprobar respaldos y restauración, orientar a los usuarios y validar la instalación definitiva en la infraestructura elegida por la universidad.

No se acredita en esta versión la carga del inventario real ni la aceptación institucional definitiva.
