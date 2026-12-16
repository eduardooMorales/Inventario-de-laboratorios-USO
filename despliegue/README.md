# Instalación de prueba en Ubuntu

Este directorio permite construir el sistema desde el código fuente del repositorio. Usa Ubuntu 24.04, Docker Engine y Docker Compose. Los contenedores ejecutan Java 21, Nginx y PostgreSQL 18.7.

## Alcance

Estas instrucciones son para una instalación nueva y una base limpia. En el VPS de prueba ya instalado no se deben repetir, crear otras contraseñas o reemplazar archivos sin respaldar y revisar la migración de la instalación existente.

El código del repositorio se compila durante `docker compose build`. El paquete compilado utilizado inicialmente en el VPS es una entrega anterior separada. La compilación completa de estas imágenes desde GitHub debe comprobarse en Ubuntu antes de sustituir una instalación existente.

## Instalación nueva

```bash
git clone https://github.com/eduardooMorales/Inventario-de-laboratorios-USO.git
cd Inventario-de-laboratorios-USO/despliegue
bash preparar.sh
sudo docker compose up -d --build --wait --wait-timeout 240
sudo docker compose ps
curl -fsS http://127.0.0.1:8080/api/health
```

El repositorio es privado. La cuenta que lo clone necesita acceso autorizado. `preparar.sh` genera contraseñas nuevas en `.env`, que no debe subirse a GitHub. No cambiar ese archivo después de inicializar la base sin coordinar el cambio de las contraseñas almacenadas.

La inicialización carga 39 tablas, cuatro laboratorios y catálogos. No incluye artículos, movimientos, fotografías ni cuentas del inventario real. Los SQL de `db/init` se ejecutan solo al crear un volumen nuevo. Si fallan, revisar los registros del servicio antes de continuar y conservar el volumen para diagnosticar el problema.

## Crear el administrador

```bash
sudo docker compose --profile herramientas run --rm crear-admin
```

La utilidad solicita nombre, apellidos, correo y una contraseña nueva para la aplicación. La contraseña admite un mínimo de 10 caracteres y un máximo de 72 bytes UTF-8. No se imprime ni se envía como argumento de consola. Si ya existe un administrador, no se crea otro.

## Acceso desde la computadora del usuario

Sustituir `IP_DEL_SERVIDOR` por la dirección real. Ejecutar desde PowerShell o una terminal local:

```bash
ssh -N -L 127.0.0.1:8090:127.0.0.1:8080 ubuntu@IP_DEL_SERVIDOR
```

Mantener la terminal abierta y visitar `http://localhost:8090`. El puerto web solo se publica en 127.0.0.1 del servidor. PostgreSQL y la API no publican puertos al exterior. La opción `SESSION_COOKIE_SECURE=false` corresponde exclusivamente a esta prueba por localhost sobre un túnel SSH. Para acceso web directo, configurar HTTPS, cookies seguras y el alcance de red autorizado por la universidad.

## Estado y respaldo

```bash
sudo docker compose ps
sudo docker compose logs --tail=100 db api web
bash respaldar.sh
```

El respaldo se genera en `respaldos/` y se comprueba que su catálogo pueda leerse. Conservar una copia y la configuración privada fuera del VPS. Antes de la entrega definitiva se debe comprobar una restauración en otra base.

Los datos permanecen en el volumen `postgres_data`. No ejecutar `docker compose down -v` para corregir problemas de arranque. La base con datos reales y la información de clasificación institucional no se incluyen en este repositorio.
