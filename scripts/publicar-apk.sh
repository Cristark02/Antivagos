#!/usr/bin/env bash
# Compila la versión de publicación (foss) y la firma con tu clave. Uso: scripts/publicar-apk.sh [CLAVE.jks]
# Sin CLAVE, la pregunta. La contraseña la pide apksigner: no pasa por Gradle, ficheros ni variables.
set -euo pipefail
clave="${1:-}"
[[ -n $clave ]] || read -rp "Ruta de tu clave de firma (.jks): " clave || true
clave="${clave/#\~\//$HOME/}"
[[ -z $clave ]] || clave="$(realpath -m -- "$clave")"
cd "$(dirname "$0")/.."

if [[ ! -f $clave ]]; then
  cat >&2 <<'FIN'
No encuentro esa clave. Si aún no tienes una, créala tú, una sola vez y fuera de este repositorio:

  keytool -genkeypair -v -keystore ~/foco-firma.jks -alias foco -keyalg RSA -keysize 4096 -validity 10000

Guarda una copia del fichero y su contraseña: sin ellos no podrás actualizar la app ya instalada.
FIN
  exit 1
fi
if [[ $clave == "$(pwd -P)"/* ]]; then
  echo "Esa clave está dentro del repositorio y podría acabar publicada. Muévela fuera." >&2
  exit 1
fi

sdk="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null || true)}"
apksigner="$(ls "$sdk"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -n1 || true)"
[[ -x $apksigner ]] || { echo "Falta apksigner en el SDK de Android ($sdk)" >&2; exit 1; }
version="$(sed -n 's/^app-versionName *= *"\(.*\)"/\1/p' gradle/libs.versions.toml)"
[[ -n $version ]] || { echo "No se lee la versión de gradle/libs.versions.toml" >&2; exit 1; }

echo "Compilando Antivagos $version (tarda unos minutos)…"
./gradlew :androidApp:assembleFossRelease -q --console=plain
sin_firmar=androidApp/build/outputs/apk/foss/release/androidApp-foss-release-unsigned.apk
[[ -s $sin_firmar ]] || { echo "Falta $sin_firmar. ¿Hay un androidApp/keystore.jks?" >&2; exit 1; }

mkdir -p build
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
"$apksigner" sign --ks "$clave" --out "$tmp/foco.apk" "$sin_firmar"
"$apksigner" verify --print-certs "$tmp/foco.apk" | grep 'certificate SHA-256'
mv "$tmp/foco.apk" "build/foco-$version.apk"
echo "build/foco-$version.apk"
