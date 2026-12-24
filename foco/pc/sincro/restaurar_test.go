package sincro

import (
	"testing"
	"time"
)

func TestTrasRestaurarUnCambioSigueLaCuenta(t *testing.T) {
	w := nuevoMundo(t)
	pc, movil := w.equipo("pc", 0), w.equipo("movil", 0)
	movil.Restaurar(7)
	pc.Restaurar(7)
	pc.Cambio(foco(Running, 0))
	w.pasa(time.Second)
	if pc.Rev() != 8 || movil.Rev() != 8 {
		t.Fatalf("rev = %d y %d", pc.Rev(), movil.Rev())
	}
	w.igual(movil, foco(Running, time.Second))
}

// Recién arrancado solo tiene el número, no el estado: no debe contarlo.
func TestTrasRestaurarAceptaElEstadoDelOtroYNoInventaUno(t *testing.T) {
	w := nuevoMundo(t)
	pc := w.equipo("pc", 0)
	pc.Restaurar(7)
	movil := w.equipo("movil", 0)
	movil.Hola()
	w.pasa(time.Second)
	if n := w.enviados(pc, TipoState); n != 0 {
		t.Fatalf("ha enviado %d estados", n)
	}
	estado := func(rev int64, status string) []byte {
		return Mensaje{Type: TipoState, Rev: num(rev), Device: "movil", Mode: Focus,
			Status: status, ElapsedMs: num(0), DurationMs: num(1500000)}.Firmar(clave)
	}
	pc.Recibir(estado(6, Running))
	if len(pc.cambios) != 0 {
		t.Fatal("aplica uno antiguo")
	}
	pc.Recibir(estado(7, Paused))
	if len(pc.cambios) != 1 || pc.Estado() != foco(Paused, 0) {
		t.Fatalf("no recupera el estado: %+v", pc.Estado())
	}
}
