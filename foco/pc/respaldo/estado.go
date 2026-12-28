package respaldo

import (
	"errors"
	"fmt"
	"io/fs"
	"os"
	"path/filepath"
	"slices"
	"time"

	"foco/bloqueo"
	"foco/focustimer"
	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

// Panel es lo que la ventana ve y puede cambiar del foco en marcha.
type Panel struct {
	Nodo         *sincro.Nodo
	Codigo       string
	Version      string
	Socket       string        // del ayudante
	Lista        string        // blocklist.json
	AjustesFT    string        // los de Focus Timer, para cuando está cerrado
	SinAviso     string        // si existe este fichero, no se avisa
	FalloBloqueo func() string // lo último que falló al bloquear, o nada
	HayRed       func() bool
	Ordenar      func(accion string) error // en Focus Timer
	PorActivar   func() bool               // si el ayudante aún no atiende a este usuario
}

// Con la ventana abierta se saluda cada 10 s: esto permite perder una respuesta.
const reciente = 25 * time.Second

type servicio struct {
	Panel
	conn *dbus.Conn
}

func (p Panel) publicar(conn *dbus.Conn) error {
	if err := conn.Export(servicio{p, conn}, Ruta, Nombre); err != nil {
		return err
	}
	r, err := conn.RequestName(Nombre, dbus.NameFlagDoNotQueue)
	if err == nil && r != dbus.RequestNameReplyPrimaryOwner {
		err = fmt.Errorf("ya hay otro %s en marcha", Nombre)
	}
	return err
}

// QR es el método de D-Bus. Quien puede llamarlo, un programa del usuario en su
// sesión, también puede leer el fichero del código: no revela nada nuevo.
func (s servicio) QR(tipo string) ([]byte, *dbus.Error) {
	imagen, err := QR(tipo, s.Nodo, s.Codigo)
	return imagen, fallo(err)
}

// Estado cuenta cómo va todo. Nunca lleva el código.
func (s servicio) Estado() (map[string]dbus.Variant, *dbus.Error) {
	e := s.Nodo.Estado()
	var abierto bool
	if err := s.conn.BusObject().Call("org.freedesktop.DBus.NameHasOwner", 0, focustimer.Nombre).Store(&abierto); err != nil {
		return nil, fallo(err)
	}
	corta, motivo := s.bloqueo()
	servicios, err := bloqueo.Servicios(s.Lista)
	if err != nil {
		corta, motivo = "fallo", err.Error()
	}
	if servicios == nil {
		servicios = []bloqueo.Servicio{}
	}
	ciclo, ciclos := 0, 0
	var viene focustimer.Plan
	switch {
	case e.Status == sincro.Stopped && abierto:
		viene = focustimer.Siguiente(s.conn)
	case e.Status == sincro.Stopped:
		viene = focustimer.Guardado(s.AjustesFT)
	case abierto:
		ciclo, ciclos = focustimer.Ciclo(s.conn)
	}
	hace, _ := s.Nodo.Oido()
	respuesta := map[string]dbus.Variant{}
	for clave, valor := range map[string]any{
		"modo": e.Mode, "estado": e.Status,
		"transcurrido_ms": e.Elapsed.Milliseconds(), "duracion_ms": e.Duration.Milliseconds(),
		"bloqueo": corta, "bloqueo_motivo": motivo,
		"movil": movil(s.Nodo), "movil_hace_s": int64(hace.Seconds()),
		"focus_timer": abierto, "ciclo": int64(ciclo), "ciclos": int64(ciclos), "red": s.HayRed(),
		"hechas": int64(viene.Hechas), "etapas": int64(viene.Etapas), "proxima_ms": viene.Dura.Milliseconds(),
		"servicios": servicios, "avisar": avisar(s.SinAviso), "version": s.Version,
	} {
		respuesta[clave] = dbus.MakeVariant(valor)
	}
	return respuesta, nil
}

// Buscar saluda al móvil, para saber si sigue ahí.
func (s servicio) Buscar() *dbus.Error {
	s.Nodo.Hola()
	return nil
}

// Elegir cambia si un servicio se bloquea. Las mismas reglas las impone el
// ayudante; aquí se cubre el momento en que el foco empieza y aún no lo sabe.
func (s servicio) Elegir(id string, activo bool) *dbus.Error {
	if !activo && bloqueo.DebeBloquear(s.Nodo.Estado()) {
		return fallo(errors.New("durante un foco no se puede quitar"))
	}
	return fallo(bloqueo.Elegir(s.Socket, id, activo))
}

// Temporizador hace en Focus Timer lo que se pulsa en la ventana. Lo que no toca
// se rechaza aquí: así nunca se arranca para nada.
func (s servicio) Temporizador(accion string) *dbus.Error {
	if !slices.Contains(focustimer.Acciones(s.Nodo.Estado().Status), accion) {
		return fallo(errors.New("ahora no se puede " + accion))
	}
	return fallo(s.Ordenar(accion))
}

// Avisar enciende o apaga el aviso «El móvil no contesta».
func (s servicio) Avisar(quiere bool) *dbus.Error { return fallo(fijarAviso(s.SinAviso, quiere)) }

func fallo(err error) *dbus.Error {
	if err == nil {
		return nil
	}
	return dbus.MakeFailedError(err)
}

// bloqueo dice si las redes están cortadas ahora: si, no, por_activar o fallo, con su motivo.
func (p Panel) bloqueo() (corta, motivo string) {
	if p.PorActivar != nil && p.PorActivar() {
		return "por_activar", ""
	}
	respuesta, err := bloqueo.Pedir(p.Socket, bloqueo.OrdenEstado)
	switch {
	case err != nil:
		return "fallo", "El servicio de bloqueo no está en marcha."
	case respuesta == "blocked":
		return "si", ""
	case respuesta != "unblocked":
		return "fallo", respuesta
	}
	if motivo := p.FalloBloqueo(); motivo != "" && bloqueo.DebeBloquear(p.Nodo.Estado()) {
		return "fallo", motivo
	}
	return "no", ""
}

func movil(n *sincro.Nodo) string {
	hace, oido := n.Oido()
	_, callado := n.SinRespuesta()
	switch {
	case callado:
		return "no_contesta"
	case !oido:
		return "nunca"
	case hace < reciente:
		return "conectado"
	}
	return "ausente"
}

func avisar(sinAviso string) bool {
	_, err := os.Stat(sinAviso)
	return err != nil
}

func fijarAviso(sinAviso string, quiere bool) error {
	if quiere {
		if err := os.Remove(sinAviso); !errors.Is(err, fs.ErrNotExist) {
			return err
		}
		return nil
	}
	if err := os.MkdirAll(filepath.Dir(sinAviso), 0o700); err != nil {
		return err
	}
	return os.WriteFile(sinAviso, nil, 0o600)
}
