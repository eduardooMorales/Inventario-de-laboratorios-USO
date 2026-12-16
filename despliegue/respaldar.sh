#!/usr/bin/env bash
set -Eeuo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
umask 077
mkdir -p respaldos
task_backup="respaldos/inventario-$(date -u +%Y%m%dT%H%M%SZ)-$$.dump"
trap 'echo "No se completó el respaldo; revisar archivo .parcial." >&2' ERR
sudo docker compose exec -T db pg_dump -U postgres -d inventario_laboratorios --format=custom --no-owner --no-acl > "$task_backup.parcial"
test -s "$task_backup.parcial"
sudo docker compose exec -T db pg_restore --list < "$task_backup.parcial" > /dev/null
mv -- "$task_backup.parcial" "$task_backup"
trap - ERR
printf 'Respaldo creado y catálogo verificado: %s\n' "$task_backup"
echo 'Copia este respaldo y el archivo .env a un lugar privado fuera del VPS.'
