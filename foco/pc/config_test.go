package main

import (
	"os"
	"path/filepath"
	"testing"
)

func TestElCodigoSaleDeLaConfiguracion(t *testing.T) {
	dir := t.TempDir()
	t.Setenv("XDG_CONFIG_HOME", dir)
	t.Setenv("FOCO_CODIGO", "")
	if _, err := leerCodigo(); err == nil {
		t.Fatal("sin código no da error")
	}
	os.MkdirAll(filepath.Join(dir, "foco"), 0o700)
	os.WriteFile(filepath.Join(dir, "foco", "codigo"), []byte("ABCD-EFGH-IJKL-MNOP\n"), 0o600)
	if c, err := leerCodigo(); err != nil || c != "ABCD-EFGH-IJKL-MNOP" {
		t.Fatalf("código = %q, %v", c, err)
	}
	t.Setenv("FOCO_CODIGO", "prueba")
	if c, _ := leerCodigo(); c != "prueba" {
		t.Fatalf("código = %q", c)
	}
}

func TestElRevSeGuarda(t *testing.T) {
	ruta := filepath.Join(t.TempDir(), "nuevo", "rev")
	if r := leerRev(ruta); r != 0 {
		t.Fatalf("sin fichero, rev = %d", r)
	}
	if err := guardarRev(ruta, 42); err != nil {
		t.Fatal(err)
	}
	if r := leerRev(ruta); r != 42 {
		t.Fatalf("rev = %d", r)
	}
	for _, roto := range []string{"", "x", "-3"} {
		os.WriteFile(ruta, []byte(roto), 0o600)
		if r := leerRev(ruta); r != 0 {
			t.Errorf("con %q, rev = %d", roto, r)
		}
	}
}
