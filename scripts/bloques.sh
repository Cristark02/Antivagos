#!/usr/bin/env bash
# Hace los bloques pendientes de PLAN.md contigo delante: una sesión nueva de Claude por bloque.
# Uso: scripts/bloques.sh [modelo]      (por defecto, opus)
# Al cerrar un bloque, escribe /exit y se abre el siguiente sin historial.
set -uo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
MODELO="${1:-opus}"

cerrados() { grep -cE '^- \[x\] [0-9]{2} ' PLAN.md; }
siguiente() { grep -m1 -oE '^- \[[ ~!]\] [0-9]{2} .*' PLAN.md; }

while linea="$(siguiente)"; do
  num="$(grep -m1 -oE '[0-9]{2}' <<<"$linea" | head -1)"
  antes="$(cerrados)"
  printf '\n\033[1m==> %s\033[0m\nCuando diga que está cerrado, escribe /exit.\n\n' "${linea:6}"
  claude --model "$MODELO" --permission-mode auto --autocompact 200k "/bloque-conmigo"

  if (( $(cerrados) > antes )); then
    echo "Compruebo los tests..."
    if scripts/test.sh todo; then continue; fi
    sed -i -E "s/^- \[x\] $num /- [~] $num /" PLAN.md
    git commit -qm "auto: reabre bloque $num, los tests fallan" -- PLAN.md
    echo "Los tests fallan: el bloque $num sigue abierto."
  fi
  read -rp "El bloque $num no está terminado. ¿Sigo con él en una sesión nueva? [S/n] " r || exit 0
  if [[ "$r" =~ ^[nN] ]]; then echo "Para seguir otro día: $PWD/scripts/bloques.sh"; exit 0; fi
done
printf '\n\033[1mPlan terminado.\033[0m Mira el principio de INFORME.md y sigue PRUEBAS.md.\n'
