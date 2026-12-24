#!/usr/bin/env bash
# Ejecuta los bloques de PLAN.md uno tras otro, cada uno en una sesión nueva de Claude Code.
# Cada sesión empieza vacía (como un /clear) y solo lee PLAN.md y su bloque.
# Uso: scripts/auto.sh            sonnet en los bloques fáciles y opus en los difíciles
#      scripts/auto.sh sonnet     todo con un modelo
# Para cuando termina, cuando un bloque queda en [!] o tras 3 sesiones seguidas sin cerrar un bloque.
set -uo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"

# Evita que el PC se suspenda mientras trabaja.
if [[ -z "${FOCO_DESPIERTO:-}" ]] && command -v systemd-inhibit >/dev/null && systemd-inhibit --what=idle:sleep true 2>/dev/null; then
  export FOCO_DESPIERTO=1
  exec systemd-inhibit --what=idle:sleep --who=Foco --why="Claude trabajando" "$PWD/scripts/auto.sh" "$@"
fi

FIJO="${1:-}"
FACILES=" 00 01 03 05 "           # el resto, y cualquier reintento, usa opus
CONTEXTO="${CONTEXTO:-200k}"      # al llegar aquí resume la sesión para gastar menos
MAX_INTENTOS="${MAX_INTENTOS:-3}"
MAX_ESPERAS="${MAX_ESPERAS:-12}"
ESPERA="${ESPERA:-1800}"          # segundos entre reintentos si se agota el límite de uso
TOPE_SESION="${TOPE_SESION:-2h}"  # corta una sesión colgada
LOGS="$(git rev-parse --git-dir)/foco-logs"  # dentro de .git: nunca se sube
mkdir -p "$LOGS"

for c in claude jq git timeout; do
  command -v "$c" >/dev/null || { echo "Falta $c"; exit 1; }
done
if [[ -n "$(git status --porcelain)" ]]; then
  echo "Hay cambios sin commit. Guárdalos antes de empezar."; exit 1
fi

avisar() { echo "$(date +%H:%M) $1"; command -v notify-send >/dev/null && notify-send "Foco" "$1" || true; }
cerrados() { grep -cE '^- \[x\] [0-9]{2} ' PLAN.md; }
siguiente() { grep -m1 -oE '^- \[[ ~!]\] [0-9]{2} .*' PLAN.md; }

intentos=0 esperas=0
while linea="$(siguiente)"; do
  if [[ "$linea" == "- [!]"* ]]; then avisar "Te necesito: $linea (mira Traspaso en PLAN.md)"; exit 3; fi
  antes="$(cerrados)"
  log="$LOGS/$(date +%m%d-%H%M%S).json"
  num="$(grep -m1 -oE '[0-9]{2}' <<<"$linea" | head -1)"
  modelo="$FIJO"
  if [[ -z "$modelo" ]]; then
    modelo=opus
    [[ "$FACILES" == *" $num "* ]] && (( intentos == 0 )) && modelo=sonnet
  fi
  avisar "Empieza $linea ($modelo)"

  timeout "$TOPE_SESION" claude -p "/bloque" --model "$modelo" --autocompact "$CONTEXTO" \
    --permission-mode auto --permission-prompts none --output-format json </dev/null >"$log" 2>"$log.err"
  rc=$?

  if [[ $rc -ne 124 ]] && { [[ $rc -ne 0 ]] || [[ "$(jq -r '.is_error // false' "$log" 2>/dev/null)" == "true" ]]; }; then
    esperas=$((esperas + 1))
    if (( esperas > MAX_ESPERAS )); then avisar "Demasiados errores seguidos. Mira $log"; exit 4; fi
    avisar "Error o límite de uso ($(jq -r '.result // empty' "$log" 2>/dev/null | head -c 120)). Reintento en ${ESPERA}s"
    sleep "$ESPERA"
    continue
  fi
  esperas=0

  if (( $(cerrados) > antes )); then
    if scripts/test.sh todo; then
      intentos=0; avisar "Cerrado $linea"; continue
    fi
    # Dijo que estaba cerrado pero los tests fallan: se reabre.
    sed -i -E "s/^- \[x\] $num /- [~] $num /" PLAN.md
    git commit -qam "auto: reabre bloque $num, los tests fallan"
  fi
  intentos=$((intentos + 1))
  if (( intentos >= MAX_INTENTOS )); then avisar "Atascado en $linea tras $intentos sesiones"; exit 5; fi
done
avisar "Plan terminado. Sigue PRUEBAS.md"
