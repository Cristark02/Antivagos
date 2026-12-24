package bloqueo

import (
	"context"
	"io"
	"net"
	"os"
	"path/filepath"
	"slices"
	"strconv"
	"strings"
	"sync"
	"testing"
	"time"

	"foco/sincro"
)

const limpio = "127.0.0.1 localhost\n"

// reloj lo leen también el ayudante que sirve el socket: lleva cerrojo.
type reloj struct {
	mu sync.Mutex
	t  time.Time
}

func (r *reloj) ahora() time.Time {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.t
}

func (r *reloj) avanzar(d time.Duration) {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.t = r.t.Add(d)
}

func nuevoAyudante(t *testing.T) (*Ayudante, Hosts, *reloj) {
	t.Helper()
	h := nuevoHosts(t, limpio)
	lista := escribirLista(t, `{"version":1,"services":[{"id":"a","domains":["a.com"],"linux_proc":["Discord"]}]}`)
	r := &reloj{t: time.Unix(1000, 0)}
	a := NuevoAyudante(h, lista, os.Getuid(), r.ahora)
	a.Procesos.Dir = t.TempDir() // nunca los procesos reales
	a.Procesos.Matar = func(int) error { t.Error("no debía cerrar nada"); return nil }
	return a, h, r
}

func orden(t *testing.T, a *Ayudante, o, esperado string) {
	t.Helper()
	if r := a.Orden(o); r != esperado {
		t.Fatalf("Orden(%q) = %q, se esperaba %q", o, r, esperado)
	}
}

func TestSoloAceptaTresOrdenes(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	orden(t, a, "status", "unblocked")
	for _, mala := range []string{"", "BLOCK", "block ", "block a.com", "unblock; rm -rf /", "stop", "statuss"} {
		if r := a.Orden(mala); !strings.HasPrefix(r, "error") {
			t.Errorf("Orden(%q) = %q", mala, r)
		}
	}
	if leer(t, h) != limpio {
		t.Fatal("una orden rechazada ha tocado el fichero")
	}
	orden(t, a, "block", "ok")
	orden(t, a, "status", "blocked")
	orden(t, a, "unblock", "ok")
	orden(t, a, "status", "unblocked")
}

func TestSinListaNoBloquea(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	a.lista = "no-existe.json"
	if r := a.Orden("block"); !strings.HasPrefix(r, "error") {
		t.Fatalf("respuesta = %q", r)
	}
	if leer(t, h) != limpio {
		t.Fatal("ha escrito")
	}
}

func TestSinSeñalesDesbloquea(t *testing.T) {
	a, h, r := nuevoAyudante(t)
	orden(t, a, "block", "ok")
	for range 5 { // con señales sigue bloqueado
		r.avanzar(29 * time.Second)
		a.Tick()
		orden(t, a, "block", "ok")
	}
	r.avanzar(29 * time.Second)
	orden(t, a, "status", "blocked") // preguntar no es una señal
	a.Tick()
	orden(t, a, "status", "blocked")
	r.avanzar(time.Second)
	a.Tick()
	orden(t, a, "status", "unblocked")
	if leer(t, h) != limpio {
		t.Fatalf("queda %q", leer(t, h))
	}
}

func TestAlArrancarLimpiaRestos(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	if err := h.Aplicar(dominios); err != nil {
		t.Fatal(err)
	}
	if err := a.Arrancar(); err != nil {
		t.Fatal(err)
	}
	if leer(t, h) != limpio {
		t.Fatalf("queda %q", leer(t, h))
	}
}

func TestCierraLosProcesosDeLaListaDelUsuario(t *testing.T) {
	a, _, r := nuevoAyudante(t)
	for pid, comm := range map[string]string{"100": "Discord", "200": "bash", "300": "Discordia", "nada": "Discord"} {
		dir := filepath.Join(a.Procesos.Dir, pid)
		os.Mkdir(dir, 0o755)
		os.WriteFile(filepath.Join(dir, "comm"), []byte(comm+"\n"), 0o644)
	}
	var cerrados []int
	a.Procesos.Matar = func(pid int) error { cerrados = append(cerrados, pid); return nil }
	a.Tick()
	if cerrados != nil {
		t.Fatal("cierra sin bloqueo")
	}
	orden(t, a, "block", "ok")
	if !slices.Equal(cerrados, []int{100}) {
		t.Fatalf("cerrados = %v", cerrados)
	}
	cerrados = nil
	r.avanzar(time.Second)
	a.Tick() // si se vuelve a abrir, se vuelve a cerrar
	if !slices.Equal(cerrados, []int{100}) {
		t.Fatalf("cerrados = %v", cerrados)
	}
	cerrados = nil
	a.Procesos.UID++ // de otro usuario
	a.Tick()
	if cerrados != nil {
		t.Fatalf("cierra lo de otro: %s", strconv.Itoa(cerrados[0]))
	}
}

