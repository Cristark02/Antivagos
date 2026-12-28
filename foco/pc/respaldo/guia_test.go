package respaldo

import (
	"encoding/json"
	"math"
	"os"
	"os/exec"
	"strings"
	"testing"
)

// conTextos ejecuta un trozo de Python detrás de textos.py.
func conTextos(t *testing.T, guion string) string {
	t.Helper()
	fuente, err := os.ReadFile("textos.py")
	if err != nil {
		t.Fatal(err)
	}
	salida, err := exec.Command("python3", "-I", "-c", string(fuente)+guion).CombinedOutput()
	if err != nil {
		t.Fatalf("%v\n%s", err, salida)
	}
	return string(salida)
}

type casosGuia struct {
	Pantallas  []struct{ ID, Titulo, Texto string }
	Fotogramas []struct {
		ID     string
		T      float64
		Trazos [][]any
	}
}

func leerGuia(t *testing.T) (c casosGuia) {
	t.Helper()
	datos, err := os.ReadFile("../../vectors/guia.json")
	if err == nil {
		err = json.Unmarshal(datos, &c)
	}
	if err != nil {
		t.Fatal(err)
	}
	return c
}

// Los mismos textos que el móvil: los dos se comparan con el mismo fichero.
func TestLaGuiaDiceLoMismoQueElMovil(t *testing.T) {
	var hay map[string][2]string
	if err := json.Unmarshal([]byte(conTextos(t, "\nimport json\nprint(json.dumps(GUIA))")), &hay); err != nil {
		t.Fatal(err)
	}
	quiero := leerGuia(t).Pantallas
	if len(hay) != 5 || len(quiero) != 5 {
		t.Fatalf("%d textos en la ventana y %d en el fichero común; son 5", len(hay), len(quiero))
	}
	for _, p := range quiero {
		if hay[p.ID] != [2]string{p.Titulo, p.Texto} {
			t.Errorf("%s: %q, se esperaba %q", p.ID, hay[p.ID], p)
		}
	}
}

func TestLaGuiaSabeSiEstaEmparejado(t *testing.T) {
	for _, c := range []struct{ estado, quiero, nunca string }{
		{`{"movil": "conectado", "bloqueo": "no"}`, "Ya están emparejados", "Emparejar móvil"},
		{`{"movil": "ausente", "bloqueo": "no"}`, "Ya están emparejados", "Emparejar móvil"},
		{`{"movil": "nunca", "bloqueo": "no"}`, "Emparejar móvil", "Ya están emparejados"},
		// No se sabe: a quien ya lo hizo hay que decirle que no lo repita
		{`{"movil": "no_contesta", "bloqueo": "no"}`, "Si ya lo hiciste", "Ya están emparejados"},
		{`None`, "Empareja una sola vez", "Ya están emparejados"},
		{`{"movil": "conectado", "bloqueo": "por_activar"}`, "Activar", "Emparejar móvil"},
		{`{"movil": "conectado", "bloqueo": "no"}`, "Qué se bloquea", "Activar"},
	} {
		salida := conTextos(t, "\nhojas = guia("+c.estado+")\nassert len(hojas) == 4, hojas\nfor h in hojas: print('|'.join(h))")
		if !strings.Contains(salida, c.quiero) || strings.Contains(salida, c.nunca) {
			t.Errorf("%s: se esperaba %q y no %q en:\n%s", c.estado, c.quiero, c.nunca, salida)
		}
	}
}

// Los dibujos son los mismos que en el móvil.
func TestLosDibujosDeLaGuia(t *testing.T) {
	fotogramas := leerGuia(t).Fotogramas
	if len(fotogramas) < 12 {
		t.Fatalf("solo %d fotogramas", len(fotogramas))
	}
	for _, f := range fotogramas {
		id, _ := json.Marshal([]any{f.ID, f.T})
		var hay [][]any
		if err := json.Unmarshal([]byte(conTextos(t, "\nimport json\nprint(json.dumps(escena(*"+string(id)+")))")), &hay); err != nil {
			t.Fatal(err)
		}
		if len(hay) != len(f.Trazos) {
			t.Fatalf("%s: %d trazos, se esperaban %d", id, len(hay), len(f.Trazos))
		}
		for i, trazo := range f.Trazos {
			for j, quiero := range trazo {
				n, esNumero := quiero.(float64)
				m, _ := hay[i][j].(float64)
				if esNumero && math.Abs(n-m) > 0.01 || !esNumero && quiero != hay[i][j] {
					t.Errorf("%s: %v, se esperaba %v", id, hay[i], trazo)
					break
				}
			}
		}
	}
}
