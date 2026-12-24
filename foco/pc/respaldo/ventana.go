package respaldo

import (
	_ "embed"
	"fmt"
	"log"
	"os"
	"os/exec"
	"syscall"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

// Donde la ventana pide el QR al foco que está en marcha.
const (
	Nombre                 = "app.foco.Pomodoro"
	Ruta   dbus.ObjectPath = "/app/foco/Pomodoro"
)

// El del sistema: es el que tiene GTK, no el de pyenv y similares.
const python = "/usr/bin/python3"

//go:embed ventana.py
var ventana string

type servicio struct {
	nodo   *sincro.Nodo
	codigo string
}

// QR es el método de D-Bus. Quien puede llamarlo, un programa del usuario en su
// sesión, también puede leer el fichero del código: no revela nada nuevo.
func (s servicio) QR(tipo string) ([]byte, *dbus.Error) {
	imagen, err := QR(tipo, s.nodo, s.codigo)
	if err != nil {
		return nil, dbus.MakeFailedError(err)
	}
	return imagen, nil
}

func publicar(conn *dbus.Conn, n *sincro.Nodo, codigo string) error {
	if err := conn.Export(servicio{n, codigo}, Ruta, Nombre); err != nil {
		return err
	}
	r, err := conn.RequestName(Nombre, dbus.NameFlagDoNotQueue)
	if err == nil && r != dbus.RequestNameReplyPrimaryOwner {
		err = fmt.Errorf("ya hay otro %s en marcha", Nombre)
	}
	return err
}

// Ventana se convierte en la ventana del QR: si todo va bien, no vuelve.
func Ventana(tipo string) error {
	return fmt.Errorf("%s: %w", python,
		syscall.Exec(python, []string{python, "-I", "-c", ventana, tipo}, os.Environ()))
}

func abrirVentana(ficha string) {
	foco, err := os.Executable()
	if err == nil {
		orden := ordenVentana(foco, ficha)
		err = exec.Command(orden[0], orden[1:]...).Run()
	}
	if err != nil {
		log.Print("No se pudo abrir la ventana del QR: ", err)
	}
}

// ordenVentana la abre como unidad aparte: con el entorno gráfico de la sesión,
// que foco.service puede no tener, y sin que un reinicio de foco la cierre.
func ordenVentana(foco, ficha string) []string {
	orden := []string{"systemd-run", "--user", "--collect", "--quiet"}
	if ficha != "" {
		orden = append(orden, "--setenv=XDG_ACTIVATION_TOKEN="+ficha)
	}
	return append(orden, "--", foco, "qr")
}
