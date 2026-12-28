package focustimer

import (
	"context"
	"io"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"slices"
	"sync"
	"testing"
	"time"

	"foco/sincro"
)

const (
	clave    = "prueba"
	enBus    = "FOCO_PRUEBA_BUS_PRIVADO"
	busVacio = `<busconfig><type>session</type><listen>unix:tmpdir=/tmp</listen><auth>EXTERNAL</auth>
<policy context="default"><allow send_destination="*" eavesdrop="true"/><allow eavesdrop="true"/><allow own="*"/></policy></busconfig>`
)

// TestMain repite las pruebas dentro de un bus privado y sin servicios
// activables, para no tocar nunca el Focus Timer del usuario.
func TestMain(m *testing.M) {
	if os.Getenv(enBus) != "" {
		log.SetOutput(io.Discard)
		os.Exit(m.Run())
	}
	os.Exit(func() int {
		dir, err := os.MkdirTemp("", "foco")
		if err != nil {
			log.Fatal(err)
		}
		defer os.RemoveAll(dir)
		conf := filepath.Join(dir, "bus.conf")
		if err := os.WriteFile(conf, []byte(busVacio), 0o600); err != nil {
			log.Fatal(err)
		}
		cmd := exec.Command("dbus-run-session", append([]string{"--config-file=" + conf, "--", os.Args[0]}, os.Args[1:]...)...)
		cmd.Env = append(os.Environ(), enBus+"=1")
		cmd.Stdout, cmd.Stderr = os.Stdout, os.Stderr
		if err := cmd.Run(); err != nil {
			log.Print("dbus-run-session: ", err)
			return 1
		}
		return 0
	}())
}

// red guarda lo que envía el nodo.
type red struct {
	mu     sync.Mutex
	states []sincro.Mensaje
}

func (r *red) Enviar(datos []byte) error {
	m, err := sincro.Abrir(datos, clave)
	if err == nil && m.Type == sincro.TipoState {
		r.mu.Lock()
		defer r.mu.Unlock()
		r.states = append(r.states, m)
	}
	return err
}

// cambios son los estados enviados. Sin llamar a Tick, cada cambio envía uno.
func (r *red) cambios() []sincro.Mensaje {
	r.mu.Lock()
	defer r.mu.Unlock()
	return slices.Clone(r.states)
}

type banco struct {
	t      *testing.T
	red    *red
	nodo   *sincro.Nodo
	puente *Puente
}

func nuevoBanco(t *testing.T) *banco {
	t.Helper()
	conn, err := Conectar()
	if err != nil {
		t.Fatal(err)
	}
	p := NuevoPuente(conn)
	b := &banco{t: t, red: &red{}, puente: p}
	b.nodo = sincro.NuevoNodo("pc", clave, b.red, time.Now, p.Aplicar)
	ctx, parar := context.WithCancel(context.Background())
	fin := make(chan error, 1)
	go func() { fin <- p.Servir(ctx, b.nodo) }()
	t.Cleanup(func() {
		parar()
		if err := <-fin; err != nil {
			t.Errorf("Servir: %v", err)
		}
		conn.Close()
	})
	return b
}

func (b *banco) hasta(que string, cond func() bool) {
	b.t.Helper()
	for limite := time.Now().Add(3 * time.Second); !cond(); time.Sleep(5 * time.Millisecond) {
		if time.Now().After(limite) {
			b.t.Fatalf("no llega: %s (nodo %+v, enviados %d)", que, b.nodo.Estado(), len(b.red.cambios()))
		}
	}
}

func (b *banco) espera(modo, status string) {
	b.t.Helper()
	b.hasta(modo+" "+status, func() bool {
		e := b.nodo.Estado()
		return e.Mode == modo && e.Status == status
	})
}

// calma da tiempo a que llegue cualquier señal de más.
func calma() { time.Sleep(100 * time.Millisecond) }

func (b *banco) remoto(rev int64, modo, status string, elapsed, duration time.Duration) {
	e, d := elapsed.Milliseconds(), duration.Milliseconds()
	b.nodo.Recibir(sincro.Mensaje{Type: sincro.TipoState, Rev: &rev, Device: "zmovil", Mode: modo,
		Status: status, ElapsedMs: &e, DurationMs: &d}.Firmar(clave))
}

func corriendo(estado string, elapsed int64) foto {
	return foto{estadoFT: estado, duracion: duraciones[estado], inicio: micros() - elapsed, pausa: -1, fin: -1}
}

func cerca(a, b, margen time.Duration) bool { return (a - b).Abs() < margen }

