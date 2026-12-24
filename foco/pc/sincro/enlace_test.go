package sincro

import (
	"context"
	"errors"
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
