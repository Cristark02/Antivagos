package respaldo

import (
	"context"
	"log"
	"os"
	"path/filepath"
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const (
	avisos                     = "org.freedesktop.Notifications"
	rutaAvisos dbus.ObjectPath = "/org/freedesktop/Notifications"

	cadaRevision = 500 * time.Millisecond
	plazo        = 5 * time.Second

	nunca = "nunca" // la acción de no volver a avisar
)

// Servir ofrece el QR hasta que acabe ctx. Va en su propia conexión para no
// mezclar señales con las de Focus Timer.
func Servir(ctx context.Context, n *sincro.Nodo, codigo string) error {
	conn, err := dbus.ConnectSessionBus()
	if err != nil {
		return err
	}
	defer conn.Close()
	if err := publicar(conn, n, codigo); err != nil {
		return err
	}
	a := nuevoAviso(conn, abrirVentana)
	if dir, err := os.UserConfigDir(); err == nil {
		a.sinAviso = filepath.Join(dir, "foco", "sin-aviso")
	}
	return a.servir(ctx, n)
}

// aviso es la notificación «Mostrar QR». Solo hay una a la vez.
type aviso struct {
	conn     *dbus.Conn
	abrir    func(ficha string)
	sinAviso string // si existe este fichero, no se avisa

	id    uint32 // la que está a la vista, o 0
	rev   int64  // el cambio por el que se avisó, para no repetirlo
	ficha string // permiso de GNOME para que la ventana salga delante
}

func nuevoAviso(conn *dbus.Conn, abrir func(ficha string)) *aviso {
	return &aviso{conn: conn, abrir: abrir}
}

func (a *aviso) servir(ctx context.Context, n *sincro.Nodo) error {
	señales := make(chan *dbus.Signal, 16)
	a.conn.Signal(señales)
	if err := a.conn.AddMatchSignalContext(ctx, dbus.WithMatchObjectPath(rutaAvisos), dbus.WithMatchInterface(avisos)); err != nil {
		return err
	}
	reloj := time.NewTicker(cadaRevision)
	defer reloj.Stop()
	for {
		select {
		case <-ctx.Done():
			a.quitar()
			return nil
		case s, ok := <-señales:
			if !ok {
				return dbus.ErrClosed
			}
			a.señal(s)
		case <-reloj.C:
			a.revisar(n)
		}
	}
}

// revisar enseña o quita el aviso según haya contestado el móvil.
func (a *aviso) revisar(n *sincro.Nodo) {
	rev, si := n.SinRespuesta()
	if !si {
		a.quitar()
		return
	}
	if rev == a.rev {
		return
	}
	a.rev = rev // aunque falle: sin escritorio que avise, insistir no sirve
	if _, err := os.Stat(a.sinAviso); err == nil {
		return
	}
	err := a.llamar("Notify", "Foco", a.id, "phone", "El móvil no contesta",
		"Puedes pasarle el temporizador con un QR.",
		[]string{"default", "Mostrar QR", "qr", "Mostrar QR", nunca, "No volver a avisar"}, map[string]dbus.Variant{}, int32(-1)).Store(&a.id)
	if err != nil {
		log.Print("No se pudo avisar: ", err)
	}
}

func (a *aviso) quitar() {
	if a.id != 0 {
		a.llamar("CloseNotification", a.id)
		a.id = 0
	}
}

func (a *aviso) señal(s *dbus.Signal) {
	if len(s.Body) < 2 || a.id == 0 || s.Body[0] != a.id {
		return
	}
	switch s.Name {
	case avisos + ".ActivationToken": // llega justo antes que ActionInvoked
		a.ficha, _ = s.Body[1].(string)
	case avisos + ".ActionInvoked":
		if s.Body[1] == nunca {
			a.callar()
			return
		}
		a.abrir(a.ficha)
		a.ficha = ""
	case avisos + ".NotificationClosed":
		a.id = 0
	}
}

func (a *aviso) callar() {
	err := os.MkdirAll(filepath.Dir(a.sinAviso), 0o700)
	if err == nil {
		err = os.WriteFile(a.sinAviso, nil, 0o600)
	}
	if err != nil {
		log.Print("No se pudo guardar que no se avise: ", err)
		return
	}
	log.Print("No se avisará más. Para que vuelva, borra ", a.sinAviso)
}

func (a *aviso) llamar(metodo string, args ...any) *dbus.Call {
	ctx, fin := context.WithTimeout(context.Background(), plazo)
	defer fin()
	return a.conn.Object(avisos, rutaAvisos).CallWithContext(ctx, avisos+"."+metodo, 0, args...)
}
