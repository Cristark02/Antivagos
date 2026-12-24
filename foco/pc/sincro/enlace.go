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
	// Huella, si la hay, se mira cada reintento: al cambiar se vuelve a abrir.
	Huella func() string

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
// Si la red cambia, la cierra y vuelve a empezar.
func (e *Enlace) Servir(ctx context.Context, n *Nodo) error {
	for {
		red, huella := e.esperar(ctx, n)
		if red == nil {
			return nil
		}
		e.poner(red)
		fin := make(chan error, 1)
		go func() { fin <- red.Servir(n) }()
		n.Hola()
		err, fallo := e.hastaOtraRed(ctx, huella, fin)
		e.poner(nil)
		err = errors.Join(err, red.Cerrar())
		if !fallo {
			err = errors.Join(err, <-fin)
		}
		if fallo || err != nil || ctx.Err() != nil {
			return err
		}
	}
}

// hastaOtraRed espera a que cambie la huella o acabe ctx. Da true, con su error,
// si antes ha dejado de funcionar la red.
func (e *Enlace) hastaOtraRed(ctx context.Context, huella string, fin <-chan error) (err error, fallo bool) {
	reloj := time.NewTicker(e.reintento)
	defer reloj.Stop()
	for {
		select {
		case err := <-fin:
			return err, true
		case <-ctx.Done():
			return nil, false
		case <-reloj.C:
			if e.huella() != huella {
				return nil, false
			}
		}
	}
}

func (e *Enlace) huella() string {
	if e.Huella == nil {
		return ""
	}
	return e.Huella()
}

func (e *Enlace) poner(red Transporte) {
	e.mu.Lock()
	defer e.mu.Unlock()
	e.actual = red
}

// esperar reintenta abrir. Entretanto da los Tick, que vencen los plazos.
// Da también la huella de antes de abrir: lo que cambie después se notará.
func (e *Enlace) esperar(ctx context.Context, n *Nodo) (Transporte, string) {
	reloj := time.NewTicker(cadaTick)
	defer reloj.Stop()
	avisado := false
	for {
		huella := e.huella()
		red, err := e.abrir()
		if err == nil {
			return red, huella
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
				return nil, ""
			case <-reloj.C:
				n.Tick()
			case <-siguiente:
				break espera
			}
		}
	}
}
