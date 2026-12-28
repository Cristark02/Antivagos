// Package sincro lleva los mensajes y las reglas de sincronización entre equipos.
// El formato está en foco/docs/arquitectura.md.
package sincro

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"strconv"
	"strings"
)

const (
	TipoState = "state"
	TipoHello = "hello"
	TipoAck   = "ack"

	Focus      = "focus"
	ShortBreak = "short_break"
	LongBreak  = "long_break"

	Stopped = "stopped"
	Running = "running"
	Paused  = "paused"
)

// Los dos únicos mensajes sin firma: los usa el móvil para encontrar el
// ordenador antes de tener el código. No llevan ningún dato.
const (
	buscan = `{"type":"find"}`
	aqui   = `{"type":"here"}`
)

// Mensaje es lo que viaja por la red. Los números son punteros porque
// un campo ausente se firma distinto que un cero.
type Mensaje struct {
	Type       string `json:"type"`
	Rev        *int64 `json:"rev,omitempty"`
	Device     string `json:"device"`
	Mode       string `json:"mode,omitempty"`
	Status     string `json:"status,omitempty"`
	ElapsedMs  *int64 `json:"elapsed_ms,omitempty"`
	DurationMs *int64 `json:"duration_ms,omitempty"`
	MAC        string `json:"mac"`
}

var errInvalido = errors.New("mensaje no válido")

func num(n int64) *int64 { return &n }

func texto(n *int64) string {
	if n == nil {
		return ""
	}
	return strconv.FormatInt(*n, 10)
}

func (m Mensaje) canonico() string {
	return strings.Join([]string{m.Type, texto(m.Rev), m.Device, m.Mode, m.Status,
		texto(m.ElapsedMs), texto(m.DurationMs)}, "|")
}

func (m Mensaje) mac(clave string) string {
	h := hmac.New(sha256.New, []byte(clave))
	h.Write([]byte(m.canonico()))
	return hex.EncodeToString(h.Sum(nil))
}

// Firmar devuelve el mensaje en JSON con su MAC.
func (m Mensaje) Firmar(clave string) []byte {
	m.MAC = m.mac(clave)
	datos, _ := json.Marshal(m) // solo cadenas y enteros: no puede fallar
	return datos
}

// Abrir lee un mensaje y lo rechaza si está roto, incompleto o mal firmado.
func Abrir(datos []byte, clave string) (Mensaje, error) {
	var m Mensaje
	if err := json.Unmarshal(datos, &m); err != nil {
		return Mensaje{}, err
	}
	if !hmac.Equal([]byte(m.MAC), []byte(m.mac(clave))) || !m.completo() {
		return Mensaje{}, errInvalido
	}
	return m, nil
}

func (m Mensaje) completo() bool {
	natural := func(n *int64) bool { return n != nil && *n >= 0 }
	// Una barra en device haría ambigua la cadena firmada.
	if m.Device == "" || strings.Contains(m.Device, "|") {
		return false
	}
	switch m.Type {
	case TipoHello:
		return true
	case TipoAck:
		return natural(m.Rev)
	case TipoState:
		switch m.Mode {
		case Focus, ShortBreak, LongBreak:
		default:
			return false
		}
		switch m.Status {
		case Stopped, Running, Paused:
		default:
			return false
		}
		return natural(m.Rev) && natural(m.ElapsedMs) && natural(m.DurationMs)
	}
	return false
}
