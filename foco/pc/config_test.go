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

// El nombre que se ve ha cambiado; el de dentro no, o la versión nueva no encontraría lo guardado.
func TestLoGuardadoPorLaVersionAnteriorSeEncuentra(t *testing.T) {
	casa := t.TempDir()
	t.Setenv("HOME", casa)
	t.Setenv("XDG_CONFIG_HOME", "")
	t.Setenv("XDG_STATE_HOME", "")
	t.Setenv("FOCO_CODIGO", "")
	for ruta, texto := range map[string]string{
		".config/foco/codigo":   "AAAA-BBBB-CCCC-DDDD\n",
		".local/state/foco/rev": "41\n",
	} {
		ruta = filepath.Join(casa, ruta)
		if err := os.MkdirAll(filepath.Dir(ruta), 0o700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(ruta, []byte(texto), 0o600); err != nil {
			t.Fatal(err)
		}
	}
	if codigo, err := codigoDeSiempre(); err != nil || codigo != "AAAA-BBBB-CCCC-DDDD" {
		t.Errorf("código %q, %v: habría que emparejar otra vez", codigo, err)
	}
	ruta, err := rutaRev()
	if rev := leerRev(ruta); err != nil || rev != 41 {
		t.Errorf("rev %d, %v", rev, err)
	}
	if listaBloqueo != "/etc/foco/blocklist.json" || usuarioAyudante != "/etc/foco/usuario" {
		t.Errorf("los servicios elegidos o el permiso cambian de sitio: %s, %s", listaBloqueo, usuarioAyudante)
	}
}
