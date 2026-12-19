#!/usr/bin/env bash
# Pruebas de los hooks de despliegue con docker y compose falsos; el respaldo de adjuntos usa rsync de verdad.
set -uo pipefail

hooks="$(cd "$(dirname "$0")/../hooks" && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/bin" "$tmp/app/adjuntos/v1" "$tmp/bk"
echo foto > "$tmp/app/adjuntos/v1/a.jpg"
cat > "$tmp/bin/docker" <<'FAKE'
#!/usr/bin/env bash
echo "docker $*" >> "$LLAMADAS"
case "$1" in
  inspect) echo "${ESTADO:-running}" ;;
  exec)
    case "$*" in
      *" ayuda") [ "${SIN_BACKUP:-}" = 1 ] && echo "  humo" || printf '  humo\n  backup  hace un respaldo\n' ;;
      *" backup "*) [ "${SIN_ARCHIVO:-}" = 1 ] && echo "listo" || echo "respaldo: /backups/2026-12-19T030000-predeploy.sqlite" ;;
    esac ;;
esac
FAKE
cat > "$tmp/compose-app.sh" <<'FAKE'
#!/usr/bin/env bash
echo "$*" >> "$LLAMADAS"
FAKE
cat > "$tmp/admin.sh" <<'FAKE'
#!/usr/bin/env bash
echo "admin $*" >> "$LLAMADAS"
[ "${FALLA_ADMIN:-}" != 1 ] || exit 1
[ "$1" = backup ] && : > "$BACKUPS_DIR/$(date -u +%FT%H%M%S)-${3}.sqlite"
exit 0
FAKE
chmod +x "$tmp/bin/docker" "$tmp/compose-app.sh" "$tmp/admin.sh"
export LLAMADAS="$tmp/llamadas" APP_DIR="$tmp/app" BACKUPS_DIR="$tmp/bk" COMPOSE_APP="$tmp/compose-app.sh" APP=cuaderno ANTERIOR=0.9.0 RESPALDO=copia.sqlite
fallos=0
codigo=0

fallo() { echo "FALLA: $1"; fallos=$((fallos + 1)); }
correr() { : > "$LLAMADAS"; PATH="$tmp/bin:$PATH" "$@" > "$tmp/salida" 2> "$tmp/errores"; codigo=$?; }

# antes: el respaldo previo solo existe si el servicio corre y sabe respaldar
ESTADO=exited correr "$hooks/antes.sh"
[ "$codigo" -eq 0 ] || fallo "antes con el servicio parado (salió con $codigo)"
grep -q '^respaldo=' "$tmp/salida" && fallo "antes: con el servicio parado no hay respaldo"
SIN_BACKUP=1 correr "$hooks/antes.sh"
[ "$codigo" -eq 0 ] || fallo "antes con una versión sin respaldos (salió con $codigo)"
grep -q '^respaldo=' "$tmp/salida" && fallo "antes: sin comando de respaldo no hay respaldo"
correr "$hooks/antes.sh"
[ "$codigo" -eq 0 ] || fallo "antes: caso base (salió con $codigo)"
grep -q '^respaldo=2026-12-19T030000-predeploy.sqlite$' "$tmp/salida" || fallo "antes: no informó el archivo: $(cat "$tmp/salida")"
grep -q 'backup --motivo predeploy' "$LLAMADAS" || fallo "antes: el motivo debe ser predeploy"
SIN_ARCHIVO=1 correr "$hooks/antes.sh"
[ "$codigo" -ne 0 ] || fallo "antes: si el respaldo no informa su archivo, no se despliega"

# restaurar y probar
correr "$hooks/restaurar.sh"
[ "$codigo" -eq 0 ] || fallo "restaurar (salió con $codigo)"
grep -q 'cuaderno 0.9.0 run --rm --no-deps -T cuaderno-server node dist/admin.js restaurar --desde /backups/copia.sqlite' "$LLAMADAS" || fallo "restaurar: comando incorrecto: $(cat "$LLAMADAS")"
correr "$hooks/probar.sh"
[ "$codigo" -eq 0 ] || fallo "probar (salió con $codigo)"
grep -q 'admin.js humo' "$LLAMADAS" || fallo "probar: debe correr el humo"

# respaldo diario: la base, los adjuntos con rsync y la rotación por días
hoy="$(date -u +%F)"
mkdir -p "$tmp/bk/adjuntos/2020-01-01" "$tmp/bk/adjuntos/2020-01-02"
: > "$tmp/bk/2020-01-02T030000-diario.sqlite"
CUADERNO_ADMIN="$tmp/admin.sh" correr "$hooks/respaldo.sh"
[ "$codigo" -eq 0 ] || fallo "respaldo (salió con $codigo): $(tail -3 "$tmp/salida")"
grep -q '== listo' "$tmp/salida" || fallo "respaldo: no terminó"
grep -q 'admin backup --motivo diario' "$LLAMADAS" || fallo "respaldo: no respaldó la base"
cmp -s "$tmp/app/adjuntos/v1/a.jpg" "$tmp/bk/adjuntos/$hoy/v1/a.jpg" || fallo "respaldo: los adjuntos no se copiaron"
[ ! -d "$tmp/bk/adjuntos/2020-01-01" ] || fallo "respaldo: debe rotar los adjuntos de un día sin respaldo de la base"
[ -d "$tmp/bk/adjuntos/2020-01-02" ] || fallo "respaldo: no debe rotar un día que sí tiene respaldo de la base"
CUADERNO_ADMIN="$tmp/admin.sh" FALLA_ADMIN=1 correr "$hooks/respaldo.sh"
[ "$codigo" -ne 0 ] || fallo "respaldo: si falla el de la base debe fallar"
[ -d "$tmp/bk/adjuntos/$hoy" ] || fallo "respaldo: aunque falle la base, los adjuntos se respaldan"

[ "$fallos" -eq 0 ] && echo "hooks: todos los casos pasan"
exit "$fallos"
