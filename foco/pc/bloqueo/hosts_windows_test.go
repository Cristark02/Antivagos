package bloqueo

import (
	"os"
	"strings"
	"testing"
	"unicode/utf16"
)

func TestHostsDeWindowsQuedaIgualByteAByte(t *testing.T) {
	for nombre, original := range map[string]string{
		"CRLF":              "# Copyright\r\n127.0.0.1 localhost\r\n",
		"CRLF sin final":    "# Copyright\r\n127.0.0.1 localhost",
		"BOM":               "\ufeff127.0.0.1 localhost\r\n",
		"BOM sin final":     "\ufeff127.0.0.1 localhost",
		"solo BOM":          "\ufeff",
		"vacío":             "",
		"líneas en blanco":  "127.0.0.1 localhost\r\n\r\n",
		"acaba en retorno":  "127.0.0.1 localhost\r",
		"saltos mezclados":  "127.0.0.1 localhost\n::1 localhost\r\n",
		"página de códigos": "127.0.0.1 localhost # espa\xf1ol\r\n",
	} {
		h := nuevoHosts(t, original)
		aplicar(t, h)
		aplicar(t, h)
		if puesto := leer(t, h); !strings.HasPrefix(puesto, original) || !strings.Contains(puesto, "\n0.0.0.0 tiktok.com\n") {
			t.Errorf("%s: puesto = %q", nombre, puesto)
		}
		quitar(t, h)
		if queda := leer(t, h); queda != original {
			t.Errorf("%s: queda %q, se esperaba %q", nombre, queda, original)
		}
	}
}

// Un editor puede cambiar los saltos de todo el fichero durante el foco.
func TestQuitaElBloqueConLosSaltosCambiados(t *testing.T) {
	for _, original := range []string{"127.0.0.1 localhost\r\n", "127.0.0.1 localhost", ""} {
		h := nuevoHosts(t, original)
		aplicar(t, h)
		conCRLF := strings.ReplaceAll(strings.ReplaceAll(leer(t, h), "\r\n", "\n"), "\n", "\r\n")
		if err := os.WriteFile(h.Ruta, []byte(conCRLF), 0o644); err != nil {
			t.Fatal(err)
		}
		quitar(t, h)
		if queda := leer(t, h); queda != original {
			t.Errorf("queda %q, se esperaba %q", queda, original)
		}
	}
}

func TestEnUTF16NoEscribeYLoDice(t *testing.T) {
	var original strings.Builder
	for _, u := range utf16.Encode([]rune("\ufeff127.0.0.1 localhost\r\n")) {
		original.Write([]byte{byte(u), byte(u >> 8)})
	}
	h := nuevoHosts(t, original.String())
	if err := h.Aplicar(dominios); err == nil || !strings.Contains(err.Error(), "UTF-16") {
		t.Errorf("error = %v", err)
	}
	quitar(t, h) // no hay nada nuestro
	if leer(t, h) != original.String() {
		t.Error("ha escrito")
	}
}

func TestDeSoloLecturaNoEscribeYLoDice(t *testing.T) {
	h := nuevoHosts(t, "127.0.0.1 localhost\r\n")
	os.Chmod(h.Ruta, 0o444)
	defer os.Chmod(h.Ruta, 0o644)
	if h.Aplicar(dominios) == nil {
		t.Error("no da error")
	}
	quitar(t, h) // sin bloque no hace falta escribir
	if leer(t, h) != "127.0.0.1 localhost\r\n" {
		t.Error("ha escrito")
	}
}
