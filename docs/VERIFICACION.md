# Verificación del sistema

## Pruebas automatizadas

Desde la raíz del repositorio, con las dependencias y herramientas indicadas en el README:

```bash
npm ci
npm test
npm run build
cd backend
mvn -B -ntp verify
```

Las pruebas del frontend comprueban reglas de inventario, lotes, existencias y alcance de las consultas. Las del backend cubren autenticación, roles, sesiones, fotografías de perfil, usuarios y catálogos. Las compilaciones comprueban la construcción de ambos componentes.

Estas pruebas no sustituyen el recorrido funcional sobre una base de datos ni una instalación nueva con Docker.

## Resultado de la revisión técnica del 16 de diciembre de 2026

| Comprobación | Resultado |
| --- | --- |
| Pruebas del frontend (`npm test`) | Aprobadas. |
| Compilación del frontend (`npm run build`) | Aprobada. |
| Verificación del backend (`mvn -B -ntp verify`) | 19 pruebas aprobadas y compilación correcta. |
| Especificación OpenAPI | YAML y referencias internas verificados. |

## Comprobaciones documentadas

- Se verificaron el inicio de sesión, la consulta de los cuatro laboratorios y la conservación de un artículo al recargar en el servidor Ubuntu de prueba.
- Se comprobó la separación del inventario entre laboratorios.
- En el entorno de desarrollo y en una base temporal aislada se revisaron artículos, movimientos, perfil e instructores.
- La instalación inicial de Ubuntu se ejecutó a partir de un paquete compilado y sus tres servicios iniciaron con estado saludable.

La instalación limpia construida desde los Dockerfiles actuales aún no se ha completado de principio a fin en Ubuntu. Esa comprobación debe registrarse por separado antes de utilizarla para reemplazar una instalación existente.

## Aceptación de una instalación nueva

1. Construir los contenedores e iniciar los servicios siguiendo [la guía de instalación](../despliegue/README.md).
2. Verificar `docker compose ps`, la respuesta de `/api/health` y la estructura inicial: cuatro laboratorios, catálogos y ausencia de artículos y cuentas precargadas.
3. Crear el administrador mediante la utilidad indicada en la guía y entrar desde el navegador.
4. Registrar un artículo, consultar su detalle y comprobar su permanencia al recargar.
5. Registrar una entrada y un consumo; contrastar el saldo y el historial. Verificar que se rechace una operación que exceda lo disponible.
6. Comprobar un traslado entre laboratorios y los permisos de un instructor.
7. Guardar y volver a consultar la fotografía de perfil; cerrar sesión y volver a entrar.
8. Exportar un reporte y comprobar que refleje el laboratorio seleccionado.
9. Crear un respaldo y verificar su restauración en una base separada.

Registrar la versión del código, el entorno, la fecha y el resultado de cada comprobación. Utilizar datos de ejemplo identificables y un proyecto Docker separado cuando se pruebe en un servidor que ya contiene una instalación.
