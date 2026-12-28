package sincro

import (
	"encoding/json"
	"os"
	"testing"
)

func casosBuscar(t *testing.T) (busca, aqui string) {
	t.Helper()
	datos, err := os.ReadFile("../../vectors/find.json")
	if err != nil {
		t.Fatal(err)
	}
	var c struct{ Find, Here string }
	if err := json.Unmarshal(datos, &c); err != nil {
		t.Fatal(err)
	}
	return c.Find, c.Here
}

// Quien aún no tiene el código pregunta sin firmar: solo se le dice que hay un
// ordenador, nada del temporizador ni de quién es.
func TestContestaAQuienLoBuscaSinDecirNadaMas(t *testing.T) {
	busca, aqui := casosBuscar(t)
	bus := &Bus{}
	movil, oido := bus.Conectar(), []string{}
	movil.Oir(func(d []byte) { oido = append(oido, string(d)) })
	cambios := 0
	puerto := bus.Conectar()
	pc := NuevoNodo("pc-1", clave, puerto, Reloj, func(Estado) { cambios++ })
	puerto.Oir(pc.Recibir)

	movil.Enviar([]byte(busca))
	bus.Entregar()

	respuestas := 0
	for _, m := range oido {
		if m == aqui {
			respuestas++
		} else if m != busca {
			t.Errorf("ha dicho de más: %s", m)
		}
	}
	if respuestas != 1 {
		t.Errorf("respuestas = %d, se esperaba 1", respuestas)
	}
	if cambios != 0 || pc.PeerVisto() || pc.Rev() != 0 {
		t.Error("buscarlo no puede cambiar nada en el nodo")
	}
}

func TestSinFirmaSoloValeBuscar(t *testing.T) {
	for _, m := range []string{
		`{"type":"here"}`, `{"type":"hello","device":"x"}`, `{"type":"find","device":"x"}`, `find`, ``,
	} {
		bus := &Bus{}
		puerto := bus.Conectar()
		pc := NuevoNodo("pc-1", clave, puerto, Reloj, func(Estado) {})
		pc.Recibir([]byte(m))
		if len(bus.Enviados) != 0 {
			t.Errorf("ha contestado a %q", m)
		}
	}
}
