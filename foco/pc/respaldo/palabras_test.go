package respaldo

import (
	"encoding/json"
	"os"
	"strings"
	"testing"
)

// Las mismas palabras que el móvil: PalabrasTest compara las suyas con el mismo fichero.
func TestLasPalabrasSonLasComunes(t *testing.T) {
	datos, err := os.ReadFile("../../vectors/palabras.json")
	if err != nil {
		t.Fatal(err)
	}
	var quiero map[string]string
	if err := json.Unmarshal(datos, &quiero); err != nil {
		t.Fatal(err)
	}
	var hay map[string]string
	if err := json.Unmarshal([]byte(conTextos(t, `
import json
def e(estado, lleva=60000, dura=1500000):
    return {"modo": "focus", "estado": estado, "transcurrido_ms": lleva, "duracion_ms": dura}
print(json.dumps({"foco": FASES["focus"], "descanso_corto": FASES["short_break"], "descanso_largo": FASES["long_break"],
    "empezar": botones(e("stopped"), True)[1], "pausar": botones(e("running"), True)[1], "seguir": botones(e("paused"), True)[1],
    "sin_limite": cabecera(e("running", dura=SIN_LIMITE))[0]}))`)), &hay); err != nil {
		t.Fatal(err)
	}
	for clave, palabra := range quiero {
		if clave == "saltar" || clave == "parar" { // sus botones no cambian de texto
			if !strings.Contains(principal, `"`+palabra+`", "`+clave+`"`) {
				t.Errorf("no hay botón %q", palabra)
			}
		} else if hay[clave] != palabra {
			t.Errorf("%s: la ventana dice %q y el móvil %q", clave, hay[clave], palabra)
		}
	}
}
