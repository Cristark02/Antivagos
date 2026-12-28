#!/usr/bin/env bash
# Quita todo lo que puso install.sh. Uso: ./uninstall.sh [--dry-run]
set -euo pipefail
source "$(dirname "$0")/comun.sh"

# Lo que ya no esté (una instalación a medias) no detiene el resto.
echo "== Servicios"
hacer systemctl --user disable --now foco.service || true
hacer rm -f "$UNIDAD_USUARIO"
hacer systemctl --user daemon-reload
hacer sudo systemctl disable --now foco-helper.service || true
# Antes de borrar el programa. Si falla, se para aquí para no dejar hosts bloqueado.
if ((SECO)) || [[ -x $BINARIO ]]; then
  hacer sudo "$BINARIO" helper --limpiar
fi
hacer sudo rm -f "$UNIDAD_SISTEMA"
hacer sudo systemctl daemon-reload

echo "== Programa y lista"
hacer sudo rm -f "$BINARIO" "$LANZADOR" "${FICHEROS_ICONO[@]/#/$ICONOS/}"
hacer sudo rm -rf "$ETC"

echo "== Cortafuegos"
if tiene ufw; then
  hacer sudo ufw delete allow "$PUERTO/udp" || true
fi
if tiene firewall-cmd; then
  hacer sudo firewall-cmd --permanent "--remove-port=$PUERTO/udp" &&
    hacer sudo firewall-cmd --reload || true
fi

echo "== Código y estado"
hacer rm -rf "$CONFIG/foco" "$ESTADO"
