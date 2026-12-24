#!/usr/bin/env bash
# Uso: scripts/test.sh go|kotlin|apk|todo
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
apk_()    { ./gradlew :androidApp:assembleFossDebug -q --console=plain; }

case "${1:-}" in
  go)     correr go go_ ;;
  kotlin) correr kotlin kotlin_ ;;
  apk)    correr apk apk_ ;;
  todo)
    fallo=0
    correr go go_ || fallo=1
    correr kotlin kotlin_ || fallo=1
    correr apk apk_ || fallo=1
    exit "$fallo"
    ;;
  *) echo "uso: $0 go|kotlin|apk|todo" >&2; exit 2 ;;
esac
