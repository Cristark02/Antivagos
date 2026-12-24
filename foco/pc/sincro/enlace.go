package sincro

import (
	"context"
	"errors"
	"log"
	"sync"
	"time"
)

// Transporte es una Red que además escucha. Lo cumple UDP.
type Transporte interface {
	Red
	Servir(*Nodo) error
	Cerrar() error
}

var errSinRed = errors.New("sin red")

// Enlace es la Red de un equipo que puede arrancar sin ella: la abre cuando se
// puede. Mientras, el temporizador y el bloqueo siguen funcionando.
type Enlace struct {
	abrir     func() (Transporte, error)
	reintento time.Duration

	mu     sync.Mutex
	actual Transporte
}

func NuevoEnlace(abrir func() (Transporte, error), reintento time.Duration) *Enlace {
	return &Enlace{abrir: abrir, reintento: reintento}
}

func (e *Enlace) Enviar(datos []byte) error {
	e.mu.Lock()
	defer e.mu.Unlock()
	if e.actual == nil {
		return errSinRed
	}
	return e.actual.Enviar(datos)
}

// Servir abre la red, saluda y entrega a n lo que llega, hasta que acabe ctx.
func (e *Enlace) Servir(ctx context.Context, n *Nodo) error {
	red, err := e.esperar(ctx, n)
	if red == nil {
		return err
	}
	e.mu.Lock()
	e.actual = red
	e.mu.Unlock()

	fin := make(chan error, 1)
	go func() { fin <- red.Servir(n) }()
	n.Hola()
	select {
	case err := <-fin:
		return errors.Join(err, red.Cerrar())
	case <-ctx.Done():
		err := red.Cerrar()
		return errors.Join(err, <-fin)
	}
}

// esperar reintenta abrir. Entretanto da los Tick, que vencen los plazos.
func (e *Enlace) esperar(ctx context.Context, n *Nodo) (Transporte, error) {
	reloj := time.NewTicker(cadaTick)
	defer reloj.Stop()
	avisado := false
	for {
		red, err := e.abrir()
		if err == nil {
			return red, nil
		}
		if !avisado {
			log.Print("Sin red, se reintentará: ", err)
			avisado = true
		}
		siguiente := time.After(e.reintento)
	espera:
		for {
			select {
			case <-ctx.Done():
				return nil, nil
			case <-reloj.C:
				n.Tick()
			case <-siguiente:
				break espera
			}
		}
	}
}
