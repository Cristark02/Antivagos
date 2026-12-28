package respaldo

import (
	"context"
	"io"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"slices"
	"strings"
	"sync"
	"testing"
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const (
	enBus    = "FOCO_PRUEBA_BUS_PRIVADO"
	busVacio = `<busconfig><type>session</type><listen>unix:tmpdir=/tmp</listen><auth>EXTERNAL</auth>
<policy context="default"><allow send_destination="*" eavesdrop="true"/><allow eavesdrop="true"/><allow own="*"/></policy></busconfig>`
)

// TestMain repite las pruebas dentro de un bus privado y sin servicios
// activables, para no enseñar avisos ni ventanas al usuario.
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

func conectar(t *testing.T) *dbus.Conn {
	t.Helper()
	conn, err := dbus.ConnectSessionBus()
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { conn.Close() })
	return conn
}

// escritorio imita el servicio de notificaciones de GNOME.
type escritorio struct {
	conn *dbus.Conn
	mu   sync.Mutex
	id   uint32
	// Lo recibido
	acciones [][]string
	iconos   []string
	cerradas []uint32
}

func (e *escritorio) Notify(app string, reemplaza uint32, icono, titulo, texto string, acciones []string,
	extra map[string]dbus.Variant, plazo int32) (uint32, *dbus.Error) {
	e.mu.Lock()
	defer e.mu.Unlock()
	e.id++
	e.acciones = append(e.acciones, acciones)
	e.iconos = append(e.iconos, icono)
	return e.id, nil
}

func (e *escritorio) CloseNotification(id uint32) *dbus.Error {
	e.mu.Lock()
	defer e.mu.Unlock()
	e.cerradas = append(e.cerradas, id)
	return nil
}

func (e *escritorio) avisos() [][]string {
	e.mu.Lock()
	defer e.mu.Unlock()
	return slices.Clone(e.acciones)
}

func (e *escritorio) quitadas() []uint32 {
	e.mu.Lock()
	defer e.mu.Unlock()
	return slices.Clone(e.cerradas)
}

func abrirEscritorio(t *testing.T) *escritorio {
	t.Helper()
	e := &escritorio{conn: conectar(t)}
	if err := e.conn.Export(e, rutaAvisos, avisos); err != nil {
		t.Fatal(err)
	}
	if r, err := e.conn.RequestName(avisos, dbus.NameFlagDoNotQueue); err != nil || r != dbus.RequestNameReplyPrimaryOwner {
		t.Fatal(r, err)
	}
	return e
}

// pareja son el PC y un móvil en una red de mentira, con el tiempo a mano.
type pareja struct {
	r         *reloj
	bus       *sincro.Bus
	pc, movil *sincro.Nodo
}

func nuevaPareja(movilEnRed bool) *pareja {
	p := &pareja{r: &reloj{time.Unix(1_000_000, 0)}, bus: &sincro.Bus{}}
	puertoPC, puertoMovil := p.bus.Conectar(), p.bus.Conectar()
	p.pc, p.movil = nodoDe(puertoPC, p.r, "pc-1"), nodoDe(puertoMovil, p.r, "movil-1")
	puertoPC.Oir(p.pc.Recibir)
	if movilEnRed {
		puertoMovil.Oir(p.movil.Recibir)
	}
	return p
}

func (p *pareja) pasa(d time.Duration) {
	p.bus.Entregar()
	for ; d > 0; d -= 50 * time.Millisecond {
		p.r.t = p.r.t.Add(50 * time.Millisecond)
		p.pc.Tick()
		p.movil.Tick()
		p.bus.Entregar()
	}
}

func hasta(t *testing.T, que string, f func() bool) {
	t.Helper()
	for limite := time.Now().Add(3 * time.Second); time.Now().Before(limite); time.Sleep(5 * time.Millisecond) {
		if f() {
			return
		}
	}
	t.Fatal("no llega: ", que)
}