func servir(t *testing.T, a *Ayudante) (socket string, parar func()) {
	t.Helper()
	socket = filepath.Join(t.TempDir(), "s")
	oyente, err := Escuchar(socket)
	if err != nil {
		t.Fatal(err)
	}
	ctx, fin := context.WithCancel(context.Background())
	hecho := make(chan error)
	go func() { hecho <- a.Servir(ctx, oyente) }()
	parado := false
	parar = func() {
		if parado {
			return
		}
		parado = true
		fin()
		if err := <-hecho; err != nil {
			t.Error(err)
		}
	}
	t.Cleanup(parar)
	return socket, parar
}

func TestAtiendeAlUsuarioInstaladoPorElSocket(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	socket, parar := servir(t, a)
	if r, err := Pedir(socket, "block"); err != nil || r != "ok" {
		t.Fatalf("block = %q, %v", r, err)
	}
	if r, err := Pedir(socket, "status"); err != nil || r != "blocked" {
		t.Fatalf("status = %q, %v", r, err)
	}
	parar()
	if leer(t, h) != limpio {
		t.Fatal("al parar el ayudante sigue bloqueado")
	}
}

func TestRechazaAOtroUsuario(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	a.uid = os.Getuid() + 1
	socket, _ := servir(t, a)
	if r, err := Pedir(socket, "block"); err == nil && !strings.HasPrefix(r, "error") {
		t.Fatalf("block = %q", r)
	}
	if leer(t, h) != limpio {
		t.Fatal("ha bloqueado")
	}
}

func TestUnaPeticionEnormeNoBloquea(t *testing.T) {
	a, h, _ := nuevoAyudante(t)
	socket, _ := servir(t, a)
	c, err := net.Dial("unix", socket)
	if err != nil {
		t.Fatal(err)
	}
	defer c.Close()
	c.SetDeadline(time.Now().Add(2 * time.Second))
	c.Write([]byte("block" + strings.Repeat("k", 4096) + "\n"))
	io.ReadAll(c)
	if leer(t, h) != limpio {
		t.Fatal("ha bloqueado")
	}
}

func TestFocoBloqueaPausarMantieneYSalirDesbloquea(t *testing.T) {
	a, h, r := nuevoAyudante(t)
	socket, _ := servir(t, a)
	g := NuevaGuardia(socket, r.ahora)
	bloqueado := func() bool {
		t.Helper()
		si, err := h.Bloqueado()
		if err != nil {
			t.Fatal(err)
		}
		return si
	}
	for _, paso := range []struct {
		mode, status string
		bloquea      bool
	}{
		{sincro.Focus, sincro.Stopped, false},
		{sincro.Focus, sincro.Running, true},
		{sincro.Focus, sincro.Paused, true},
		{sincro.ShortBreak, sincro.Running, false},
		{sincro.ShortBreak, sincro.Paused, false},
		{sincro.Focus, sincro.Paused, true},
		{sincro.LongBreak, sincro.Running, false},
		{sincro.Focus, sincro.Running, true},
		{sincro.Focus, sincro.Stopped, false},
	} {
		if err := g.Revisar(sincro.Estado{Mode: paso.mode, Status: paso.status}); err != nil {
			t.Fatal(err)
		}
		if bloqueado() != paso.bloquea {
			t.Fatalf("%s %s: bloqueado = %v", paso.mode, paso.status, !paso.bloquea)
		}
	}
}

// Mientras dure el foco hay señales, así que el ayudante no desbloquea solo.
func TestLaGuardiaRepiteLaSeñal(t *testing.T) {
	a, h, r := nuevoAyudante(t)
	socket, _ := servir(t, a)
	g := NuevaGuardia(socket, r.ahora)
	foco := sincro.Estado{Mode: sincro.Focus, Status: sincro.Running}
	for range 180 {
		if err := g.Revisar(foco); err != nil {
			t.Fatal(err)
		}
		r.avanzar(500 * time.Millisecond)
		a.Tick()
		if si, _ := h.Bloqueado(); !si {
			t.Fatal("se ha desbloqueado en pleno foco")
		}
	}
}

func TestSinAyudanteLaGuardiaLoReintenta(t *testing.T) {
	a, h, r := nuevoAyudante(t)
	socket := filepath.Join(t.TempDir(), "s")
	g := NuevaGuardia(socket, r.ahora)
	foco := sincro.Estado{Mode: sincro.Focus, Status: sincro.Running}
	if g.Revisar(foco) == nil {
		t.Fatal("sin ayudante no da error")
	}
	oyente, err := Escuchar(socket)
	if err != nil {
		t.Fatal(err)
	}
	ctx, fin := context.WithCancel(context.Background())
	hecho := make(chan error)
	go func() { hecho <- a.Servir(ctx, oyente) }()
	defer func() { fin(); <-hecho }()
	if err := g.Revisar(foco); err != nil {
		t.Fatal(err)
	}
	if si, _ := h.Bloqueado(); !si {
		t.Fatal("no bloquea")
	}
}
