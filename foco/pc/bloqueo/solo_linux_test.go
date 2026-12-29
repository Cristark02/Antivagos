//go:build !windows

package bloqueo

import (
	"context"
	"net"
	"os"
	"path/filepath"
	"slices"
	"strconv"
	"strings"
	"testing"
	"time"

	"foco/sincro"
)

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

func TestElegirPorElSocket(t *testing.T) {
	a, _, _ := ayudanteParaElegir(t)
	socket, parar := servir(t, a)
	c, err := net.Dial("unix", socket)
	if err != nil {
		t.Fatal(err)
	}
	defer c.Close()
	c.SetDeadline(time.Now().Add(2 * time.Second))
	c.Write([]byte("service a off" + strings.Repeat(" ", 100) + "\n"))
	buf := make([]byte, 64)
	if n, _ := c.Read(buf); strings.HasPrefix(string(buf[:n]), "ok") {
		t.Fatal("acepta una línea demasiado larga")
	}
	if got := activos(t, a); got != "a" {
		t.Fatalf("activos = %q", got)
	}
	if err := Elegir(socket, "b", true); err != nil {
		t.Fatal(err)
	}
	if got := activos(t, a); got != "a b" {
		t.Fatalf("activos = %q", got)
	}
	parar()

	a.uid++ // otro usuario
	socket, _ = servir(t, a)
	if Elegir(socket, "b", false) == nil {
		t.Fatal("atiende a otro usuario")
	}
	if got := activos(t, a); got != "a b" {
		t.Fatalf("activos = %q", got)
	}
}
