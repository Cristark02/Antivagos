package main

import (
	"net/url"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
)

const raizRepo = "../.."

func leerDoc(t *testing.T, ruta string) string {
	t.Helper()
	datos, err := os.ReadFile(filepath.Join(raizRepo, ruta))
	if err != nil {
		t.Fatal(err)
	}
	return string(datos)
}

var (
	enlaceMd = regexp.MustCompile(`\]\(([^)\s]+)\)|(?:src|href)="([^"]+)"`)
	titulo   = regexp.MustCompile(`(?m)^#+ +(.+)$`)
	noAncla  = regexp.MustCompile(`[^\p{L}\p{N} _-]`)
)

// anclas da las que GitHub pone a cada título.
func anclas(texto string) map[string]bool {
	todas := map[string]bool{}
	for _, m := range titulo.FindAllStringSubmatch(texto, -1) {
		limpio := noAncla.ReplaceAllString(strings.ToLower(m[1]), "")
		todas[strings.ReplaceAll(limpio, " ", "-")] = true
	}
	return todas
}

func TestLosEnlacesInternosNoEstanRotos(t *testing.T) {
	for _, doc := range []string{"README.md", "PRIVACY.md", "CREDITS.md", "PRUEBAS.md"} {
		texto := leerDoc(t, doc)
		for _, m := range enlaceMd.FindAllStringSubmatch(texto, -1) {
			enlace := m[1] + m[2]
			if strings.Contains(enlace, "://") {
				continue
			}
			ruta, ancla, _ := strings.Cut(enlace, "#")
			destino := texto
			if ruta != "" {
				ruta, _ = url.PathUnescape(ruta)
				if _, err := os.Stat(filepath.Join(raizRepo, ruta)); err != nil {
					t.Errorf("%s: enlace roto: %s", doc, enlace)
					continue
				}
				if ancla != "" {
					destino = leerDoc(t, ruta)
				}
			}
			if ancla != "" && !anclas(destino)[ancla] {
				t.Errorf("%s: no existe el apartado de %s", doc, enlace)
			}
		}
	}
}

// El aviso va palabra por palabra, al final del todo.
func TestElLeemeLlevaElAvisoTalCual(t *testing.T) {
	_, cita, hay := strings.Cut(leerDoc(t, "foco/docs/bloques/13.md"), "> ### Aviso")
	if !hay {
		t.Fatal("no encuentro el aviso en 13.md")
	}
	var lineas []string
	for _, linea := range strings.Split("> ### Aviso"+cita, "\n") {
		if !strings.HasPrefix(linea, ">") {
			break
		}
		lineas = append(lineas, strings.TrimPrefix(strings.TrimPrefix(linea, ">"), " "))
	}
	if len(lineas) < 9 {
		t.Fatalf("el aviso de 13.md sale cortado: %q", lineas)
	}
	leeme, aviso := strings.TrimSpace(leerDoc(t, "README.md")), strings.TrimSpace(strings.Join(lineas, "\n"))
	if !strings.Contains(leeme, aviso) {
		t.Fatal("el README no lleva el aviso tal cual")
	}
	if !strings.HasSuffix(leeme, aviso) {
		t.Error("el aviso no va al final del todo")
	}
}

// Los ficheros que se descargan llevan la versión en el nombre.
func TestElLeemeNombraLosFicherosDeEstaVersion(t *testing.T) {
	version := regexp.MustCompile(`(?m)^app-versionName = "(.+)"`).FindStringSubmatch(leerDoc(t, "gradle/libs.versions.toml"))
	if version == nil {
		t.Fatal("no encuentro la versión")
	}
	leeme := leerDoc(t, "README.md")
	for _, forma := range []string{`foco_([\d.]+)_amd64\.deb`, `Antivagos-([\d.]+)-setup\.exe`} {
		nombres := regexp.MustCompile(forma).FindAllStringSubmatch(leeme, -1)
		if len(nombres) == 0 {
			t.Errorf("no nombra %s", forma)
		}
		for _, n := range nombres {
			if n[1] != version[1] {
				t.Errorf("%s no es de la %s", n[0], version[1])
			}
		}
	}
}
