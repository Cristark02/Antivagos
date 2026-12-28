package bloqueo

import (
	"bufio"
	"errors"
	"io"
	"net"
	"strings"
	"time"

	"foco/sincro"
)

// Menos de los 30 s que espera el ayudante, con margen para perder una.
const cadaSeñal = 10 * time.Second

// DebeBloquear es la regla común: en foco, también en pausa.
func DebeBloquear(e sincro.Estado) bool {
	return e.Mode == sincro.Focus && e.Status != sincro.Stopped
}

// Pedir manda una orden al ayudante y devuelve su respuesta.
func Pedir(socket, orden string) (string, error) {
	conn, err := net.DialTimeout("unix", socket, plazo)
	if err != nil {
		return "", err
	}
	defer conn.Close()
	conn.SetDeadline(time.Now().Add(plazo))
	if _, err := io.WriteString(conn, orden+"\n"); err != nil {
		return "", err
	}
	linea, err := bufio.NewReader(conn).ReadString('\n')
	return strings.TrimSuffix(linea, "\n"), err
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

func pedirOk(socket, orden string) error {
	respuesta, err := Pedir(socket, orden)
	if err == nil && respuesta != "ok" {
		err = errors.New("el ayudante responde: " + respuesta)
	}
	return err
}
