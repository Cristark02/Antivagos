package sincro

import (
	"testing"
	"time"
)

const clave = "K7QX-2M9P"

type equipo struct {
	*Nodo
	puerto  *Puerto
	cambios []Estado
}

type mundo struct {
	t     *testing.T
	bus   *Bus
	ahora time.Time
	todos []*equipo
}

func nuevoMundo(t *testing.T) *mundo {
	return &mundo{t: t, bus: &Bus{}, ahora: time.Date(2026, 1, 1, 12, 0, 0, 0, time.UTC)}
}

// equipo conecta un nodo cuyo reloj va adelantado en desfase.
func (w *mundo) equipo(id string, desfase time.Duration) *equipo {
	e := &equipo{puerto: w.bus.Conectar()}
	e.Nodo = NuevoNodo(id, clave, e.puerto,
		func() time.Time { return w.ahora.Add(desfase) },
		func(s Estado) { e.cambios = append(e.cambios, s) })
	e.puerto.Oir(e.Recibir)
	w.todos = append(w.todos, e)
	return e
}

// pasa adelanta el tiempo en pasos de 50 ms, con sus Tick y entregas.
func (w *mundo) pasa(d time.Duration) {
	w.bus.Entregar()
	for ; d > 0; d -= 50 * time.Millisecond {
		w.ahora = w.ahora.Add(50 * time.Millisecond)
		for _, e := range w.todos {
			e.Tick()
		}
		w.bus.Entregar()
	}
}

// enviados cuenta los mensajes de un tipo que ha mandado un equipo.
func (w *mundo) enviados(e *equipo, tipo string) (n int) {
	for _, s := range w.bus.Enviados {
		m, err := Abrir(s.Datos, clave)
		if err != nil {
			w.t.Fatalf("enviado no válido %s: %v", s.Datos, err)
		}
		if s.Origen == e.puerto && m.Type == tipo {
			n++
		}
	}
	return n
}

func (w *mundo) igual(e *equipo, quiero Estado) {
	w.t.Helper()
	if got := e.Estado(); got != quiero {
		w.t.Fatalf("estado = %+v, se esperaba %+v", got, quiero)
	}
}

func foco(status string, elapsed time.Duration) Estado {
	return Estado{Mode: Focus, Status: status, Elapsed: elapsed, Duration: 25 * time.Minute}
}

func descanso(status string, elapsed time.Duration) Estado {
	return Estado{Mode: ShortBreak, Status: status, Elapsed: elapsed, Duration: 5 * time.Minute}
}

func TestGanaElRevMayorYEmpataElDevice(t *testing.T) {
	estado := func(rev int64, device, status string) []byte {
		return Mensaje{Type: TipoState, Rev: num(rev), Device: device, Mode: Focus,
			Status: status, ElapsedMs: num(0), DurationMs: num(1500000)}.Firmar(clave)
	}
	w := nuevoMundo(t)
	n := w.equipo("n", 0)

	n.Recibir(estado(5, "b", Running))
	for _, c := range []struct {
		nombre string
		datos  []byte
		quiero string
	}{
		{"repetido", estado(5, "b", Running), Running},
		{"rev antiguo", estado(4, "z", Paused), Running},
		{"mismo rev, device menor", estado(5, "a", Paused), Running},
		{"mismo rev, device mayor", estado(5, "c", Paused), Paused},
		{"rev mayor, device menor", estado(6, "a", Stopped), Stopped},
		{"MAC incorrecto", []byte(`{"type":"state","rev":9,"mac":"00"}`), Stopped},
	} {
		n.Recibir(c.datos)
		if got := n.Estado().Status; got != c.quiero {
			t.Fatalf("%s: status = %s, se esperaba %s", c.nombre, got, c.quiero)
		}
	}
	if len(n.cambios) != 3 {
		t.Fatalf("cambios avisados = %d, se esperaban 3", len(n.cambios))
	}
}

func TestCambiosSimultaneosConvergen(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 0))
	b.Cambio(descanso(Paused, 0))
	w.pasa(time.Second)
	w.igual(a, descanso(Paused, 0))
	w.igual(b, descanso(Paused, 0))
}

func TestUnCambioLlegaConElMismoTiempoAunqueElRelojNoCoincida(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", time.Hour)
	a.Cambio(foco(Running, 10*time.Minute))
	w.pasa(3 * time.Second)
	w.igual(a, foco(Running, 10*time.Minute+3*time.Second))
	w.igual(b, a.Estado())
	if n := w.enviados(a, TipoState); n != 3 {
		t.Fatalf("envíos del cambio = %d, se esperaban 3", n)
	}
}

func TestMientrasCorreRepiteCada5sSoloElAutor(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 0))
	w.pasa(11 * time.Second)
	if n := w.enviados(a, TipoState); n != 5 {
		t.Fatalf("envíos de a = %d, se esperaban 3 + 2 repeticiones", n)
	}
	if n := w.enviados(b, TipoState); n != 0 {
		t.Fatalf("envíos de b = %d", n)
	}
	a.Cambio(foco(Paused, 11*time.Second))
	w.pasa(11 * time.Second)
	if n := w.enviados(a, TipoState); n != 8 {
		t.Fatalf("en pausa no se repite: envíos = %d, se esperaban 8", n)
	}
}

