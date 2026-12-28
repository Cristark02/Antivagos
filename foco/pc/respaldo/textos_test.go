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
		{"emparejado y conectado", nil, true, []string{"Móvil conectado"}, []string{"Emparejar"}},
		{"nunca, con botón", map[string]any{"movil": "nunca"}, true, []string{"|Emparejar|"}, nil},
		{"ausente, con botón", map[string]any{"movil": "ausente"}, true, []string{"|Emparejar|"}, nil},
		{"no contesta, con botón", map[string]any{"movil": "no_contesta"}, true, []string{"|Emparejar|"}, nil},
		{"sin red, con botón", map[string]any{"red": false}, true, []string{"|Emparejar|"}, nil},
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

// La pestaña del temporizador: qué botones salen y qué se explica.
func TestLosBotonesDeCadaEstado(t *testing.T) {
	base := map[string]any{"modo": "focus", "estado": "running", "transcurrido_ms": 60_000, "duracion_ms": 1_500_000,
		"focus_timer": true, "ciclo": 2, "ciclos": 4}
	for _, c := range []struct {
		que       string
		cambia    map[string]any
		instalado bool
		quiero    string // principal|texto|encendidos|ciclo
		nota      string
	}{
		{"parado", map[string]any{"estado": "stopped", "ciclo": 0, "ciclos": 0}, true, "empezar|Empezar|empezar|", "Empieza un foco"},
		{"foco", nil, true, "pausar|Pausar|pausar saltar parar|Ciclo 2 de 4", "restante"},
		{"pausa", map[string]any{"estado": "paused"}, true, "seguir|Seguir|seguir saltar parar|Ciclo 2 de 4", "restante"},
		{"descanso acabado", map[string]any{"modo": "short_break", "estado": "paused", "transcurrido_ms": 300_000, "duracion_ms": 300_000},
			true, "seguir|Empezar foco|seguir saltar parar|Ciclo 2 de 4", "Descanso corto acabado"},
		{"foco acabado", map[string]any{"estado": "paused", "transcurrido_ms": 1_500_000}, true,
			"seguir|Empezar descanso|seguir saltar parar|Ciclo 2 de 4", "Foco acabado"},
		{"sin empezar", map[string]any{"estado": "paused", "transcurrido_ms": 0}, true, "seguir|Empezar|seguir saltar parar|Ciclo 2 de 4", "Foco por empezar"},
		{"cerrado a medias", map[string]any{"focus_timer": false, "ciclo": 0, "ciclos": 0}, true, "pausar|Pausar|pausar saltar parar|", "restante"},
		{"sin instalar", map[string]any{"focus_timer": false, "estado": "stopped", "ciclo": 0, "ciclos": 0}, false, "empezar|Empezar||", "Falta Focus Timer"},
	} {
		e := map[string]any{}
		for _, m := range []map[string]any{base, c.cambia} {
			for k, v := range m {
				e[k] = v
			}
		}
		datos, _ := json.Marshal([]any{e, c.instalado})
		fuente, err := os.ReadFile("textos.py")
		if err != nil {
			t.Fatal(err)
		}
		cmd := exec.Command("python3", "-I", "-c", string(fuente)+`
import json, sys
e, instalado = json.load(sys.stdin)
accion, texto, encendidos = botones(e, instalado)
print("|".join([accion, texto, " ".join(encendidos), ciclo(e)]))
print(" ".join(cabecera(e, instalado)))
`)
		cmd.Stdin = strings.NewReader(string(datos))
		salida, err := cmd.CombinedOutput()
		if err != nil {
			t.Fatalf("%s: %v\n%s", c.que, err, salida)
		}
		lineas := strings.SplitN(string(salida), "\n", 2)
		if lineas[0] != c.quiero {
			t.Errorf("%s: %q, se esperaba %q", c.que, lineas[0], c.quiero)
		}
		if !strings.Contains(lineas[1], c.nota) {
			t.Errorf("%s: falta %q en %q", c.que, c.nota, lineas[1])
		}
	}
}

// El anillo: la hora de dentro, lo que queda lleno y cuánto lleva cada etapa.
func TestLaEsfera(t *testing.T) {
	const base = `{"modo": "focus", "estado": "running", "transcurrido_ms": 300_000, "duracion_ms": 1_500_000, "ciclo": 2, "ciclos": 4`
	for _, c := range []struct{ que, estado, quiero string }{
		{"foco", base + `}`, "20:00 0.80 1.0 0.2 0.0 0.0"},
		{"descanso", base + `, "modo": "short_break", "duracion_ms": 600_000}`, "05:00 0.50 1.0 1.0 0.0 0.0"},
		{"acabado", base + `, "estado": "paused", "transcurrido_ms": 1_500_000}`, "00:00 0.00 1.0 1.0 0.0 0.0"},
		{"sin límite", base + `, "duracion_ms": 86_400_000}`, "05:00 1.00 1.0 0.0 0.0 0.0"},
		{"Focus Timer cerrado", base + `, "ciclo": 0, "ciclos": 0}`, "20:00 0.80 "},
		{"parado", `{"estado": "stopped", "hechas": 1, "etapas": 4, "proxima_ms": 1_500_000}`, "25:00 1.00 1.0 0.0 0.0 0.0"},
		{"parado y cerrado", `{"estado": "stopped", "hechas": 0, "etapas": 0, "proxima_ms": 0}`, "--:-- 0.00 "},
	} {
		fuente, err := os.ReadFile("textos.py")
		if err != nil {
			t.Fatal(err)
		}
		salida, err := exec.Command("python3", "-I", "-c", string(fuente)+`
hora, queda, etapas = esfera(`+c.estado+`)
print(hora, f"{queda:.2f}", *(f"{x:.1f}" for x in etapas))
`).CombinedOutput()
		if err != nil {
			t.Fatalf("%s: %v\n%s", c.que, err, salida)
		}
		if hay := strings.TrimSpace(string(salida)); hay != strings.TrimSpace(c.quiero) {
			t.Errorf("%s: %q, se esperaba %q", c.que, hay, c.quiero)
		}
	}
}
