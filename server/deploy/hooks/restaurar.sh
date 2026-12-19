#!/usr/bin/env bash
# Con el servicio detenido, la imagen anterior restaura la base de antes del despliegue.
set -euo pipefail
"$COMPOSE_APP" "$APP" "$ANTERIOR" run --rm --no-deps -T cuaderno-server node dist/admin.js restaurar --desde "/backups/$RESPALDO"
