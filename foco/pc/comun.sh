# Lo que comparten install.sh y uninstall.sh. No se ejecuta solo.

BINARIO=/usr/local/bin/foco
ETC=/etc/foco
ICONOS=/usr/local/share/icons/hicolor
FICHEROS_ICONO=(scalable/apps/app.foco.Pomodoro.svg symbolic/apps/app.foco.Pomodoro-symbolic.svg)
LANZADOR=/usr/local/share/applications/app.foco.Ventana.desktop
PUERTO=53570
UNIDAD_SISTEMA=/etc/systemd/system/foco-helper.service
CONFIG="${XDG_CONFIG_HOME:-$HOME/.config}"
UNIDAD_USUARIO="$CONFIG/systemd/user/foco.service"
ESTADO="${XDG_STATE_HOME:-$HOME/.local/state}/foco"

SECO=0
case "$#:${1:-}" in
  0:) ;;
  1:--dry-run) SECO=1 ;;
  *) echo "uso: $0 [--dry-run]" >&2; exit 2 ;;
esac

if ((!SECO && EUID == 0)); then
  echo "Ejecútalo como tu usuario, sin sudo: ya lo pide para lo que lo necesita." >&2
  exit 1
fi

# Con el .deb puesto, install.sh taparía sus servicios y uninstall.sh borraría su configuración.
if [[ -e ${FOCO_PAQUETE:-/usr/lib/systemd/system/foco-helper.service} ]]; then
  echo "Antivagos está instalado con el paquete .deb: para actualizarlo, abre un .deb nuevo; para quitarlo," >&2
  echo "usa el centro de software o «sudo apt remove foco». Estos guiones mezclarían las dos instalaciones." >&2
  ((SECO)) || exit 1
fi

# hacer ejecuta la orden o, con --dry-run, solo la enseña.
hacer() {
  if ((SECO)); then
    echo "+ $*"
  else
    "$@"
  fi
}

tiene() { command -v "$1" >/dev/null || [[ -x /usr/sbin/$1 ]]; }
