package focustimer

import (
	"fmt"
	"slices"
	"strings"
	"sync"
	"testing"
	"time"

	"github.com/godbus/dbus/v5"
)

const (
	segundo = int64(1_000_000) // Focus Timer cuenta en microsegundos
	minuto  = 60 * segundo
)

var duraciones = map[string]int64{
	"stopped": 0, "pomodoro": 25 * minuto, "short-break": 5 * minuto, "long-break": 15 * minuto,
}

// falso imita la interfaz Timer de Focus Timer 1.1.7: mismas propiedades, mismas
// unidades y las mismas señales en el mismo orden (observadas en la app real).
type falso struct {
	t    *testing.T
	conn *dbus.Conn

	mu       sync.Mutex
	f        foto
	emitido  foto
	llamadas []string // las que llegan por D-Bus y cambian algo
}

func fotoParada() foto {
	return foto{estadoFT: "stopped", inicio: -1, pausa: -1, fin: -1}
}

func abrirFalso(t *testing.T, inicial foto) *falso {
	t.Helper()
	conn, err := dbus.ConnectSessionBus()
	if err != nil {
		t.Fatal(err)
	}
	a := &falso{t: t, conn: conn, f: inicial, emitido: inicial}
	t.Cleanup(a.cerrar)
	// Como la app real, coge el nombre un poco antes de publicar Timer.
	if r, err := conn.RequestName(nombre, dbus.NameFlagDoNotQueue); err != nil || r != dbus.RequestNameReplyPrimaryOwner {
		t.Fatalf("RequestName: %v %v", r, err)
	}
	time.Sleep(20 * time.Millisecond)
	if err := conn.Export(metodos{a}, ruta, interfaz); err != nil {
		t.Fatal(err)
	}
	if err := conn.Export(sesionFalsa{a}, ruta, interfazSesion); err != nil {
		t.Fatal(err)
	}
	if err := conn.Export(propsFalsas{a}, ruta, propiedades); err != nil {
		t.Fatal(err)
	}
	return a
}

func (a *falso) cerrar() { a.conn.Close() }

func (a *falso) foto() foto {
	a.mu.Lock()
	defer a.mu.Unlock()
	return a.f
}

func (a *falso) anotadas() []string {
	a.mu.Lock()
	defer a.mu.Unlock()
	return slices.Clone(a.llamadas)
}

func micros() int64 { return time.Now().UnixMicro() }

// emitir manda en un PropertiesChanged lo que ha cambiado, si hay algo.
func (a *falso) emitir() {
	antes, ahora := variantes(a.emitido), variantes(a.f)
	for k, v := range ahora {
		if antes[k] == v {
			delete(ahora, k)
		}
	}
	a.emitido = a.f
	if len(ahora) > 0 {
		a.conn.Emit(ruta, propiedades+".PropertiesChanged", interfaz, ahora, []string{})
	}
}

func (a *falso) cambiado() {
	a.emitir()
	a.conn.Emit(ruta, interfaz+".Changed")
}

func variantes(f foto) map[string]dbus.Variant {
	return map[string]dbus.Variant{
		"State": dbus.MakeVariant(f.estadoFT), "Duration": dbus.MakeVariant(f.duracion),
		"Offset": dbus.MakeVariant(f.desfase), "StartedTime": dbus.MakeVariant(f.inicio),
		"PausedTime": dbus.MakeVariant(f.pausa), "FinishedTime": dbus.MakeVariant(f.fin),
	}
}

// entrar empieza una fase: State sale en su propia señal, antes que el resto.
func (a *falso) entrar(estado string, inicio int64) {
	a.f.estadoFT = estado
	a.emitir()
	a.f = foto{estadoFT: estado, duracion: duraciones[estado], inicio: inicio, pausa: -1, fin: -1}
	a.cambiado()
}

func (a *falso) siguiente() string {
	if a.f.estadoFT == "pomodoro" {
		return "short-break"
	}
	return "pomodoro"
}

func redondear(us int64) int64 { return (us + segundo/2) / segundo * segundo }

// --- Lo que hace el usuario en la app ---

func (a *falso) empezar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	if a.f.estadoFT == "stopped" {
		a.entrar("pomodoro", micros())
	} else if a.f.inicio == -1 {
		a.f.inicio = micros()
		a.cambiado()
	}
}

func (a *falso) pausar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	if a.f.inicio == -1 || a.f.pausa != -1 || a.f.fin != -1 {
		return
	}
	a.f.pausa = a.f.inicio + a.f.desfase + redondear(a.f.transcurrido(micros()))
	a.cambiado()
}

func (a *falso) reanudar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	if a.f.pausa == -1 {
		return
	}
	a.f.desfase += micros() - a.f.pausa
	a.f.pausa = -1
	a.cambiado()
}

func (a *falso) parar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	if a.f.estadoFT != "stopped" {
		a.entrar("stopped", -1)
	}
}

func (a *falso) saltar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	a.entrar(a.siguiente(), micros())
}

// --- Lo que hace la app sola ---

func (a *falso) terminar() {
	a.f.fin = micros()
	a.cambiado()
}

