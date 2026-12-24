package sincro

import (
	"context"
	"errors"
	"fmt"
	"os"
	"sync/atomic"
	"testing"
	"time"
)

// redFalsa hace de UDP.
type redFalsa struct {
	enviados atomic.Int32
	cerrada  chan struct{}
}

func (r *redFalsa) Enviar([]byte) error { r.enviados.Add(1); return nil }
func (r *redFalsa) Servir(*Nodo) error  { <-r.cerrada; return nil }
func (r *redFalsa) Cerrar() error       { close(r.cerrada); return nil }

func TestSinRedAlArrancarReintentaYSaluda(t *testing.T) {
	red := &redFalsa{cerrada: make(chan struct{})}
	var intentos atomic.Int32
	enlace := NuevoEnlace(func() (Transporte, error) {
		if intentos.Add(1) < 3 {
			return nil, errors.New("no such device")
		}
		return red, nil
	}, 10*time.Millisecond)
	n := NuevoNodo("pc", clave, enlace, time.Now, func(Estado) {})
	n.Cambio(foco(Running, 0)) // sin red no falla
	ctx, parar := context.WithTimeout(context.Background(), 5*time.Second)
	defer parar()
	fin := make(chan error)
	go func() { fin <- enlace.Servir(ctx, n) }()
	for red.enviados.Load() == 0 && ctx.Err() == nil {
		time.Sleep(time.Millisecond)
	}
	parar()
	if err := <-fin; err != nil {
		t.Fatal(err)
	}
	if intentos.Load() != 3 || red.enviados.Load() == 0 {
		t.Fatalf("intentos = %d, enviados = %d", intentos.Load(), red.enviados.Load())
	}
	select {
	case <-red.cerrada:
	default:
		t.Fatal("no cierra la red")
	}
}

// El grupo solo se oye en la interfaz que había al abrir: al cambiar de red hay
// que volver a abrir, y saludar por si el otro cambió mientras tanto.
func TestAlCambiarDeRedReabreYSaluda(t *testing.T) {
	redes := make(chan *redFalsa, 8)
	enlace := NuevoEnlace(func() (Transporte, error) {
		red := &redFalsa{cerrada: make(chan struct{})}
		redes <- red
		return red, nil
	}, 10*time.Millisecond)
	var huella atomic.Value
	huella.Store("casa")
	enlace.Huella = func() string { return huella.Load().(string) }
	n := NuevoNodo("pc", clave, enlace, time.Now, func(Estado) {})
	ctx, parar := context.WithTimeout(context.Background(), 5*time.Second)
	defer parar()
	fin := make(chan error)
	go func() { fin <- enlace.Servir(ctx, n) }()

	saluda := func(red *redFalsa) {
		t.Helper()
		for red.enviados.Load() == 0 {
			if ctx.Err() != nil {
				t.Fatal("no saluda")
			}
			time.Sleep(time.Millisecond)
		}
	}
	primera := <-redes
	saluda(primera)
	time.Sleep(50 * time.Millisecond)
	if len(redes) != 0 {
		t.Fatal("reabre sin cambiar de red")
	}
	huella.Store("facultad")
	select {
	case segunda := <-redes:
		<-primera.cerrada
		saluda(segunda)
	case <-ctx.Done():
		t.Fatal("no reabre")
	}
	parar()
	if err := <-fin; err != nil {
		t.Fatal(err)
	}
}

func TestLaHuellaCambiaAlDespertar(t *testing.T) {
	ahora := time.Unix(1000, 0)
	huella := Huella(func() time.Time { return ahora })
	antes := huella()
	ahora = ahora.Add(5 * time.Second)
	if huella() != antes {
		t.Fatal("cambia sin haber dormido")
	}
	ahora = ahora.Add(time.Minute)
	despierto := huella()
	if despierto == antes {
		t.Fatal("no nota la suspensión")
	}
	ahora = ahora.Add(5 * time.Second)
	if huella() != despierto {
		t.Fatal("cambia dos veces por una suspensión")
	}
}

// time.Now se para con el equipo suspendido y la cuenta se retrasaría.
func TestElRelojCuentaLaSuspension(t *testing.T) {
	datos, err := os.ReadFile("/proc/uptime") // también cuenta lo suspendido
	if err != nil {
		t.Skip(err)
	}
	var arriba float64
	fmt.Sscan(string(datos), &arriba)
	if d := Reloj().Sub(time.Unix(0, 0)).Seconds() - arriba; d < -1 || d > 1 {
		t.Fatalf("se aparta %v s de /proc/uptime", d)
	}
}
