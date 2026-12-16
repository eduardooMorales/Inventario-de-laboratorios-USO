#!/usr/bin/env bash
set -Eeuo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"
command -v openssl >/dev/null || { echo 'Falta openssl.' >&2; exit 1; }
if [[ -e .env ]]; then
    echo '.env ya existe; se conservan las contraseñas existentes.'
else
    umask 077
    task_postgres_password=$(openssl rand -hex 32)
    task_app_password=$(openssl rand -hex 32)
    # noclobber evita sobrescribir un archivo creado por otra ejecución.
    (set -o noclobber; printf 'POSTGRES_PASSWORD=%s\nDB_PASSWORD=%s\n' "$task_postgres_password" "$task_app_password" > .env)
    unset task_postgres_password task_app_password
    echo 'Contraseñas nuevas generadas en .env con acceso privado.'
fi
chmod 600 .env
sudo docker compose config --quiet
echo 'Configuración válida. Próximo paso: sudo docker compose up -d --build --wait --wait-timeout 240'
