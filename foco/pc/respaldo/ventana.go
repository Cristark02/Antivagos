package respaldo

import (
	_ "embed"
	"fmt"
	"log"
	"os"
	"os/exec"
	"syscall"

	"github.com/godbus/dbus/v5"
)

// Donde la ventana pide el QR al foco que está en marcha.
const (
	Nombre                 = "app.foco.Pomodoro"
	Ruta   dbus.ObjectPath = "/app/foco/Pomodoro"
)

// El del sistema: es el que tiene GTK, no el de pyenv y similares.
const python = "/usr/bin/python3"

// Los trozos de un mismo programa, en este orden.
var (
	//go:embed ventana.py
	ventana string
	//go:embed textos.py
	textos string
	//go:embed marca.py
	marca string
	//go:embed principal.py
	principal string
)

func init() { principal = marca + principal }

// Ventana se convierte en la principal o en la de un QR: si todo va bien, no vuelve.
func Ventana(tipo string) error {
	return fmt.Errorf("%s: %w", python,
		syscall.Exec(python, []string{python, "-I", "-c", ventana + textos + principal, tipo}, os.Environ()))
}

// ArrancarServicio deja foco en marcha, ahora y en cada sesión: con el paquete,
// abrir la ventana es lo primero que se hace. Si falla, lo cuenta la ventana.
func ArrancarServicio() {
	exec.Command("systemctl", "--user", "enable", "--now", "foco.service").Run()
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
