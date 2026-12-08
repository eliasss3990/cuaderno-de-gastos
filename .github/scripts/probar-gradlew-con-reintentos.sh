#!/usr/bin/env bash
# Prueba gradlew-con-reintentos.sh con un gradlew falso: qué repite y qué no. Sale con error si algún caso no da lo esperado.
set -u
script="$(cd "$(dirname "$0")" && pwd)/gradlew-con-reintentos.sh"
carpeta=$(mktemp -d)
trap 'rm -rf "$carpeta"' EXIT
cd "$carpeta" || exit 1
cat > gradlew <<'FALSO'
#!/usr/bin/env bash
n=$(cat cuenta 2>/dev/null || echo 0); n=$((n + 1)); echo "$n" > cuenta
fallar() { printf '%s\n' "$1"; exit 1; }
case "$MODO" in
  r429) [ "$n" -lt 3 ] && fallar "FAILURE: Build failed with an exception.
      > Could not GET 'https://repo.maven.apache.org/x.pom'. Received status code 429 from server: Too Many Requests";;
  anidado) [ "$n" -lt 2 ] && fallar "FAILURE: Build failed with an exception.
> Could not GET 'https://repo.maven.apache.org/x.pom'.
      > Read timed out";;
  conectar) [ "$n" -lt 2 ] && fallar "FAILURE: Build failed with an exception.
> Could not GET 'https://x'.
      > Connect to repo.maven.apache.org:443 failed: connect timed out";;
  wrapper) [ "$n" -lt 2 ] && fallar "Exception in thread \"main\" java.io.IOException: Server returned HTTP response code: 503 for URL: https://services.gradle.org/x.zip
	at org.gradle.wrapper.Download.downloadInternal(Download.java:90)";;
  wrapperreset) [ "$n" -lt 2 ] && fallar "Exception in thread \"main\" java.net.SocketException: Connection reset
	at org.gradle.wrapper.Download.downloadInternal(Download.java:90)";;
  nombre) [ "$n" -lt 2 ] && fallar "FAILURE: Build failed with an exception.
> Could not GET 'https://x'.
      > Temporary failure in name resolution";;
  siempre429) fallar "FAILURE: Build failed with an exception.
> Could not GET 'https://x'. Received status code 429 from server: Too Many Requests";;
  demonioMuerto) fallar "ServidorRealTest > x
    Could not GET http://127.0.0.1:8094/x Received status code 503
    java.net.SocketException: Connection reset
Gradle build daemon disappeared unexpectedly";;
  compila) fallar "e: Unresolved reference 'x'
FAILURE: Build failed with an exception.";;
  reset) fallar "java.net.SocketException: Connection reset";;
  r404) fallar "> Could not find foo:bar:1.0. Searched in: repo.maven.apache.org";;
  r503prueba) fallar "ServidorRealTest > x FAILED
    java.io.IOException: Server returned HTTP response code: 503 for URL: http://127.0.0.1:8094/x";;
  previoYFalla) fallar "> Could not download optional.jar (recuperado)
ServidorRealTest > x FAILED
    java.net.SocketTimeoutException: Read timed out
FAILURE: Build failed with an exception.
* What went wrong: Execution failed for task ':red:test'. > There were failing tests.";;
esac
echo "BUILD SUCCESSFUL"
FALSO
chmod +x gradlew
errores=0
caso() { # nombre, modo, código esperado, intentos esperados
  rm -f cuenta
  MODO=$2 REINTENTOS_ESPERA=0 bash "$script" tarea > /dev/null 2>&1
  codigo=$?
  intentos=$(cat cuenta)
  if [ "$codigo" -eq "$3" ] && [ "$intentos" -eq "$4" ]; then
    echo "ok   $1"
  else
    echo "FALLA $1: código $codigo (esperado $3), intentos $intentos (esperado $4)"; errores=$((errores + 1))
  fi
}
caso "429 dos veces y luego anda" r429 0 3
caso "timeout en otra línea" anidado 0 2
caso "connect timed out en minúsculas" conectar 0 2
caso "caída del wrapper (503)" wrapper 0 2
caso "corte de conexión del wrapper" wrapperreset 0 2
caso "falla de nombre dentro del resumen" nombre 0 2
caso "error de compilación: no repite" compila 1 1
caso "Connection reset suelto de una prueba: no repite" reset 1 1
caso "404: no repite" r404 1 1
caso "503 que imprime una prueba: no repite" r503prueba 1 1
caso "ruido de una prueba antes del resumen: no repite" previoYFalla 1 1
caso "demonio muerto sin resumen: no repite" demonioMuerto 1 1
caso "falla de red persistente: se rinde a los 3 y devuelve el código" siempre429 1 3
# REINTENTOS_MAXIMOS: valor, intentos esperados con una falla de red persistente (0 y abc son inválidos: queda el 3 por defecto)
for par in 2:2 08:8 0:3 abc:3; do
  v=${par%%:*}; esperado=${par##*:}
  rm -f cuenta
  MODO=siempre429 REINTENTOS_MAXIMOS=$v REINTENTOS_ESPERA=0 bash "$script" tarea > /dev/null 2>&1
  if [ "$(cat cuenta)" -eq "$esperado" ]; then
    echo "ok   REINTENTOS_MAXIMOS=$v hace $esperado intentos"
  else
    echo "FALLA REINTENTOS_MAXIMOS=$v: $(cat cuenta) intentos (esperado $esperado)"; errores=$((errores + 1))
  fi
done
exit "$errores"