func TestTraduceSusEstados(t *testing.T) {
	base := time.UnixMicro(1_798_119_941_815_553)
	hace := func(us int64) int64 { return base.UnixMicro() - us }
	casos := []struct {
		nombre string
		f      foto
		quiero sincro.Estado
	}{
		{"parado", fotoParada(), sincro.Estado{Mode: sincro.Focus, Status: sincro.Stopped}},
		{"corriendo", foto{"pomodoro", 25 * minuto, 0, hace(10 * minuto), -1, -1},
			sincro.Estado{Mode: sincro.Focus, Status: sincro.Running, Elapsed: 10 * time.Minute, Duration: 25 * time.Minute}},
		{"corriendo tras una pausa de 2 min", foto{"short-break", 5 * minuto, 2 * minuto, hace(3 * minuto), -1, -1},
			sincro.Estado{Mode: sincro.ShortBreak, Status: sincro.Running, Elapsed: time.Minute, Duration: 5 * time.Minute}},
		{"adelantado", foto{"pomodoro", 25 * minuto, -10 * minuto, hace(minuto), -1, -1},
			sincro.Estado{Mode: sincro.Focus, Status: sincro.Running, Elapsed: 11 * time.Minute, Duration: 25 * time.Minute}},
		{"en pausa", foto{"long-break", 15 * minuto, 0, hace(9 * minuto), hace(5 * minuto), -1},
			sincro.Estado{Mode: sincro.LongBreak, Status: sincro.Paused, Elapsed: 4 * time.Minute, Duration: 15 * time.Minute}},
		{"descanso uniforme", foto{"break", 5 * minuto, 0, hace(minuto), -1, -1},
			sincro.Estado{Mode: sincro.ShortBreak, Status: sincro.Running, Elapsed: time.Minute, Duration: 5 * time.Minute}},
		{"a la espera de actividad", foto{"pomodoro", 25 * minuto, 0, -1, -1, -1},
			sincro.Estado{Mode: sincro.Focus, Status: sincro.Paused, Duration: 25 * time.Minute}},
		{"acabado sin confirmar", foto{"pomodoro", 25 * minuto, 0, hace(30 * minuto), -1, hace(5 * minuto)},
			sincro.Estado{Mode: sincro.Focus, Status: sincro.Paused, Elapsed: 25 * time.Minute, Duration: 25 * time.Minute}},
	}
	for _, c := range casos {
		if got := c.f.estado(base); got != c.quiero {
			t.Errorf("%s: %+v, se esperaba %+v", c.nombre, got, c.quiero)
		}
	}
}

func TestAlArrancarTomaElEstadoSinEnviarlo(t *testing.T) {
	abrirFalso(t, corriendo("pomodoro", 10*minuto))
	b := nuevoBanco(t)
	b.espera(sincro.Focus, sincro.Running)
	if e := b.nodo.Estado(); !cerca(e.Elapsed, 10*time.Minute, time.Second) || e.Duration != 25*time.Minute {
		t.Fatalf("estado = %+v", e)
	}
	calma()
	if n := len(b.red.cambios()); n != 0 {
		t.Fatalf("%d envíos al arrancar", n)
	}
}

func TestCadaAccionGeneraUnSoloCambio(t *testing.T) {
	a := abrirFalso(t, fotoParada())
	b := nuevoBanco(t)
	calma()
	pasos := []struct {
		nombre       string
		accion       func()
		modo, status string
	}{
		{"empezar", a.empezar, sincro.Focus, sincro.Running},
		{"pausar", a.pausar, sincro.Focus, sincro.Paused},
		{"reanudar", a.reanudar, sincro.Focus, sincro.Running},
		{"saltar", a.saltar, sincro.ShortBreak, sincro.Running},
		{"parar", a.parar, sincro.Focus, sincro.Stopped},
	}
	for i, p := range pasos {
		p.accion()
		b.hasta(p.nombre, func() bool { return len(b.red.cambios()) > i })
		calma()
		c := b.red.cambios()
		if len(c) != i+1 {
			t.Fatalf("%s: %d cambios, se esperaba 1", p.nombre, len(c)-i)
		}
		if m := c[i]; m.Mode != p.modo || m.Status != p.status || *m.Rev != int64(i+1) {
			t.Fatalf("%s: enviado %s %s rev %d", p.nombre, m.Mode, m.Status, *m.Rev)
		}
	}
}

func TestTickNoEnvia(t *testing.T) {
	a := abrirFalso(t, corriendo("pomodoro", minuto))
	b := nuevoBanco(t)
	b.espera(sincro.Focus, sincro.Running)
	for range 20 {
		a.tick()
	}
	calma()
	if n := len(b.red.cambios()); n != 0 {
		t.Fatalf("%d envíos por Tick", n)
	}
}