// acabarFase termina la fase y pasa a la siguiente sin intervención.
func (a *falso) acabarFase() {
	a.mu.Lock()
	defer a.mu.Unlock()
	a.terminar()
	a.entrar(a.siguiente(), a.f.fin)
}

// acabarFaseYEsperar termina la fase y deja la siguiente sin empezar hasta
// notar actividad (lo que hace tras un descanso).
func (a *falso) acabarFaseYEsperar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	a.terminar()
	a.entrar(a.siguiente(), -1)
}

// acabarSinConfirmar termina la fase y se queda a la espera del usuario.
func (a *falso) acabarSinConfirmar() {
	a.mu.Lock()
	defer a.mu.Unlock()
	a.terminar()
}

func (a *falso) tick() { a.conn.Emit(ruta, interfaz+".Tick", micros()) }

// --- D-Bus ---

type metodos struct{ a *falso }

func (m metodos) anotar(formato string, args ...any) {
	m.a.mu.Lock()
	defer m.a.mu.Unlock()
	m.a.llamadas = append(m.a.llamadas, fmt.Sprintf(formato, args...))
}

func (m metodos) Start() *dbus.Error  { m.anotar("Start"); m.a.empezar(); return nil }
func (m metodos) Stop() *dbus.Error   { m.anotar("Stop"); m.a.parar(); return nil }
func (m metodos) Pause() *dbus.Error  { m.anotar("Pause"); m.a.pausar(); return nil }
func (m metodos) Resume() *dbus.Error { m.anotar("Resume"); m.a.reanudar(); return nil }

func (m metodos) Skip() *dbus.Error { m.anotar("Skip"); m.a.saltar(); return nil }

type sesionFalsa struct{ a *falso }

// Advance confirma la fase siguiente; Start, con una fase acabada, no hace nada.
func (s sesionFalsa) Advance() *dbus.Error {
	metodos{s.a}.anotar("Advance")
	s.a.saltar()
	return nil
}

func (s sesionFalsa) ListCycles() ([]map[string]dbus.Variant, *dbus.Error) {
	return []map[string]dbus.Variant{
		cicloFalso("uncompleted", 0), cicloFalso("completed", 1), cicloFalso("in-progress", 1),
		cicloFalso("scheduled", 1), cicloFalso("scheduled", 1),
	}, nil
}

// GetNextTimeBlock es la fase que viene, con su principio y su final en µs.
func (s sesionFalsa) GetNextTimeBlock() (map[string]dbus.Variant, *dbus.Error) {
	return map[string]dbus.Variant{"state": dbus.MakeVariant("pomodoro"),
		"start_time": dbus.MakeVariant(int64(1000)), "end_time": dbus.MakeVariant(int64(1500_000_000 + 1000))}, nil
}

func cicloFalso(estado string, peso float64) map[string]dbus.Variant {
	return map[string]dbus.Variant{"status": dbus.MakeVariant(estado), "weight": dbus.MakeVariant(peso)}
}

func (m metodos) GetElapsed(ts int64) (int64, *dbus.Error) {
	if ts == -1 {
		ts = micros()
	}
	return m.a.foto().transcurrido(ts), nil
}

func (m metodos) Rewind(intervalo int64) *dbus.Error {
	m.anotar("Rewind")
	a := m.a
	a.mu.Lock()
	defer a.mu.Unlock()
	if a.f.inicio == -1 || intervalo == 0 {
		return nil
	}
	ahora := micros()
	nuevo := redondear(max(a.f.transcurrido(ahora)-intervalo, 0))
	if a.f.pausa != -1 {
		ahora = a.f.pausa
	}
	a.f.fin = -1
	a.f.desfase = ahora - a.f.inicio - nuevo
	a.cambiado()
	return nil
}

type propsFalsas struct{ a *falso }

func (p propsFalsas) GetAll(string) (map[string]dbus.Variant, *dbus.Error) {
	return variantes(p.a.foto()), nil
}

func (p propsFalsas) Set(_, propiedad string, valor dbus.Variant) *dbus.Error {
	a := p.a
	metodos{a}.anotar("%s=%v", propiedad, valor.Value())
	a.mu.Lock()
	defer a.mu.Unlock()
	switch propiedad {
	case "Duration":
		if d := valor.Value().(int64); a.f.estadoFT != "stopped" && d != a.f.duracion {
			a.f.duracion = d
			a.cambiado()
		}
	case "State":
		estado := valor.Value().(string)
		descanso := func(s string) bool { return strings.HasSuffix(s, "break") }
		if estado == a.f.estadoFT || (descanso(estado) && descanso(a.f.estadoFT)) {
			// La app no empieza de nuevo: alarga la fase y la reanuda.
			ahora := micros()
			a.f.estadoFT = estado
			a.f.duracion = a.f.transcurrido(ahora) + duraciones[estado]
			if a.f.pausa != -1 {
				a.f.desfase += ahora - a.f.pausa
				a.f.pausa = -1
			}
			a.f.fin = -1
			a.cambiado()
			return nil
		}
		a.entrar(estado, micros())
	}
	return nil
}
