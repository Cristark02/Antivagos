package focustimer

import (
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

func (b *banco) ordena(accion string) {
	b.t.Helper()
	if err := b.puente.Ordenar(accion); err != nil {
		b.t.Fatalf("%s: %v", accion, err)
	}
}

// pausada y acabada son fases a medias, listas para abrirFalso.
func pausada(estado string) foto {
	f := corriendo(estado, 2*minuto)
	f.pausa = f.inicio + minuto
	return f
}

func acabada(estado string) foto {
	f := corriendo(estado, duraciones[estado]+minuto)
	f.fin = f.inicio + f.duracion
	return f
}

func sinEmpezar(estado string) foto {
	f := corriendo(estado, 0)
	f.inicio = -1
	return f
}

// Lo que se pulsa en Foco llama a lo que toca en Focus Timer, y sale por la red una sola vez.
func TestCadaBotonHaceSuLlamadaYEnviaUnaVez(t *testing.T) {
	casos := []struct {
		que     string
		inicial foto
		accion  string
		llamada string
		modo    string
		status  string
	}{
		{"parado, empezar", fotoParada(), Empezar, "Start", sincro.Focus, sincro.Running},
		{"foco, pausar", corriendo("pomodoro", minuto), Pausar, "Pause", sincro.Focus, sincro.Paused},
		{"foco, saltar", corriendo("pomodoro", minuto), Saltar, "Skip", sincro.ShortBreak, sincro.Running},
		{"foco, parar", corriendo("pomodoro", minuto), Parar, "Stop", sincro.Focus, sincro.Stopped},
		{"pausa, seguir", pausada("pomodoro"), Seguir, "Resume", sincro.Focus, sincro.Running},
		{"pausa, saltar", pausada("pomodoro"), Saltar, "Skip", sincro.ShortBreak, sincro.Running},
		{"pausa, parar", pausada("pomodoro"), Parar, "Stop", sincro.Focus, sincro.Stopped},
		{"descanso, saltar", corriendo("short-break", minuto), Saltar, "Skip", sincro.Focus, sincro.Running},
		{"descanso acabado, seguir", acabada("short-break"), Seguir, "Advance", sincro.Focus, sincro.Running},
		{"foco sin empezar, seguir", sinEmpezar("pomodoro"), Seguir, "Start", sincro.Focus, sincro.Running},
	}
	for _, c := range casos {
		t.Run(c.que, func(t *testing.T) {
			app := abrirFalso(t, c.inicial)
			b := nuevoBanco(t)
			inicial := c.inicial.estado(time.Now())
			b.espera(inicial.Mode, inicial.Status)
			b.ordena(c.accion)
			b.espera(c.modo, c.status)
			calma()
			if l := app.anotadas(); !slices.Equal(l, []string{c.llamada}) {
				t.Errorf("llamadas: %v, se esperaba %s", l, c.llamada)
			}
			if e := b.red.cambios(); len(e) != 1 || e[0].Status != c.status || e[0].Mode != c.modo {
				t.Errorf("enviado: %+v", e)
			}
		})
	}
}

func TestQueSePuedeHacerEnCadaEstado(t *testing.T) {
	for estado, quiero := range map[string]string{
		sincro.Stopped: "empezar", sincro.Running: "pausar saltar parar", sincro.Paused: "seguir saltar parar",
	} {
		if hay := strings.Join(Acciones(estado), " "); hay != quiero {
			t.Errorf("%s: %s, se esperaba %s", estado, hay, quiero)
		}
	}
	b := nuevoBanco(t)
	calma()
	if b.puente.Ordenar("borrar") == nil {
		t.Error("acepta una acción que no existe")
	}
}

func TestElCiclo(t *testing.T) {
	conn, err := dbus.ConnectSessionBus()
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close()
	if n, de := Ciclo(conn); n != 0 || de != 0 {
		t.Errorf("cerrado: %d de %d", n, de)
	}
	abrirFalso(t, corriendo("pomodoro", 0))
	// Los que se saltaron no cuentan, como en Focus Timer
	if n, de := Ciclo(conn); n != 2 || de != 4 {
		t.Errorf("%d de %d, se esperaba 2 de 4", n, de)
	}
}

func TestContarCiclos(t *testing.T) {
	c := cicloFalso
	for _, caso := range []struct {
		ciclos []map[string]dbus.Variant
		n, de  int
	}{
		{nil, 0, 0},
		{[]map[string]dbus.Variant{c("scheduled", 1), c("scheduled", 1)}, 0, 0}, // sin empezar
		{[]map[string]dbus.Variant{c("in-progress", 1), c("scheduled", 1)}, 1, 2},
		// Se ha saltado el primer foco y se está en su descanso: queda otro en su lugar
		{[]map[string]dbus.Variant{c("in-progress", 0), c("scheduled", 1), c("scheduled", 1)}, 1, 2},
		{[]map[string]dbus.Variant{c("completed", 1), c("in-progress", 0)}, 1, 1},
	} {
		if n, de := contarCiclos(caso.ciclos); n != caso.n || de != caso.de {
			t.Errorf("%v: %d de %d", caso.ciclos, n, de)
		}
	}
}

// Parado, la ventana enseña cuánto durará el foco siguiente y cuántas etapas van.
func TestLoQueViene(t *testing.T) {
	conn, err := dbus.ConnectSessionBus()
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close()
	if s := Siguiente(conn); s != (Plan{}) {
		t.Errorf("cerrado: %+v", s)
	}
	abrirFalso(t, fotoParada())
	if s := Siguiente(conn); s != (Plan{Hechas: 2, Etapas: 4, Dura: 25 * time.Minute}) {
		t.Errorf("%+v", s)
	}
}

// Cerrado, lo que viene se lee de sus ajustes. Solo guarda lo que se ha cambiado.
func TestLoQueVieneEstandoCerrado(t *testing.T) {
	const grupo = "[io/github/focustimerhq/FocusTimer]\n"
	for _, c := range []struct {
		ajustes string
		quiero  Plan
	}{
		{grupo + "pomodoro-duration=1500\n", Plan{Etapas: 4, Dura: 25 * time.Minute}},
		{grupo + "pomodoro-duration=uint32 3000\ncycles=uint32 2\n", Plan{Etapas: 2, Dura: 50 * time.Minute}},
		{grupo + "cycles=6\n", Plan{Etapas: 6, Dura: 25 * time.Minute}},
		{"[otro]\npomodoro-duration=60\n" + grupo, Plan{Etapas: 4, Dura: 25 * time.Minute}},
		{grupo + "pomodoro-duration=roto\ncycles=-3\n", Plan{Etapas: 4, Dura: 25 * time.Minute}},
	} {
		fichero := filepath.Join(t.TempDir(), "keyfile")
		os.WriteFile(fichero, []byte(c.ajustes), 0o600)
		if hay := Guardado(fichero); hay != c.quiero {
			t.Errorf("%q: %+v", c.ajustes, hay)
		}
	}
	if hay := Guardado(filepath.Join(t.TempDir(), "no-esta")); hay != (Plan{}) {
		t.Errorf("sin fichero: %+v", hay)
	}
}

// --- Focus Timer cerrado, o que se cierra ---

func TestSoloUnaOrdenLoArranca(t *testing.T) {
	b := nuevoBanco(t)
	arranques := 0
	var app *falso
	b.puente.arrancar = func() error {
		arranques++
		app = abrirFalso(t, fotoParada())
		return nil
	}
	b.nodo.Hola()
	b.remoto(3, sincro.Focus, sincro.Running, time.Minute, 25*time.Minute)
	b.remoto(4, sincro.Focus, sincro.Stopped, 0, 0)
	calma()
	if arranques != 0 {
		t.Fatal("se arranca sin que nadie lo pida")
	}
	b.ordena(Empezar)
	b.espera(sincro.Focus, sincro.Running)
	calma()
	if arranques != 1 || !slices.Equal(app.anotadas(), []string{"Start"}) {
		t.Errorf("%d arranques, llamadas %v", arranques, app.anotadas())
	}
	if e := b.red.cambios(); len(e) != 1 || *e[0].Rev != 5 {
		t.Errorf("enviado: %+v", e)
	}
}

func TestSeCierraAMedioFocoYSeRecuperaConUnaOrden(t *testing.T) {
	app := abrirFalso(t, fotoParada())
	b := nuevoBanco(t)
	b.ordena(Empezar)
	b.espera(sincro.Focus, sincro.Running)
	app.cerrar()
	calma()
	if e := b.nodo.Estado(); e.Status != sincro.Running {
		t.Fatalf("al cerrarse se pierde el foco: %+v", e)
	}
	b.puente.arrancar = func() error { app = abrirFalso(t, fotoParada()); return nil }
	b.ordena(Pausar)
	b.espera(sincro.Focus, sincro.Paused)
	calma()
	if f := app.foto(); f.estadoFT != "pomodoro" || f.pausa == -1 {
		t.Errorf("Focus Timer queda en %+v", f)
	}
	if e := b.red.cambios(); len(e) != 2 { // empezar y pausar
		t.Errorf("enviado: %+v", e)
	}
}

func TestSinInstalarLoDice(t *testing.T) {
	b := nuevoBanco(t)
	calma()
	err := b.puente.Ordenar(Empezar) // en este bus no hay nada que arrancar
	if err == nil || !strings.Contains(err.Error(), "no está instalado") {
		t.Fatal(err)
	}
}

// Una orden que ya se dio por perdida no puede salir más tarde por sorpresa.
func TestUnaOrdenCaducadaNoSeHace(t *testing.T) {
	b := nuevoBanco(t)
	b.puente.arrancar = func() error { return nil } // dice que sí, pero no aparece
	b.puente.esperaOrden = 50 * time.Millisecond
	if b.puente.Ordenar(Empezar) == nil {
		t.Fatal("no avisa de que no arranca")
	}
	app := abrirFalso(t, fotoParada())
	time.Sleep(2 * reintento)
	if l := app.anotadas(); len(l) != 0 {
		t.Errorf("llamadas: %v", l)
	}
}
