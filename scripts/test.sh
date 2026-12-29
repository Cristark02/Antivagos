#!/usr/bin/env bash
# Uso: scripts/test.sh go|kotlin|apk|marca|todo, y en Windows (Git Bash) windows
# Si todo pasa imprime una línea; si falla, solo lo relevante (máx. 60 líneas).
set -uo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"

correr() {
  local nombre="$1"; shift
  local log rc
  log="$(mktemp)"
  "$@" >"$log" 2>&1
  rc=$?
  if [[ $rc -eq 0 ]]; then
    echo "OK $nombre"
  else
    grep -vE '^(ok |\?|PASS|=== RUN|> Task .*(UP-TO-DATE|NO-SOURCE)$|$)' "$log" | head -n 60
    echo "FALLO $nombre (código $rc)"
  fi
  rm -f "$log"
  return "$rc"
}

go_()     { [[ -d foco/pc ]] || { echo "falta foco/pc"; return 1; }; (cd foco/pc && go vet ./... && go test -race ./...); }
kotlin_() { ./gradlew :shared:jvmTest -q --console=plain; }
apk_()    { ./gradlew :androidApp:assembleFossDebug -q --console=plain && manifiesto_ && icono_ && libres_ && publicar_ && reducido_; }
marca_()  { "$(python_)" foco/marca/generar.py --comprobar; }

# En Windows, python3 suele ser solo el acceso directo de la tienda.
python_() { if python3 -c '' 2>/dev/null; then echo python3; else echo python; fi; }

# Lo de Go que vale en Windows. Sin -race, que necesita gcc.
gowin_()  { (cd foco/pc && go vet ./bloqueo ./windows && go test ./bloqueo ./windows); }
# Los del README no dependen de lo de Linux, y valen aquí.
leeme_()  { (cd foco/pc && go test leeme_test.go); }
linux_()  { (cd foco/pc && GOOS=linux go vet ./...); }

# La variante de F-Droid no puede llevar nada propietario.
libres_() {
  local lista
  lista="$(./gradlew :androidApp:dependencies --configuration fossReleaseRuntimeClasspath -q --console=plain)" || return 1
  grep -q 'org\.jetbrains' <<<"$lista" || { echo "no se ven las dependencias de foss"; return 1; }
  if grep -iE 'revenuecat|com\.google\.(android\.(gms|play)|firebase)|com\.android\.billingclient|crashlytics' <<<"$lista"; then
    echo "la variante foss lleva algo propietario (foco/docs/fdroid.md)"; return 1
  fi
}

# Sin una clave de fuera del repositorio no se publica, y se explica por qué. No llega a compilar.
publicar_() {
  local sale
  sale="$(scripts/publicar-apk.sh /no/existe.jks </dev/null 2>&1)" && { echo "publica sin clave"; return 1; }
  grep -q 'keytool -genkeypair' <<<"$sale" || { echo "no explica cómo crear la clave: $sale"; return 1; }
  sale="$(scripts/publicar-apk.sh scripts/test.sh </dev/null 2>&1)" && { echo "publica con una clave del repositorio"; return 1; }
  grep -q 'dentro del repositorio' <<<"$sale" || { echo "no avisa de la clave del repositorio: $sale"; return 1; }
}

# La versión que se publica, reducida: que siga estando lo que se crea por su nombre.
reducido_() {
  local sdk dexdump apk
  ./gradlew :androidApp:assembleFossRelease -q --console=plain || return 1
  sdk="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties)}"
  dexdump="$(ls "$sdk"/build-tools/*/dexdump | sort -V | tail -n1)"
  [[ -x $dexdump ]] || { echo "falta dexdump en $sdk"; return 1; }
  # Sin firmar, o firmado si hay un androidApp/keystore.jks
  apk="$(ls -t androidApp/build/outputs/apk/foss/release/*.apk | head -n1)"
  python3 scripts/comprobar-reducido.py "$dexdump" "$apk" \
    androidApp/build/intermediates/packaged_manifests/fossRelease/processFossReleaseManifestForPackage/AndroidManifest.xml
}

