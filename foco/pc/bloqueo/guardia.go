//go:build !windows

package bloqueo

import (
	"time"

	"foco/sincro"
)

// Menos de los 30 s que espera el ayudante, con margen para perder una.
const cadaSeñal = 10 * time.Second

// DebeBloquear es la regla común: en foco, también en pausa.
func DebeBloquear(e sincro.Estado) bool {
	return e.Mode == sincro.Focus && e.Status != sincro.Stopped
}

// Guardia es la parte de usuario: según el estado, pide bloquear o desbloquear.
type Guardia struct {
	socket string
	ahora  func() time.Time

	bloqueando bool
	señal      time.Time
}

func NuevaGuardia(socket string, ahora func() time.Time) *Guardia {
	return &Guardia{socket: socket, ahora: ahora}
}

// Revisar hay que llamarlo a menudo. Lo que falle se reintenta en la siguiente.
// Sin haber bloqueado no pide desbloquear: al arrancar aún no se sabe el estado,
// y para los restos ya está el plazo del ayudante.
func (g *Guardia) Revisar(e sincro.Estado) error {
	switch {
	case DebeBloquear(e):
		if g.bloqueando && g.ahora().Sub(g.señal) < cadaSeñal {
			return nil
		}
		if err := g.pedir(OrdenBloquear); err != nil {
			return err
		}
		g.bloqueando, g.señal = true, g.ahora()
	case g.bloqueando:
		if err := g.pedir(OrdenDesbloquear); err != nil {
			return err
		}
		g.bloqueando = false
	}
	return nil
}

func (g *Guardia) pedir(orden string) error { return pedirOk(g.socket, orden) }
