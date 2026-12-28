#!/usr/bin/env bash
# Instala Foco para Linux. Uso: ./install.sh [--dry-run]
# Se puede repetir para actualizar: conserva la lista y el código.
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"
source "$aqui/comun.sh"
# Delante: el Go de la distribución suele ser antiguo
export PATH="$HOME/.local/bin:$PATH"

# comprobar_go falla si Go no puede con go.mod. Desde 1.21 se baja solo la versión que pida.
comprobar_go() {
  local version
  if ! version="$(go version 2>/dev/null)" || [[ ! $version =~ go([0-9]+)\.([0-9]+)[^[:space:]]* ]]; then
    echo "Falta Go. Instálalo desde https://go.dev/dl y repite." >&2
    exit 1
  fi
  if ((BASH_REMATCH[1] == 1 && BASH_REMATCH[2] < 21)); then
    echo "Go ${BASH_REMATCH[0]#go} ($(command -v go)) es antiguo: hace falta 1.21 o posterior." >&2
    echo "Instala uno nuevo desde https://go.dev/dl, ponlo en el PATH o enlázalo en ~/.local/bin, y repite." >&2
    exit 1
  fi
}
((SECO)) || comprobar_go

tmp=""
if ((!SECO)); then
  tmp="$(mktemp -d)"
  trap 'rm -rf "$tmp"' EXIT
fi

# escribir DESTINO [root]: crea el fichero con lo que llega por la entrada.
escribir() {
  local destino="$1" como="${2:-}"
  if ((SECO)); then
    echo "+ crear $destino con:"
    sed 's/^/    /'
  elif [[ $como == root ]]; then
    cat >"$tmp/fichero"
    sudo install -Dm644 "$tmp/fichero" "$destino"
  else
    mkdir -p "$(dirname "$destino")"
    cat >"$destino"
  fi
}

echo "== Programa"
(cd "$aqui" && hacer go build -trimpath -o "${tmp:-<temporal>}/foco" .)
hacer sudo install -Dm755 "${tmp:-<temporal>}/foco" "$BINARIO"

echo "== Icono y lanzador"
for icono in "${FICHEROS_ICONO[@]}"; do
  hacer sudo install -Dm644 "$aqui/iconos/hicolor/$icono" "$ICONOS/$icono"
done
hacer sudo install -Dm644 "$aqui/$(basename "$LANZADOR")" "$LANZADOR"

echo "== Lista de bloqueo"
if [[ -e $ETC/blocklist.json ]]; then
  echo "Se conserva $ETC/blocklist.json"
else
  hacer sudo install -Dm644 "$aqui/../blocklist.json" "$ETC/blocklist.json"
fi

echo "== Ayudante (root): edita /etc/hosts durante el foco"
escribir "$UNIDAD_SISTEMA" root <<UNIDAD
[Unit]
Description=Antivagos: bloqueo durante el foco

[Service]
ExecStart=$BINARIO helper --uid $(id -u)
ExecStopPost=$BINARIO helper --limpiar
Restart=always
RestartSec=2
RuntimeDirectory=foco
NoNewPrivileges=yes
CapabilityBoundingSet=CAP_KILL
RestrictAddressFamilies=AF_UNIX
ProtectSystem=strict
# La carpeta y no solo hosts: si otro programa lo reemplaza, se sigue viendo.
ReadWritePaths=/etc
ProtectHome=yes
PrivateTmp=yes

[Install]
WantedBy=multi-user.target
UNIDAD
hacer sudo systemctl daemon-reload
hacer sudo systemctl enable foco-helper.service
hacer sudo systemctl restart foco-helper.service

echo "== Puerto UDP $PUERTO en el cortafuegos"
if tiene ufw; then
  hacer sudo ufw allow "$PUERTO/udp" comment Antivagos
fi
if tiene firewall-cmd; then
  hacer sudo firewall-cmd --permanent "--add-port=$PUERTO/udp" &&
    hacer sudo firewall-cmd --reload ||
    echo "firewalld no responde: abre el puerto $PUERTO/udp a mano."
fi

echo "== Código de emparejamiento"
codigo="$CONFIG/foco/codigo"
if [[ -s $codigo ]]; then
  echo "Se conserva $codigo"
elif ((SECO)); then
  echo "+ crear $codigo (solo para ti, 0600) con un código nuevo"
else
  (
    umask 077
    mkdir -p "$(dirname "$codigo")"
    # 80 bits al azar, en grupos de 4 para poder teclearlo.
    head -c 10 /dev/urandom | base32 | sed 's/..../&-/g; s/-$//' >"$codigo"
  )
fi

echo "== Servicio de usuario: sincroniza con el móvil y Focus Timer"
escribir "$UNIDAD_USUARIO" <<UNIDAD
[Unit]
Description=Antivagos: sincronización con el móvil y Focus Timer
StartLimitIntervalSec=0

[Service]
ExecStart=$BINARIO
Restart=always
RestartSec=5

[Install]
WantedBy=default.target
UNIDAD
hacer systemctl --user daemon-reload
hacer systemctl --user enable foco.service
hacer systemctl --user restart foco.service

echo "== QR de respaldo y ventana"
# Solo se avisa: lo demás funciona sin ella. No se importa GTK, que escribe en la casa.
if /usr/bin/python3 -I -c 'import gi
gi.require_version("Gtk", "4.0"); gi.require_version("Adw", "1"); gi.require_foreign("cairo")' 2>/dev/null; then
  echo "Lista: abre «Antivagos» en el menú de aplicaciones. También: foco emparejar"
else
  echo "Para usar la ventana y los QR faltan GTK 4 y libadwaita para Python."
  echo "En Debian o Ubuntu: sudo apt install python3-gi python3-gi-cairo gir1.2-gtk-4.0 gir1.2-adw-1"
fi

if ((!SECO)); then
  echo
  echo "Instalado. Código para el móvil: $(cat "$codigo")"
fi
