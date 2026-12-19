#!/usr/bin/env bash
# Respaldo de la base justo antes de levantar la versión nueva: si la nueva migra y falla, la anterior no abre la base.
set -euo pipefail
admin() { docker exec cuaderno-server node dist/admin.js "$@"; }

estado="$(docker inspect -f '{{.State.Status}}' cuaderno-server 2> /dev/null || echo ausente)"
if [ "$estado" != running ]; then
  echo "aviso: el servicio no está corriendo ($estado): sin respaldo previo"
  exit 0
fi
if ! ayuda="$(admin ayuda 2> /dev/null)" || ! grep -q '^  backup ' <<< "$ayuda"; then
  echo "aviso: la versión que corre no tiene respaldos: sin respaldo previo"
  exit 0
fi
salida="$(admin backup --motivo predeploy)"
echo "$salida"
archivo="$(printf '%s\n' "$salida" | sed -n 's#^respaldo: /backups/##p')"
[ -n "$archivo" ] || { echo "el respaldo previo no informó su archivo" >&2; exit 1; }
echo "respaldo=$archivo"
