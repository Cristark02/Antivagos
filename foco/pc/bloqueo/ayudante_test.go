package bloqueo

import (
	"context"
	"io"
	"net"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"testing"
	"time"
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
