package sincro

import (
	"bufio"
	"fmt"
	"io"
	"net"
	"os"
	"os/exec"
	"strconv"
	"strings"
	"testing"
	"time"
)

func loopback(t *testing.T) *net.Interface {
	t.Helper()
	todas, err := net.Interfaces()
	if err != nil {
		t.Fatal(err)
	}
	for _, i := range todas {
		if i.Flags&net.FlagLoopback != 0 {
			return &i
		}
	}
	t.Fatal("no hay interfaz local")
	return nil
}

func puertoLibre(t *testing.T) int {
	t.Helper()
	c, err := net.ListenUDP("udp4", &net.UDPAddr{})
	if err != nil {
		t.Fatal(err)
	}
	defer c.Close()
	return c.LocalAddr().(*net.UDPAddr).Port
}

// arrancar pone en marcha un nodo real y devuelve por un canal lo que aplica.
func arrancar(t *testing.T, id string, puerto int) (*Nodo, <-chan Estado) {
	t.Helper()
	u, err := AbrirUDP(loopback(t), puerto)
	if err != nil {
		t.Fatal(err)
	}
	cambios := make(chan Estado, 100)
	n := NuevoNodo(id, clave, u, time.Now, func(e Estado) { cambios <- e })
	fin := make(chan error)
	go func() { fin <- u.Servir(n) }()
	t.Cleanup(func() {
		u.Cerrar()
		if err := <-fin; err != nil {
			t.Error(err)
		}
	})
	return n, cambios
}

func esperar(t *testing.T, cambios <-chan Estado, status string) Estado {
	t.Helper()
	limite := time.After(5 * time.Second)
	for {
		select {
		case e := <-cambios:
			if e.Status == status {
				return e
			}
		case <-limite:
			t.Fatalf("no ha llegado ningún estado %s", status)
		}
	}
}

// El segundo proceso: aplica lo que le llega y contesta pausando.
func TestProcesoHijo(t *testing.T) {
	puerto, err := strconv.Atoi(os.Getenv("FOCO_PUERTO"))
	if err != nil {
		t.Skip("solo como proceso hijo de TestDosProcesosPorMulticast")
	}
	n, cambios := arrancar(t, "hijo", puerto)
	n.Hola()
	fmt.Println("listo")
	e := esperar(t, cambios, Running)
	e.Status = Paused
	n.Cambio(e)
	io.Copy(io.Discard, os.Stdin) // hasta que el padre termine
}

func TestDosProcesosPorMulticast(t *testing.T) {
	puerto := puertoLibre(t)
	n, cambios := arrancar(t, "padre", puerto)

	hijo := exec.Command(os.Args[0], "-test.run=^TestProcesoHijo$", "-test.timeout=20s")
	hijo.Env = append(os.Environ(), "FOCO_PUERTO="+strconv.Itoa(puerto))
	entrada, err := hijo.StdinPipe()
	if err != nil {
		t.Fatal(err)
	}
	salida, err := hijo.StdoutPipe()
	if err != nil {
		t.Fatal(err)
	}
	if err := hijo.Start(); err != nil {
		t.Fatal(err)
	}
	lector := bufio.NewReader(salida)
	defer func() {
		entrada.Close()
		resto, _ := io.ReadAll(lector)
		if err := hijo.Wait(); err != nil {
			t.Errorf("proceso hijo: %v\n%s", err, resto)
		}
	}()
	if linea, err := lector.ReadString('\n'); err != nil || strings.TrimSpace(linea) != "listo" {
		t.Fatalf("el hijo no arrancó: %q %v", linea, err)
	}

	n.Cambio(foco(Running, time.Minute))
	e := esperar(t, cambios, Paused)
	if d := e.Elapsed - time.Minute; d < 0 || d > time.Second {
		t.Fatalf("elapsed = %v, se esperaba cerca de 1m", e.Elapsed)
	}
	if !n.PeerVisto() {
		t.Fatal("el hijo no se ha dado por visto")
	}
}