func TestSinAckSaleUnSoloAvisoConSuAccion(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(false)
	a := nuevoAviso(conectar(t), nil)

	a.revisar(p.pc)
	p.pc.Cambio(enFoco(0))
	p.pasa(1900 * time.Millisecond)
	a.revisar(p.pc)
	if n := len(e.avisos()); n != 0 {
		t.Fatalf("%d avisos antes de 2 s", n)
	}
	p.pasa(200 * time.Millisecond)
	a.revisar(p.pc)
	a.revisar(p.pc)
	p.pasa(time.Minute)
	a.revisar(p.pc)
	if got := e.avisos(); len(got) != 1 || !slices.Contains(got[0], "Mostrar QR") {
		t.Fatalf("avisos = %v", got)
	}

	// Otro cambio sin respuesta es otro aviso, en el sitio del anterior.
	p.pc.Cambio(enFoco(10 * time.Minute))
	p.pasa(3 * time.Second)
	a.revisar(p.pc)
	if n := len(e.avisos()); n != 2 {
		t.Fatalf("%d avisos tras el segundo cambio", n)
	}
}

func TestConAckNoHayAviso(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(true)
	a := nuevoAviso(conectar(t), nil)
	for i := range 3 {
		p.pc.Cambio(enFoco(time.Duration(i) * 5 * time.Minute))
		for range 30 {
			p.pasa(100 * time.Millisecond)
			a.revisar(p.pc)
		}
	}
	if n := len(e.avisos()); n != 0 {
		t.Fatalf("%d avisos", n)
	}
}

func TestSiElMovilContestaTardeSeQuitaElAviso(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(false)
	a := nuevoAviso(conectar(t), nil)
	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	a.revisar(p.pc)
	p.movil.Recibir(p.bus.Enviados[0].Datos) // su ack sale por la red
	p.pasa(100 * time.Millisecond)
	a.revisar(p.pc)
	a.revisar(p.pc)
	if got := e.quitadas(); !slices.Equal(got, []uint32{1}) {
		t.Fatalf("quitadas = %v", got)
	}
}

func TestPulsarElAvisoAbreLaVentana(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(false)
	abiertas := make(chan string, 4)
	a := nuevoAviso(conectar(t), func(ficha string) { abiertas <- ficha })
	ctx, parar := context.WithCancel(context.Background())
	fin := make(chan error, 1)
	go func() { fin <- a.servir(ctx, p.pc) }()

	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	hasta(t, "aviso", func() bool { return len(e.avisos()) == 1 })

	// El de otra aplicación no cuenta.
	e.conn.Emit(rutaAvisos, avisos+".ActionInvoked", uint32(99), "qr")
	e.conn.Emit(rutaAvisos, avisos+".ActivationToken", uint32(1), "ficha-1")
	e.conn.Emit(rutaAvisos, avisos+".ActionInvoked", uint32(1), "qr")
	select {
	case ficha := <-abiertas:
		if ficha != "ficha-1" {
			t.Fatalf("ficha = %q", ficha)
		}
	case <-time.After(3 * time.Second):
		t.Fatal("no se abre")
	}
	if len(abiertas) != 0 {
		t.Fatal("se abre dos veces")
	}
	parar()
	if err := <-fin; err != nil {
		t.Fatal(err)
	}
	// El aviso no se queda cuando ya no hay nadie que lo atienda.
	if got := e.quitadas(); !slices.Equal(got, []uint32{1}) {
		t.Fatalf("quitadas = %v", got)
	}
}

func TestSinServicioDeNotificacionesNoFalla(t *testing.T) {
	p := nuevaPareja(false)
	a := nuevoAviso(conectar(t), nil)
	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	a.revisar(p.pc)
}

