package respaldo

import (
	"encoding/json"
	"os"
	"os/exec"
	"strings"
	"testing"
)

// Lo que se lee en la ventana para cada estado, sin abrirla.
func TestLosTextosDeLaVentana(t *testing.T) {
	base := map[string]any{"modo": "focus", "estado": "running", "transcurrido_ms": 60_000, "duracion_ms": 1_500_000,
		"bloqueo": "si", "bloqueo_motivo": "", "movil": "conectado", "movil_hace_s": 3, "focus_timer": true, "red": true}
	casos := []struct {
		que       string
		cambia    map[string]any
		instalado bool
		quiero    []string
		nunca     []string
	}{
		{"foco", nil, true, []string{"Foco|", "24:00", "Redes bloqueadas", "Móvil conectado", "Focus Timer está abierto"}, []string{"Foco en pausa"}},
		{"pausa", map[string]any{"estado": "paused"}, true, []string{"Foco en pausa", "24:00", "Redes bloqueadas"}, nil},
		{"descanso", map[string]any{"modo": "short_break", "bloqueo": "no", "duracion_ms": 300_000}, true,
			[]string{"Descanso corto", "04:00", "Sin bloqueo"}, nil},
		{"parado", map[string]any{"estado": "stopped", "bloqueo": "no", "transcurrido_ms": 0, "duracion_ms": 0}, true,
			[]string{"Parado", "Empieza un foco"}, []string{"00:00"}},
		{"infinito", map[string]any{"transcurrido_ms": 3_661_000, "duracion_ms": 86_400_000}, true, []string{"Foco sin límite", "1:01:01"}, nil},
		{"sin ayudante", map[string]any{"bloqueo": "fallo", "bloqueo_motivo": "roto"}, true, []string{"El bloqueo no funciona", "roto", "Reiniciar"}, nil},
		{"por activar", map[string]any{"bloqueo": "por_activar"}, true, []string{"Falta activar el bloqueo", "contraseña", "Activar|"}, []string{"Reiniciar"}},
		{"no contesta", map[string]any{"movil": "no_contesta"}, true, []string{"El móvil no contesta", "QR"}, nil},
		{"nunca", map[string]any{"movil": "nunca"}, true, []string{"Sin noticias del móvil", "Emparejar"}, nil},
		{"ausente", map[string]any{"movil": "ausente", "movil_hace_s": 200}, true, []string{"hace 3 min"}, nil},
		{"sin red", map[string]any{"red": false}, true, []string{"El ordenador no tiene red", "QR"}, []string{"Móvil conectado"}},
		{"cerrado", map[string]any{"focus_timer": false}, true, []string{"Focus Timer está cerrado", "Abrir"}, nil},
		{"sin instalar", map[string]any{"focus_timer": false}, false, []string{"Focus Timer no está instalado", "Flathub", "Ver página"}, nil},
	}
	fuente, err := os.ReadFile("textos.py")
	if err != nil {
		t.Fatal(err)
	}
	for _, c := range casos {
		e := map[string]any{}
		for _, m := range []map[string]any{base, c.cambia} {
			for k, v := range m {
				e[k] = v
			}
		}
		datos, _ := json.Marshal([]any{e, c.instalado})
		cmd := exec.Command("python3", "-I", "-c", string(fuente)+`
import json, sys
e, instalado = json.load(sys.stdin)
for linea in (cabecera(e), fila_bloqueo(e), fila_movil(e), fila_focus_timer(e, instalado)):
    print("|".join(linea) + "|")
`)
		cmd.Stdin = strings.NewReader(string(datos))
		salida, err := cmd.CombinedOutput()
		if err != nil {
			t.Fatalf("%s: %v\n%s", c.que, err, salida)
		}
		for _, trozo := range c.quiero {
			if !strings.Contains(string(salida), trozo) {
				t.Errorf("%s: falta %q en:\n%s", c.que, trozo, salida)
			}
		}
		for _, trozo := range c.nunca {
			if strings.Contains(string(salida), trozo) {
				t.Errorf("%s: sobra %q en:\n%s", c.que, trozo, salida)
			}
		}
	}
}
