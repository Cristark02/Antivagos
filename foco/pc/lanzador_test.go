package main

import (
	"os"
	"strings"
	"testing"
)

const lanzador = "/usr/local/share/applications/app.foco.Ventana.desktop"

func TestElLanzadorSeInstalaYSeQuita(t *testing.T) {
	for _, guion := range []string{"install.sh", "uninstall.sh"} {
		salida, err := simular(t, guion, "--dry-run")
		if err != nil {
			t.Fatal(err, salida)
		}
		contiene(t, salida, lanzador)
	}
	datos, err := os.ReadFile("app.foco.Ventana.desktop")
	if err != nil {
		t.Fatal(err)
	}
	contiene(t, string(datos), "Exec=foco ventana\n", "Icon=app.foco.Pomodoro\n", "StartupWMClass=app.foco.Ventana\n")
	fuente, err := os.ReadFile("respaldo/ventana.py")
	if err != nil {
		t.Fatal(err)
	}
	contiene(t, string(fuente), `ID_VENTANA = "app.foco.Ventana"`) // si no, GNOME no une ventana e icono
}

// Reinstalar no puede tocar lo elegido en la ventana.
func TestReinstalarNoTocaLoElegido(t *testing.T) {
	salida, err := simular(t, "install.sh", "--dry-run")
	if err != nil {
		t.Fatal(err, salida)
	}
	if strings.Contains(salida, "elegidos") || strings.Contains(salida, "rm ") {
		t.Fatal(salida)
	}
}

// La versión es la misma que la del móvil, salvo el último número: hay arreglos solo para Linux.
func TestLaVersionEsLaDelMovil(t *testing.T) {
	datos, err := os.ReadFile("../../gradle/libs.versions.toml")
	if err != nil {
		t.Fatal(err)
	}
	contiene(t, string(datos), `app-versionName = "`+version[:strings.LastIndex(version, ".")+1])
}
