package respaldo

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

// La pantalla que instala Focus Timer si falta, con un flatpak de mentira y sin ver el de verdad.
func TestLaPantallaQueInstalaFocusTimer(t *testing.T) {
	falso, err := os.ReadFile("testdata/flatpak-falso.sh")
	if err != nil {
		t.Fatal(err)
	}
	dir := t.TempDir()
	if err := os.WriteFile(filepath.Join(dir, "flatpak"), falso, 0o755); err != nil {
		t.Fatal(err)
	}
	t.Setenv("PATH", dir+":"+os.Getenv("PATH"))
	t.Setenv("XDG_DATA_DIRS", "/usr/share") // sin lo que tenga instalado quien prueba
	t.Setenv("FLATPAK_USER_DIR", "")
	t.Setenv("FLATPAK_SYSTEM_DIR", filepath.Join(dir, "sistema"))
	t.Setenv("FALSO_ORDENES", filepath.Join(dir, "ordenes"))
	enLaVentana(t, "testdata/instalar.py")
}

// Cuánto lleva, según lo que escribe flatpak.
func TestElAvanceDeLaInstalacion(t *testing.T) {
	for linea, quiero := range map[string]string{
		"Installing 1/2… ████ 57%  1.2 MB/s": "(1, 2, 57)",
		"Installing 2/2…  0%  0 bytes/s":     "(2, 2, 0)",
		"Installing 3/4…":                    "(3, 4, 0)",
		"Updating 1/3… ██ 100%":              "(1, 3, 100)",
		"Installing… ███ 40%":                "(1, 1, 40)", // cuando es una sola cosa
		"Looking for matches…":               "None",
		"    dri   dbus access [1]":          "None",
		" 1. org.gnome.Platform 51 < 300 MB": "None",
	} {
		if hay := strings.TrimSpace(conTextos(t, "\nprint(avance('"+linea+"'))")); hay != quiero {
			t.Errorf("%q: %s, se esperaba %s", linea, hay, quiero)
		}
	}
}

// Qué ha pasado, según el error de flatpak.
func TestLosFallosDeLaInstalacion(t *testing.T) {
	for salida, quiero := range map[string]string{
		"error: While fetching https://dl.flathub.org/repo/summary.idx: [6] Couldn't resolve host name": "sin_internet",
		"error: While pulling app/x from remote flathub: While fetching https://x: [28] Timeout":        "sin_internet",
		"error: Unable to load summary: Could not connect: Network is unreachable":                      "sin_internet",
		"error: Error resolving “dl.flathub.org”: Temporary failure in name resolution":                 "sin_internet",
		"error: Not enough disk space to complete this operation":                                       "sin_sitio",
		"error: min-free-space-size 500MB would be exceeded, at least 1 MB requested":                   "sin_sitio",
		"error: While fetching https://dl.flathub.org/x: Server returned status 404":                    "fallo",
		"": "fallo",
	} {
		if hay := strings.TrimSpace(conTextos(t, "\nprint(fallo_instalar(\"\"\""+salida+"\"\"\"))")); hay != quiero {
			t.Errorf("%q: %s, se esperaba %s", salida, hay, quiero)
		}
	}
}