func TestAplicarUnCambioRemotoNoProvocaOtroEnvio(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	// La app de b vuelve a contar lo que se le manda aplicar.
	b.alCambiar = func(s Estado) {
		s.Elapsed += 300 * time.Millisecond
		b.Cambio(s)
	}
	a.Cambio(foco(Running, 0))
	w.pasa(time.Second)
	if n := w.enviados(b, TipoState); n != 0 {
		t.Fatalf("b reenvió %d veces", n)
	}
	if n := w.enviados(a, TipoAck); n != 0 {
		t.Fatalf("a confirmó su propio eco %d veces", n)
	}
}

func TestUnCambioDeFaseNoSeEnviaYLaRepeticionCorrige(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 25*time.Minute-6*time.Second))
	w.pasa(4500 * time.Millisecond)

	// b cambia de fase 1,5 s antes que a, con una repetición (a los 5,2 s) por
	// medio: no lo devuelve atrás.
	b.Local(descanso(Running, 0))
	antes, repetidos := len(b.cambios), w.enviados(a, TipoState)
	w.pasa(1500 * time.Millisecond)
	a.Local(descanso(Running, 0))
	if w.enviados(a, TipoState) != repetidos+1 {
		t.Fatal("la prueba necesita una repetición en este tramo")
	}
	if len(b.cambios) != antes {
		t.Fatalf("se corrigió una diferencia menor de 2 s: %+v", b.cambios[antes:])
	}
	if n := w.enviados(b, TipoState); n != 0 {
		t.Fatalf("el cambio de fase se envió %d veces", n)
	}

	// Una deriva de más de 2 s sí se corrige.
	b.Local(descanso(Running, time.Minute))
	w.pasa(5 * time.Second)
	w.igual(b, a.Estado())
}

func TestElQueLlegaTardeSePoneAlDia(t *testing.T) {
	w := nuevoMundo(t)
	a := w.equipo("a", 0)
	a.Cambio(foco(Paused, time.Minute))
	w.pasa(time.Minute)

	b := w.equipo("b", -time.Hour)
	b.Local(foco(Stopped, 0))
	b.Hola()
	w.pasa(time.Second)
	w.igual(b, foco(Paused, time.Minute))
	if n := w.enviados(b, TipoHello); n != 1 {
		t.Fatalf("hello = %d", n)
	}
}

func TestElAutorReiniciadoRecuperaSuCambio(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 0))
	w.pasa(time.Second)
	a.puerto.Oir(nil)

	a2 := w.equipo("a", 0)
	a2.Hola()
	w.pasa(time.Second)
	w.igual(a2, b.Estado())
	a2.Cambio(foco(Paused, 2*time.Second))
	w.pasa(time.Second)
	w.igual(b, foco(Paused, 2*time.Second))
}

func TestSinNadaQueContarNoRespondeAlHello(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Local(foco(Stopped, 0))
	b.Hola()
	w.pasa(time.Second)
	if n := w.enviados(a, TipoState); n != 0 {
		t.Fatalf("envíos = %d", n)
	}
}

func TestSinAckEn2sNoHayPar(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 0))
	w.pasa(3 * time.Second)
	if !a.PeerVisto() {
		t.Fatal("con ack, peer_seen debería ser true")
	}

	b.puerto.Oir(nil)
	a.Cambio(foco(Paused, 3*time.Second))
	w.pasa(1900 * time.Millisecond)
	if !a.PeerVisto() {
		t.Fatal("antes de 2 s aún no se sabe")
	}
	w.pasa(100 * time.Millisecond)
	if a.PeerVisto() {
		t.Fatal("pasados 2 s sin ack, peer_seen debería ser false")
	}

	b.puerto.Oir(b.Recibir)
	b.Hola()
	w.pasa(time.Second)
	if !a.PeerVisto() {
		t.Fatal("al reaparecer, peer_seen debería ser true")
	}
}

// Pausar sin red y volver a ella: en pausa no se repite, así que lo tiene que
// volver a enviar el saludo.
func TestAlVolverLaRedLlegaElCambioSinConfirmar(t *testing.T) {
	w := nuevoMundo(t)
	a, b := w.equipo("a", 0), w.equipo("b", 0)
	a.Cambio(foco(Running, 0))
	w.pasa(time.Second)

	b.puerto.Oir(nil)
	a.Cambio(foco(Paused, time.Second))
	w.pasa(time.Minute)
	b.puerto.Oir(b.Recibir)
	a.Hola()
	w.pasa(time.Second)
	w.igual(b, foco(Paused, time.Second))
	if _, si := a.SinRespuesta(); si {
		t.Fatal("sigue sin respuesta tras el ack")
	}

	// Ya confirmado, saludar no lo repite.
	antes := w.enviados(a, TipoState)
	a.Hola()
	w.pasa(time.Second)
	if n := w.enviados(a, TipoState); n != antes {
		t.Fatalf("%d envíos de más", n-antes)
	}
}