func TestLaVentanaPideElQRPorDBus(t *testing.T) {
	p := nuevaPareja(false)
	if err := publicar(conectar(t), p.pc, clave); err != nil {
		t.Fatal(err)
	}
	pedir := func(tipo string) ([]byte, error) {
		var imagen []byte
		err := conectar(t).Object(Nombre, Ruta).Call(Nombre+".QR", 0, tipo).Store(&imagen)
		return imagen, err
	}
	if _, err := pedir(Sync); err == nil || !strings.Contains(err.Error(), "Aún no hay nada") {
		t.Fatalf("sin cambios, error = %v", err)
	}
	p.pc.Cambio(enFoco(time.Minute))
	imagen, err := pedir(Sync)
	if err != nil {
		t.Fatal(err)
	}
	if m := mensajeDe(t, imagen); *m.ElapsedMs != 60_000 {
		t.Fatalf("mensaje = %+v", m)
	}
	if imagen, err = pedir(Pair); err != nil || !strings.HasSuffix(descifrar(t, imagen), clave) {
		t.Fatal("emparejar: ", err)
	}
	if err := publicar(conectar(t), p.pc, clave); err == nil {
		t.Fatal("un segundo foco se queda también con el nombre")
	}
}

// La ventana sale de systemd y no de foco.service: así tiene el entorno
// gráfico y no muere si foco se reinicia.
func TestLaOrdenQueAbreLaVentana(t *testing.T) {
	orden := strings.Join(ordenVentana("/usr/local/bin/foco", "ficha-1"), " ")
	if orden != "systemd-run --user --collect --quiet --setenv=XDG_ACTIVATION_TOKEN=ficha-1 -- /usr/local/bin/foco qr" {
		t.Fatal(orden)
	}
	if orden := strings.Join(ordenVentana("/x/foco", ""), " "); strings.Contains(orden, "TOKEN") {
		t.Fatal(orden)
	}
}

func TestLaVentanaEsPythonValidoYCorto(t *testing.T) {
	if n := strings.Count(ventana, "\n"); n == 0 || n >= 100 {
		t.Fatalf("%d líneas", n)
	}
	cmd := exec.Command("python3", "-I", "-c", "import ast, sys; ast.parse(sys.stdin.read())")
	cmd.Stdin = strings.NewReader(ventana)
	if salida, err := cmd.CombinedOutput(); err != nil {
		t.Fatalf("%v\n%s", err, salida)
	}
	for _, trozo := range []string{Nombre, string(Ruta)} {
		if !strings.Contains(ventana, `"`+trozo+`"`) {
			t.Errorf("la ventana no llama a %s", trozo)
		}
	}
}

// Quien use el PC sin móvil no puede recibir el aviso en cada cambio para siempre.
func TestNoVolverAAvisar(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(false)
	fichero := filepath.Join(t.TempDir(), "foco", "sin-aviso")
	a := nuevoAviso(conectar(t), func(string) { t.Error("abre la ventana") })
	a.sinAviso = fichero
	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	a.revisar(p.pc)
	if got := e.avisos(); len(got) != 1 || !slices.Contains(got[0], "No volver a avisar") {
		t.Fatalf("avisos = %v", got)
	}
	a.señal(&dbus.Signal{Name: avisos + ".ActionInvoked", Body: []any{a.id, "nunca"}})
	if _, err := os.Stat(fichero); err != nil {
		t.Fatal(err)
	}
	cambio := func(elapsed time.Duration) {
		p.pc.Cambio(enFoco(elapsed))
		p.pasa(3 * time.Second)
		a.revisar(p.pc)
	}
	cambio(10 * time.Minute)
	if n := len(e.avisos()); n != 1 {
		t.Fatalf("%d avisos tras pedir que no", n)
	}
	os.Remove(fichero) // así se recupera
	cambio(20 * time.Minute)
	if n := len(e.avisos()); n != 2 {
		t.Fatalf("%d avisos tras borrar el fichero", n)
	}
}

func TestElAvisoYLaVentanaLlevanElIconoDeFoco(t *testing.T) {
	e, p := abrirEscritorio(t), nuevaPareja(false)
	a := nuevoAviso(conectar(t), nil)
	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	a.revisar(p.pc)
	e.mu.Lock()
	defer e.mu.Unlock()
	if !slices.Equal(e.iconos, []string{Nombre}) {
		t.Errorf("iconos = %q", e.iconos)
	}
	if !strings.Contains(ventana, "Gtk.Window.set_default_icon_name(NOMBRE)") {
		t.Error("la ventana no pone el icono")
	}
}