func TestUnFinDeFaseNoEsUnCambioDelUsuario(t *testing.T) {
	t.Run("continuo", func(t *testing.T) {
		a := abrirFalso(t, corriendo("pomodoro", 25*minuto))
		b := nuevoBanco(t)
		b.espera(sincro.Focus, sincro.Running)
		a.acabarFase()
		b.espera(sincro.ShortBreak, sincro.Running)
		calma()
		if n := len(b.red.cambios()); n != 0 {
			t.Fatalf("%d envíos", n)
		}
	})
	t.Run("a la espera de actividad", func(t *testing.T) {
		a := abrirFalso(t, corriendo("short-break", 5*minuto))
		b := nuevoBanco(t)
		b.espera(sincro.ShortBreak, sincro.Running)
		a.acabarFaseYEsperar()
		b.espera(sincro.Focus, sincro.Paused)
		a.empezar()
		b.espera(sincro.Focus, sincro.Running)
		calma()
		if n := len(b.red.cambios()); n != 0 {
			t.Fatalf("%d envíos", n)
		}
	})
	t.Run("confirmado por el usuario", func(t *testing.T) {
		a := abrirFalso(t, corriendo("pomodoro", 25*minuto))
		b := nuevoBanco(t)
		b.espera(sincro.Focus, sincro.Running)
		a.acabarSinConfirmar()
		b.espera(sincro.Focus, sincro.Paused)
		calma()
		if n := len(b.red.cambios()); n != 0 {
			t.Fatalf("%d envíos antes de confirmar", n)
		}
		a.saltar()
		b.espera(sincro.ShortBreak, sincro.Running)
		calma()
		if n := len(b.red.cambios()); n != 1 {
			t.Fatalf("%d envíos al confirmar, se esperaba 1", n)
		}
	})
}

func TestUnEstadoRemotoSeAplicaYNoRebota(t *testing.T) {
	// Funciones, para que la foto se haga al empezar cada caso.
	enMarcha := func(estado string, elapsed int64) func() foto {
		return func() foto { return corriendo(estado, elapsed) }
	}
	enPausa := func(estado string, elapsed int64) func() foto {
		return func() foto {
			f := corriendo(estado, elapsed+minuto)
			f.pausa = f.inicio + elapsed
			return f
		}
	}
	acabado := func() foto {
		f := corriendo("pomodoro", 26*minuto)
		f.fin = f.inicio + 25*minuto
		return f
	}
	esperando := func() foto { return foto{"pomodoro", 25 * minuto, 0, -1, -1, -1} }

	casos := []struct {
		nombre            string
		inicial           func() foto
		modo, status      string
		elapsed, duration time.Duration
		llamadas          []string
	}{
		{"empezar", fotoParada, sincro.Focus, sincro.Running, 0, 25 * time.Minute,
			[]string{"State=pomodoro"}},
		{"empezar a medias y con otra duración", fotoParada, sincro.Focus, sincro.Running, 12*time.Minute + 300*time.Millisecond, 50 * time.Minute,
			[]string{"State=pomodoro", "Duration=3000000000", "Rewind"}},
		{"acortar no la da por terminada", enMarcha("pomodoro", 20*minuto), sincro.Focus, sincro.Running, 2 * time.Minute, 10 * time.Minute,
			[]string{"Rewind", "Duration=600000000"}},
		{"pausar", enMarcha("pomodoro", 5*minuto), sincro.Focus, sincro.Paused, 5 * time.Minute, 25 * time.Minute,
			[]string{"Pause"}},
		{"empezar en pausa", fotoParada, sincro.LongBreak, sincro.Paused, 3 * time.Minute, 15 * time.Minute,
			[]string{"State=long-break", "Rewind", "Pause"}},
		{"reanudar", enPausa("pomodoro", 5*minuto), sincro.Focus, sincro.Running, 5 * time.Minute, 25 * time.Minute,
			[]string{"Resume"}},
		{"mover en pausa", enPausa("pomodoro", 5*minuto), sincro.Focus, sincro.Paused, 9 * time.Minute, 25 * time.Minute,
			[]string{"Rewind"}},
		{"saltar", enMarcha("pomodoro", 5*minuto), sincro.ShortBreak, sincro.Running, 0, 5 * time.Minute,
			[]string{"State=short-break"}},
		{"cambiar de descanso", enMarcha("short-break", minuto), sincro.LongBreak, sincro.Running, time.Minute, 15 * time.Minute,
			[]string{"State=long-break", "Duration=900000000"}},
		{"parar", enMarcha("pomodoro", 5*minuto), sincro.Focus, sincro.Stopped, 0, 25 * time.Minute,
			[]string{"Stop"}},
		{"parar un descanso", enMarcha("short-break", minuto), sincro.ShortBreak, sincro.Stopped, 0, 5 * time.Minute,
			[]string{"Stop"}},
		{"parar lo parado", fotoParada, sincro.LongBreak, sincro.Stopped, 0, 15 * time.Minute, nil},
		{"despertar", esperando, sincro.Focus, sincro.Running, 0, 25 * time.Minute,
			[]string{"Start"}},
		{"seguir uno acabado", acabado, sincro.Focus, sincro.Running, 24 * time.Minute, 25 * time.Minute,
			[]string{"State=pomodoro", "Rewind", "Duration=1500000000"}},
	}
	for _, c := range casos {
		t.Run(c.nombre, func(t *testing.T) {
			a := abrirFalso(t, c.inicial())
			b := nuevoBanco(t)
			calma()
			b.remoto(7, c.modo, c.status, c.elapsed, c.duration)
			recibido := time.Now()
			b.hasta("llamadas", func() bool { return len(a.anotadas()) >= len(c.llamadas) })
			calma()

			if got := a.anotadas(); !slices.Equal(got, c.llamadas) {
				t.Errorf("llamadas = %q, se esperaba %q", got, c.llamadas)
			}
			e := a.foto().estado(time.Now())
			if e.Status != c.status {
				t.Fatalf("Focus Timer quedó en %+v", e)
			}
			if c.status != sincro.Stopped {
				quiero := c.elapsed
				if c.status == sincro.Running {
					quiero += time.Since(recibido)
				}
				if e.Mode != c.modo || e.Duration != c.duration || !cerca(e.Elapsed, quiero, time.Second) {
					t.Errorf("Focus Timer quedó en %+v, se esperaba %s con %v de %v", e, c.modo, quiero, c.duration)
				}
			}
			if n := len(b.red.cambios()); n != 0 {
				t.Errorf("rebotó %d veces", n)
			}
		})
	}
}

