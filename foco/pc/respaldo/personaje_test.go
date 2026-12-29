package respaldo

import (
	"encoding/json"
	"fmt"
	"os"
	"strings"
	"testing"
)

// La misma cara que en el móvil: PersonajeTest.kt lee el mismo fichero.
func TestElPersonajePoneLaMismaCaraQueEnElMovil(t *testing.T) {
	datos, err := os.ReadFile("../../vectors/caras.json")
	if err != nil {
		t.Fatal(err)
	}
	var c struct {
		Casos []struct{ Modo, Estado, Cara string }
	}
	if err := json.Unmarshal(datos, &c); err != nil || len(c.Casos) < 7 {
		t.Fatalf("%d casos: %v", len(c.Casos), err)
	}
	for _, caso := range c.Casos {
		salida := conTextos(t, fmt.Sprintf("\nprint(cara({\"modo\": %q, \"estado\": %q}))", caso.Modo, caso.Estado))
		if strings.TrimSpace(salida) != caso.Cara {
			t.Errorf("%s %s: %q, se esperaba %q", caso.Modo, caso.Estado, salida, caso.Cara)
		}
	}
}
