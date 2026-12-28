package bloqueo

import (
	"net"
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
	"time"
)

const listaElegir = `{"version":1,"services":[
	{"id":"a","domains":["a.com"]},
	{"id":"b","enabled":false,"domains":["b.com"],"linux_proc":["B"]}]}`

func ayudanteParaElegir(t *testing.T) (*Ayudante, Hosts, *reloj) {
	t.Helper()
	a, h, r := nuevoAyudante(t)
	a.lista = escribirLista(t, listaElegir)
	return a, h, r
}

// activos son los que se bloquearían ahora según los ficheros del ayudante.
func activos(t *testing.T, a *Ayudante) string {
	t.Helper()
	servicios, err := Servicios(a.lista)
	if err != nil {
		t.Fatal(err)
	}
	var ids []string
	for _, s := range servicios {
		if s.Activo {
			ids = append(ids, s.ID)
		}
	}
	return strings.Join(ids, " ")
}

func TestElegirServicios(t *testing.T) {
	a, h, _ := ayudanteParaElegir(t)
	if got := activos(t, a); got != "a" {
		t.Fatalf("de serie = %q", got)
	}
	orden(t, a, "service b on", "ok")
	orden(t, a, "service a off", "ok")
	if got := activos(t, a); got != "b" {
		t.Fatalf("activos = %q", got)
	}
	orden(t, a, "block", "ok")
	if s := leer(t, h); !strings.Contains(s, " b.com\n") || strings.Contains(s, " a.com\n") {
		t.Fatalf("hosts = %q", s)
	}
}

func TestElegirRechazaLoQueNoEsUnServicioDeLaLista(t *testing.T) {
	a, h, _ := ayudanteParaElegir(t)
	antes, _ := os.ReadFile(a.lista)
	for _, mala := range []string{
		"service", "service a", "service a off on", "service  off", "service c on", "service a.com on", "service b.com on",
		"service B on", "service a OFF", "service a off ", "service ../a off", "service a\toff", "service a off\r",
	} {
		if r := a.Orden(mala); !strings.HasPrefix(r, "error") {
			t.Errorf("Orden(%q) = %q", mala, r)
		}
	}
	despues, _ := os.ReadFile(a.lista)
	if leer(t, h) != limpio || string(antes) != string(despues) || activos(t, a) != "a" {
		t.Fatal("una orden rechazada ha tocado algo")
	}
	if quedan, _ := os.ReadDir(filepath.Dir(a.lista)); len(quedan) != 1 {
		t.Fatalf("ficheros = %v", quedan)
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

func TestDuranteElFocoSePuedeAñadirPeroNoQuitar(t *testing.T) {
	a, h, r := ayudanteParaElegir(t)
	orden(t, a, "block", "ok")
	antes := leer(t, h)
	if r := a.Orden("service a off"); !strings.HasPrefix(r, "error") {
		t.Fatalf("respuesta = %q", r)
	}
	if leer(t, h) != antes || activos(t, a) != "a" {
		t.Fatal("ha tocado algo")
	}
	orden(t, a, "service b off", "ok") // ya lo estaba: no quita nada
	orden(t, a, "service b on", "ok")
	if s := leer(t, h); !strings.Contains(s, " a.com\n") || !strings.Contains(s, " b.com\n") {
		t.Fatalf("no lo añade en el momento: %q", s)
	}
	if !slices.Equal(a.cerrar, []string{"B"}) {
		t.Fatalf("procesos = %v", a.cerrar)
	}
	r.avanzar(sinSeñales) // elegir no es una señal
	a.Tick()
	orden(t, a, "status", "unblocked")
	orden(t, a, "service a off", "ok")
}

func TestLoElegidoSeConserva(t *testing.T) {
	a, h, r := ayudanteParaElegir(t)
	orden(t, a, "service a off", "ok")
	orden(t, a, "service b on", "ok")

	otro := NuevoAyudante(h, a.lista, os.Getuid(), r.ahora) // al reiniciar
	if err := otro.Arrancar(); err != nil {
		t.Fatal(err)
	}
	if got := activos(t, otro); got != "b" {
		t.Fatalf("tras reiniciar = %q", got)
	}
	// Al reinstalar con otra lista: lo elegido manda y lo nuevo viene como diga ella.
	nueva := strings.Replace(listaElegir, `{"id":"b"`, `{"id":"c","domains":["c.com"]},{"id":"b"`, 1)
	if err := os.WriteFile(a.lista, []byte(nueva), 0o644); err != nil {
		t.Fatal(err)
	}
	if got := activos(t, otro); got != "c b" {
		t.Fatalf("tras reinstalar = %q", got)
	}
}

// Un fichero estropeado no puede dejar sin bloqueo.
func TestLoElegidoRotoVuelveALoDeSerie(t *testing.T) {
	for _, roto := range []string{`{"a":fal`, "null", ""} {
		a, _, _ := ayudanteParaElegir(t)
		if err := os.WriteFile(rutaElegidos(a.lista), []byte(roto), 0o644); err != nil {
			t.Fatal(err)
		}
		orden(t, a, "block", "ok")
		if got := activos(t, a); got != "a" {
			t.Fatalf("activos = %q", got)
		}
		orden(t, a, "service b on", "ok")
		if got := activos(t, a); got != "a b" {
			t.Fatalf("activos = %q", got)
		}
	}
}
