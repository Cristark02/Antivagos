package bloqueo

import (
	"io"
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
)

var dominios = []string{"tiktok.com", "www.tiktok.com"}

var originales = map[string]string{
	"normal":             "127.0.0.1\tlocalhost\n# mío\n::1 ip6-localhost\n",
	"sin fin de línea":   "127.0.0.1 localhost",
	"vacío":              "",
	"líneas en blanco":   "127.0.0.1 localhost\n\n\n",
	"comentario a secas": "127.0.0.1 localhost\n#",
}

func nuevoHosts(t *testing.T, contenido string) Hosts {
	t.Helper()
	ruta := filepath.Join(t.TempDir(), "hosts")
	if err := os.WriteFile(ruta, []byte(contenido), 0o644); err != nil {
		t.Fatal(err)
	}
	return Hosts{ruta}
}

func leer(t *testing.T, h Hosts) string {
	t.Helper()
	datos, err := os.ReadFile(h.Ruta)
	if err != nil {
		t.Fatal(err)
	}
	return string(datos)
}

func aplicar(t *testing.T, h Hosts) {
	t.Helper()
	if err := h.Aplicar(dominios); err != nil {
		t.Fatal(err)
	}
}

func quitar(t *testing.T, h Hosts) {
	t.Helper()
	if err := h.Quitar(); err != nil {
		t.Fatal(err)
	}
}

func TestAplicarAñadeElBloqueSinTocarElResto(t *testing.T) {
	for nombre, original := range originales {
		h := nuevoHosts(t, original)
		aplicar(t, h)
		una := leer(t, h)
		if !strings.HasPrefix(una, original) {
			t.Errorf("%s: se ha tocado el resto: %q", nombre, una)
		}
		lineas := strings.Split(una, "\n")
		for _, l := range []string{"0.0.0.0 tiktok.com", ":: tiktok.com", "0.0.0.0 www.tiktok.com", ":: www.tiktok.com"} {
			if !slices.Contains(lineas, l) {
				t.Errorf("%s: falta la línea %q en %q", nombre, l, una)
			}
		}
		aplicar(t, h)
		if dos := leer(t, h); dos != una {
			t.Errorf("%s: aplicar dos veces cambia: %q", nombre, dos)
		}
		if si, err := h.Bloqueado(); err != nil || !si {
			t.Errorf("%s: Bloqueado = %v, %v", nombre, si, err)
		}
	}
}

func TestQuitarLoDejaIdentico(t *testing.T) {
	for nombre, original := range originales {
		h := nuevoHosts(t, original)
		quitar(t, h) // sin bloque no hace nada
		aplicar(t, h)
		quitar(t, h)
		if queda := leer(t, h); queda != original {
			t.Errorf("%s: queda %q, se esperaba %q", nombre, queda, original)
		}
		if si, err := h.Bloqueado(); err != nil || si {
			t.Errorf("%s: Bloqueado = %v, %v", nombre, si, err)
		}
	}
}

func TestLoAñadidoDespuesDelBloqueSeConserva(t *testing.T) {
	for nombre, original := range originales {
		h := nuevoHosts(t, original)
		aplicar(t, h)
		conExtra := leer(t, h) + "10.0.0.1 impresora\n"
		if err := os.WriteFile(h.Ruta, []byte(conExtra), 0o644); err != nil {
			t.Fatal(err)
		}
		quitar(t, h)
		queda := leer(t, h)
		if !strings.HasPrefix(queda, original) || !slices.Contains(strings.Split(queda, "\n"), "10.0.0.1 impresora") || strings.Contains(queda, "tiktok") {
			t.Errorf("%s: queda %q", nombre, queda)
		}
	}
}

// Un corte puede dejar el fichero acabado en cualquier byte del bloque.
func TestRecuperaUnBloqueAMedias(t *testing.T) {
	for nombre, original := range originales {
		h := nuevoHosts(t, original)
		aplicar(t, h)
		entero := leer(t, h)
		// Hasta "# >>> " no se distingue de un comentario del usuario.
		desde := strings.Index(entero, "# >>> foco") + len("# >>> ")
		for corte := desde; corte < len(entero); corte++ {
			h := nuevoHosts(t, entero[:corte])
			aplicar(t, h)
			if queda := leer(t, h); queda != entero {
				// Si el corte se llevó la marca de «sin fin de línea», no hay
				// forma de saberlo: basta con que solo sobre ese salto.
				if strings.HasSuffix(original, "\n") || original == "" || !strings.HasPrefix(queda, original+"\n") {
					t.Fatalf("%s, corte %d (%q): al aplicar queda %q", nombre, corte, entero[:corte], queda)
				}
			}
			h = nuevoHosts(t, entero[:corte])
			quitar(t, h)
			if queda := leer(t, h); queda != original && queda != original+"\n" {
				t.Fatalf("%s, corte %d (%q): al quitar queda %q", nombre, corte, entero[:corte], queda)
			}
		}
	}
}

func TestUnBloqueAMediasNoSeLlevaLineasAjenas(t *testing.T) {
	h := nuevoHosts(t, "127.0.0.1 localhost\n")
	aplicar(t, h)
	entero := leer(t, h)
	sinFinal := entero[:strings.Index(entero, "# <<<")]
	if err := os.WriteFile(h.Ruta, []byte(sinFinal+"10.0.0.1 impresora\n"), 0o644); err != nil {
		t.Fatal(err)
	}
	quitar(t, h)
	if queda := leer(t, h); queda != "127.0.0.1 localhost\n10.0.0.1 impresora\n" {
		t.Fatalf("queda %q", queda)
	}
}

func TestEscribeSobreElMismoFichero(t *testing.T) {
	h := nuevoHosts(t, "127.0.0.1 localhost\n")
	antes, _ := os.Stat(h.Ruta)
	abierto, err := os.Open(h.Ruta)
	if err != nil {
		t.Fatal(err)
	}
	defer abierto.Close()
	for _, paso := range []func(*testing.T, Hosts){aplicar, quitar, aplicar} {
		paso(t, h)
		despues, err := os.Stat(h.Ruta)
		if err != nil || !os.SameFile(antes, despues) {
			t.Fatalf("se ha reemplazado el fichero (%v)", err)
		}
		abierto.Seek(0, io.SeekStart)
		if visto, _ := io.ReadAll(abierto); string(visto) != leer(t, h) {
			t.Fatalf("quien lo tenía abierto ve %q", visto)
		}
	}
}

func TestRechazaDominiosRaros(t *testing.T) {
	h := nuevoHosts(t, "127.0.0.1 localhost\n")
	for _, malo := range []string{"", "a b", "a.com\n1.2.3.4 banco.es", "#x", "localhost"} {
		if err := h.Aplicar([]string{malo}); err == nil {
			t.Errorf("acepta %q", malo)
		}
	}
	if leer(t, h) != "127.0.0.1 localhost\n" {
		t.Fatal("ha escrito algo")
	}
}
