package main

import (
	"os"
	"path/filepath"
	"testing"
)

func TestHelperLimpiarQuitaElBloqueYSale(t *testing.T) {
	ruta := filepath.Join(t.TempDir(), "hosts")
	os.WriteFile(ruta, []byte("127.0.0.1 localhost\n# >>> foco >>>\n0.0.0.0 a.com\n# <<< foco <<<\n"), 0o644)
	if err := ayudar([]string{"--limpiar", "--hosts", ruta}); err != nil {
		t.Fatal(err)
	}
	if queda, _ := os.ReadFile(ruta); string(queda) != "127.0.0.1 localhost\n" {
		t.Fatalf("queda %q", queda)
	}
}

func TestHelperExigeUsuario(t *testing.T) {
	if ayudar([]string{"--hosts", filepath.Join(t.TempDir(), "hosts")}) == nil {
		t.Fatal("arranca sin saber a quién atender")
	}
}
