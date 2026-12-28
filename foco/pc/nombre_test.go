package main

import (
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
)

const (
	nombreApp   = "Antivagos"
	repositorio = "https://github.com/Cristark02/" + nombreApp
)

// Lo que se ve de la app. En el código solo cuentan las líneas que no son comentarios.
var visibles = []string{
	"README.md", "PRIVACY.md", "CREDITS.md", "PRUEBAS.md", "foco/docs/*.md",
	"fastlane/metadata/android/*/*.txt", "fastlane/metadata/android/*/changelogs/*.txt",
	"shared/src/commonMain/composeResources/values*/*.xml",
	"shared/src/androidMain/kotlin/org/nsh07/pomodoro/data/AndroidBackupRestoreManager.kt",
	"shared/src/commonMain/kotlin/org/nsh07/pomodoro/foco/Enlaces.kt",
	"androidApp/src/main/java/org/nsh07/pomodoro/foco/*.kt",
	"foco/marca/*.svg", "foco/pc/*.desktop", "foco/pc/*.sh", "foco/pc/*.go", "foco/pc/focustimer/*.go",
	"foco/pc/respaldo/*.go", "foco/pc/respaldo/*.py", "foco/pc/paquete/*",
	"foco/pc/iconos/hicolor/*/apps/*.svg", "foco/vectors/*.json", "scripts/paquete.sh", "scripts/publicar-apk.sh",
}

var (
	comentario = regexp.MustCompile(`^\s*(#|//|/\*|\*|<!--)`)
	// «Foco» sigue siendo la fase; en los registros de Android es una etiqueta interna.
	esLaFase = regexp.MustCompile(`"(focus|foco)": "Foco"|\bFoco (en pausa|acabado|por empezar|sin límite)|name="focus">Foco<|Log\.\w\("Foco"`)
	palabra  = regexp.MustCompile(`\bFoco\b`)
)

func TestLaAppSeLlamaAntivagosEnTodoLoQueSeVe(t *testing.T) {
	for _, patron := range visibles {
		rutas, _ := filepath.Glob(filepath.Join(raizRepo, patron))
		if len(rutas) == 0 {
			t.Errorf("no hay nada en %s", patron)
		}
		for _, ruta := range rutas {
			if strings.HasSuffix(ruta, "_test.go") {
				continue
			}
			datos, err := os.ReadFile(ruta)
			if err != nil {
				t.Fatal(err)
			}
			esDoc := strings.HasSuffix(ruta, ".md")
			for n, linea := range strings.Split(string(datos), "\n") {
				if !esDoc && comentario.MatchString(linea) {
					continue
				}
				if palabra.MatchString(esLaFase.ReplaceAllString(linea, "")) {
					t.Errorf("%s:%d: %.120s", ruta, n+1, linea)
				}
				if strings.Contains(linea, "Cristark02/Tomato") {
					t.Errorf("%s:%d: enlace al nombre anterior", ruta, n+1)
				}
			}
		}
	}
	contiene(t, leerDoc(t, "README.md"), "\n# "+nombreApp+"\n", repositorio)
	contiene(t, leerDoc(t, "foco/pc/app.foco.Ventana.desktop"), "\nName="+nombreApp+"\n")
	contiene(t, leerDoc(t, "foco/pc/respaldo/principal.py"), `CODIGO_FUENTE = "`+repositorio+`"`)
	contiene(t, leerDoc(t, "shared/src/commonMain/kotlin/org/nsh07/pomodoro/foco/Enlaces.kt"), `"`+repositorio+`"`)
}

// Con otro nombre interno habría que emparejar de nuevo y se perderían los ajustes.
func TestLosIdentificadoresInternosNoCambian(t *testing.T) {
	for doc, quiero := range map[string]string{
		"androidApp/build.gradle.kts":             `applicationId = "app.foco.pomodoro"`,
		"androidApp/src/main/AndroidManifest.xml": `android:scheme="foco"`,
		"foco/pc/paquete/control":                 "Package: foco\n",
		"foco/pc/app.foco.Ventana.desktop":        "Icon=app.foco.Pomodoro",
		"foco/pc/respaldo/ventana.go":             `"app.foco.Pomodoro"`,
	} {
		contiene(t, leerDoc(t, doc), quiero)
	}
}
