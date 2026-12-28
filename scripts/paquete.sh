#!/usr/bin/env bash
# Crea el paquete .deb de Foco para Linux, sin root. Uso: scripts/paquete.sh [CARPETA]
# Sin carpeta, en build/. Necesita Go y dpkg-deb.
set -euo pipefail
destino="${1:-$(dirname "$0")/../build}"
mkdir -p "$destino"
destino="$(cd "$destino" && pwd)"
cd "$(dirname "$0")/../foco/pc"
export PATH="$HOME/.local/bin:$PATH"

version="$(sed -n 's/^\tversion *= "\([^"]*\)".*/\1/p' main.go)"
arquitectura="$(go env GOARCH)"
[[ -n $version ]] || { echo "no se lee la versión de main.go" >&2; exit 1; }
[[ $arquitectura == amd64 || $arquitectura == arm64 ]] || { echo "sin probar en $arquitectura" >&2; exit 1; }

# La fecha es la del último cambio: el mismo código da el mismo paquete.
SOURCE_DATE_EPOCH="$(git log -1 --format=%ct 2>/dev/null || date +%s)"
export SOURCE_DATE_EPOCH

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
chmod 755 "$tmp"
raiz="$tmp/raiz"

# poner ORIGEN DESTINO [MODO]
poner() { install -Dm"${3:-644}" "$1" "$raiz$2"; }

# Sin cgo no depende de la libc de nadie.
CGO_ENABLED=0 go build -trimpath -buildvcs=false -ldflags="-s -w" -o "$tmp/foco" .
poner "$tmp/foco" /usr/bin/foco 755
poner paquete/foco-helper.service /usr/lib/systemd/system/foco-helper.service
poner paquete/foco.service /usr/lib/systemd/user/foco.service
poner ../blocklist.json /usr/share/foco/blocklist.json
poner paquete/lintian-overrides /usr/share/lintian/overrides/foco
for icono in scalable/apps/app.foco.Pomodoro.svg symbolic/apps/app.foco.Pomodoro-symbolic.svg; do
  poner "iconos/hicolor/$icono" "/usr/share/icons/hicolor/$icono"
done
# Con la ruta entera: en el PATH podría ir antes otro foco.
sed 's|^Exec=foco |Exec=/usr/bin/foco |' app.foco.Ventana.desktop >"$tmp/lanzador"
poner "$tmp/lanzador" /usr/share/applications/app.foco.Ventana.desktop

# licencia NOMBRE FICHERO: las de lo que va dentro del programa
licencia() { printf '\n\n== %s ==\n\n' "$1"; cat "$2"; }
{
  cat paquete/copyright
  licencia godbus "$(go list -m -f '{{.Dir}}' github.com/godbus/dbus/v5)/LICENSE"
  licencia rsc.io/qr "$(go list -m -f '{{.Dir}}' rsc.io/qr)/LICENSE"
  licencia Go "$(go env GOROOT)/LICENSE"
} >"$tmp/copyright"
poner "$tmp/copyright" /usr/share/doc/foco/copyright
{
  printf 'foco (%s) unstable; urgency=medium\n\n  * Los cambios están en https://github.com/Cristark02/Antivagos\n\n' "$version"
  printf ' -- %s  %s\n' "$(sed -n 's/^Maintainer: //p' paquete/control)" "$(LC_ALL=C date -uRd "@$SOURCE_DATE_EPOCH")"
} | gzip -9n >"$tmp/changelog.gz"
poner "$tmp/changelog.gz" /usr/share/doc/foco/changelog.gz

mkdir "$raiz/DEBIAN"
sed "s/@VERSION@/$version/; s/@ARQUITECTURA@/$arquitectura/; s/@KIB@/$(du -sk --apparent-size "$raiz" | cut -f1)/" \
  paquete/control >"$raiz/DEBIAN/control"
chmod 644 "$raiz/DEBIAN/control"
install -m755 paquete/{preinst,postinst,prerm,postrm} "$raiz/DEBIAN/"
(cd "$raiz" && find usr -type f -print0 | LC_ALL=C sort -z | xargs -0 md5sum) >"$raiz/DEBIAN/md5sums"
chmod 644 "$raiz/DEBIAN/md5sums"
find "$raiz" -type d -exec chmod 755 {} + # diga lo que diga umask

# xz: las versiones de dpkg de antes de 2022 no abren zstd.
deb="$destino/foco_${version}_$arquitectura.deb"
dpkg-deb --root-owner-group -Zxz --build "$raiz" "$deb" >/dev/null
echo "$deb"
