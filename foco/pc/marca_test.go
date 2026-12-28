package main

import (
	"os"
	"path/filepath"
	"testing"
)

// Que los iconos salgan del maestro lo comprueba «generar.py --comprobar» (scripts/test.sh marca).
func TestElLogoEsElNuevoYNoQuedaElAnterior(t *testing.T) {
	maestro := leerDoc(t, "foco/marca/antivagos.svg")
	if leerDoc(t, "foco/pc/iconos/hicolor/scalable/apps/app.foco.Pomodoro.svg") != maestro {
		t.Error("el icono de Linux no es el maestro")
	}
	if _, err := os.Stat(filepath.Join(raizRepo, "foco/marca/foco.svg")); err == nil {
		t.Error("sigue el logo anterior")
	}
	contiene(t, leerDoc(t, "README.md"), `<img src="foco/marca/antivagos.svg"`)
	contiene(t, leerDoc(t, "androidApp/src/main/res/values/ic_launcher_background.xml"), "#17423A")
}
