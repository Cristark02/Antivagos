#!/bin/sh
# Un flatpak de mentira, con los textos de verdad (Flatpak 1.14). No instala nada.
# FALSO: bien | sin-internet | sin-sitio | falla | lento. Apunta cada orden en $FALSO_ORDENES.
[ -z "$FALSO_ORDENES" ] || echo "$LC_ALL $*" >>"$FALSO_ORDENES"
paso() { echo "$1"; sleep "${FALSO_PAUSA:-0.05}"; }

if [ "$1" = remote-add ]; then
  [ "$FALSO" != sin-internet ] && exit 0
  echo "error: Can't load uri https://dl.flathub.org/repo/flathub.flatpakrepo: While fetching https://dl.flathub.org/repo/flathub.flatpakrepo: [6] Couldn't resolve host name" >&2
  exit 1
fi
paso "Looking for matches…"
case "$FALSO" in
  falla) echo "error: No remote refs found for ‘flathub’" >&2; exit 1 ;;
  sin-sitio) echo "error: Not enough disk space to complete this operation" >&2; exit 1 ;;
  lento) echo $$ >"$FALSO_ORDENES.pid"; exec sleep 60 ;;
esac
for n in 1 2; do
  for pct in 0 25 50 75 100; do
    paso "Installing $n/2… ██████ $pct%  1.2 MB/s"
  done
done
fuera="$XDG_DATA_HOME/flatpak/exports/share"
mkdir -p "$fuera/applications" "$fuera/dbus-1/services"
printf '[Desktop Entry]\nType=Application\nName=Focus Timer\nExec=/bin/true\n' >"$fuera/applications/io.github.focustimerhq.FocusTimer.desktop"
printf '[D-BUS Service]\nName=io.github.focustimerhq.FocusTimer\nExec=/bin/true\n' >"$fuera/dbus-1/services/io.github.focustimerhq.FocusTimer.service"
echo "Installation complete."
