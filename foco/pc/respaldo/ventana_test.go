package respaldo

import (
	"context"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

// La ventana de verdad, en una pantalla que no se ve y con un foco de mentira que apunta lo que le piden.
func TestLaVentanaPideLoQueSePulsa(t *testing.T) { enLaVentana(t, "testdata/pulsar.py") }

// La guía rápida: sale una vez, se salta, se repite, dice lo que toca y no gasta cuando no se ve.
func TestLaGuiaDeLaVentana(t *testing.T) { enLaVentana(t, "testdata/guia.py") }

// enLaVentana ejecuta un guion detrás del programa de la ventana.
func enLaVentana(t *testing.T, fichero string) {
	pantalla, err := exec.LookPath("gtk4-broadwayd")
	if err != nil {
		t.Skip("falta gtk4-broadwayd (paquete libgtk-4-bin)")
	}
	casa, err := os.MkdirTemp("", "foco") // corta: la ruta de un socket tiene límite
	if err != nil {
		t.Fatal(err)
	}
	defer os.RemoveAll(casa)
	ctx, fin := context.WithTimeout(context.Background(), 50*time.Second)
	defer fin()
	entorno := append(os.Environ(), "HOME="+casa, "XDG_RUNTIME_DIR="+casa, "XDG_CONFIG_HOME="+casa, "XDG_DATA_HOME="+casa,
		"GDK_BACKEND=broadway", "BROADWAY_DISPLAY=:5", "GSETTINGS_BACKEND=memory", "GTK_A11Y=none")
	servidor := exec.CommandContext(ctx, pantalla, "--unixsocket="+filepath.Join(casa, "web"), ":5")
	servidor.Env = entorno
	if err := servidor.Start(); err != nil {
		t.Fatal(err)
	}
	defer func() { servidor.Process.Kill(); servidor.Wait() }()
	for i := 0; i < 100; i++ {
		if hay, _ := filepath.Glob(filepath.Join(casa, "broadway*.socket")); len(hay) > 0 {
			break
		}
		time.Sleep(50 * time.Millisecond)
	}
	guion, err := os.ReadFile(fichero)
	if err != nil {
		t.Fatal(err)
	}
	cmd := exec.CommandContext(ctx, python, "-I", "-c", ventana+textos+strings.Split(principal, "\nif __name__ ==")[0]+"\n"+string(guion))
	cmd.Env = entorno
	salida, err := cmd.CombinedOutput()
	if err != nil || !strings.Contains(string(salida), "TODO BIEN") {
		t.Fatal(fmt.Sprint(err, "\n", string(salida)))
	}
}