func TestTrasUnRemotoElUsuarioSigueMandando(t *testing.T) {
	a := abrirFalso(t, fotoParada())
	b := nuevoBanco(t)
	calma()
	b.remoto(7, sincro.Focus, sincro.Running, 5*time.Minute, 25*time.Minute)
	b.hasta("Rewind", func() bool { return slices.Contains(a.anotadas(), "Rewind") })
	calma()
	a.pausar()
	b.hasta("la pausa", func() bool { return len(b.red.cambios()) == 1 })
	if m := b.red.cambios()[0]; *m.Rev != 8 || m.Device != "pc" || m.Status != sincro.Paused {
		t.Fatalf("enviado %+v", m)
	}
}

func TestSeRecuperaDeUnReinicio(t *testing.T) {
	t.Run("se abre después que foco", func(t *testing.T) {
		b := nuevoBanco(t)
		calma()
		a := abrirFalso(t, fotoParada())
		calma()
		b.hasta("empezar", func() bool { a.empezar(); return len(b.red.cambios()) == 1 })
	})
	t.Run("al volver sigue por donde iba", func(t *testing.T) {
		a := abrirFalso(t, corriendo("pomodoro", 10*minuto))
		b := nuevoBanco(t)
		b.espera(sincro.Focus, sincro.Running)
		a.cerrar()
		calma()
		a = abrirFalso(t, fotoParada())
		b.hasta("que siga", func() bool {
			e := a.foto().estado(time.Now())
			return e.Status == sincro.Running && cerca(e.Elapsed, b.nodo.Estado().Elapsed, time.Second)
		})
		calma()
		if n := len(b.red.cambios()); n != 0 {
			t.Fatalf("%d envíos", n)
		}
		a.pausar()
		b.hasta("la pausa", func() bool { return len(b.red.cambios()) == 1 })
	})
	t.Run("lo recibido mientras estaba cerrado", func(t *testing.T) {
		b := nuevoBanco(t)
		b.remoto(3, sincro.ShortBreak, sincro.Paused, time.Minute, 5*time.Minute)
		calma()
		a := abrirFalso(t, fotoParada())
		b.hasta("la pausa", func() bool {
			e := a.foto().estado(time.Now())
			return e.Mode == sincro.ShortBreak && e.Status == sincro.Paused && cerca(e.Elapsed, time.Minute, time.Second)
		})
	})
	t.Run("abrirlo ya empezando es un cambio", func(t *testing.T) {
		a := abrirFalso(t, fotoParada())
		b := nuevoBanco(t)
		calma()
		a.cerrar()
		calma()
		abrirFalso(t, corriendo("pomodoro", segundo))
		b.hasta("empezar", func() bool { return len(b.red.cambios()) == 1 })
	})
}

func TestSinBusTermina(t *testing.T) {
	conn, err := Conectar()
	if err != nil {
		t.Fatal(err)
	}
	p := NuevoPuente(conn)
	n := sincro.NuevoNodo("pc", clave, &red{}, time.Now, p.Aplicar)
	fin := make(chan error, 1)
	go func() { fin <- p.Servir(context.Background(), n) }()
	calma()
	conn.Close()
	select {
	case err := <-fin:
		if err == nil {
			t.Fatal("se esperaba un error")
		}
	case <-time.After(3 * time.Second):
		t.Fatal("Servir no termina al cerrarse el bus")
	}
}