# El manifiesto que va en el APK, con lo que añadan las bibliotecas.
manifiesto_() {
  local m=androidApp/build/intermediates/packaged_manifests/fossDebug/processFossDebugManifestForPackage/AndroidManifest.xml
  [[ -s $m ]] || { echo "falta $m"; return 1; }
  if grep -n 'permission\.CAMERA\|hardware\.camera' "$m"; then
    echo "el manifiesto final pide la cámara (foco/docs/permisos.md)"; return 1
  fi
  # Ver todas las apps no hace falta, y leer la pantalla no se quiere
  if grep -n 'QUERY_ALL_PACKAGES\|BIND_ACCESSIBILITY_SERVICE' "$m"; then
    echo "el manifiesto final pide más de lo prometido (foco/docs/permisos.md)"; return 1
  fi
  local p
  for p in INTERNET ACCESS_LOCAL_NETWORK ACCESS_NETWORK_STATE CHANGE_WIFI_MULTICAST_STATE RECEIVE_BOOT_COMPLETED PACKAGE_USAGE_STATS SYSTEM_ALERT_WINDOW; do
    grep -q "android.permission.$p\"" "$m" || { echo "al manifiesto final le falta $p"; return 1; }
  done
  grep -q 'android:scheme="foco"' "$m" || { echo "el manifiesto final no abre foco://"; return 1; }
}

# El icono al que apunta el manifiesto del APK sale de foco/marca/antivagos.svg.
icono_() {
  local apk=androidApp/build/outputs/apk/foss/debug/androidApp-foss-debug.apk sdk aapt trazo capa id fichero
  sdk="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties)}"
  aapt="$(ls "$sdk"/build-tools/*/aapt2 | sort -V | tail -n1)"
  [[ -x $aapt ]] || { echo "falta aapt2 en $sdk"; return 1; }
  # recurso ID: el fichero que hay detrás de un recurso
  recurso() { "$aapt" dump resources "$apk" | grep -A1 "resource $1 " | sed -n 's/.*(file) \([^ ]*\).*/\1/p'; }
  id="$("$aapt" dump xmltree "$apk" --file AndroidManifest.xml | grep -A20 'E: application' | sed -n 's/.*:icon(.*=@\(0x[0-9a-f]*\).*/\1/p' | head -n1)"
  fichero="$(recurso "$id")"
  [[ -n $fichero ]] || { echo "el manifiesto final no tiene icono"; return 1; }
  for capa in foreground monochrome; do
    # Que estos ficheros salgan del maestro lo comprueba marca_
    trazo="$(sed -n 's/.*pathData="\([^"]*\)".*/\1/p' "shared/src/commonMain/composeResources/drawable/ic_launcher_$capa.xml" | head -n1)"
    [[ -n $trazo ]] || { echo "no se lee la capa $capa"; return 1; }
    id="$("$aapt" dump xmltree "$apk" --file "$fichero" | grep -A3 "E: $capa" | sed -n 's/.*=@\(0x[0-9a-f]*\).*/\1/p' | head -n1)"
    "$aapt" dump xmltree "$apk" --file "$(recurso "$id")" | grep -F "$trazo" >/dev/null ||
      { echo "la capa $capa del icono del APK no es la del maestro"; return 1; }
  done
}

case "${1:-}" in
  go)     correr go go_ ;;
  kotlin) correr kotlin kotlin_ ;;
  apk)    correr apk apk_ ;;
  marca)  correr marca marca_ ;;
  todo)
    fallo=0
    # A la vez, porque no comparten nada. Los de Gradle no: se esperarían entre ellos.
    correr marca marca_ & marca=$!
    correr go go_ || fallo=1
    wait "$marca" || fallo=1
    correr kotlin kotlin_ || fallo=1
    correr apk apk_ || fallo=1
    exit "$fallo"
    ;;
  windows)
    fallo=0 pids=()
    for parte in marca gowin leeme linux; do correr "$parte" "${parte}_" & pids+=($!); done
    correr kotlin kotlin_ || fallo=1
    for pid in "${pids[@]}"; do wait "$pid" || fallo=1; done
    exit "$fallo"
    ;;
  *) echo "uso: $0 go|kotlin|apk|marca|windows|todo" >&2; exit 2 ;;
esac
