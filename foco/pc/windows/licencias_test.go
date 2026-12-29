//go:build windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
)

// El índice y los textos van a la par: ni enlaces rotos ni textos sin citar.
func TestLicenciasCitadas(t *testing.T) {
	indice, err := os.ReadFile(`licencias\LEEME.md`)
	if err != nil {
		t.Fatal(err)
	}
	citados := map[string]bool{"LEEME.md": true}
	for _, m := range regexp.MustCompile(`\]\(([^):]+)\)`).FindAllStringSubmatch(string(indice), -1) {
		citados[m[1]] = true
		if m[1] == "../LICENSE.txt" || strings.HasPrefix(m[1], "../runtime/") {
			continue // solo están en el instalador
		}
		if d, err := os.Stat(filepath.Join("licencias", m[1])); err != nil || d.Size() == 0 {
			t.Errorf("LEEME.md cita %s, que no está", m[1])
		}
	}
	filepath.WalkDir("licencias", func(ruta string, d os.DirEntry, err error) error {
		if err != nil {
			t.Fatal(err)
		}
		if nombre, _ := filepath.Rel("licencias", ruta); !d.IsDir() && !citados[filepath.ToSlash(nombre)] {
			t.Errorf("LEEME.md no cita %s", nombre)
		}
		return nil
	})
}

// Una biblioteca nueva no entra en el instalador sin apuntar su licencia.
func TestBibliotecaSinLicencia(t *testing.T) {
	d := t.TempDir()
	os.MkdirAll(d+`\app`, 0o755)
	os.MkdirAll(d+`\licencias`, 0o755)
	indice, err := os.ReadFile(`licencias\LEEME.md`)
	if err != nil {
		t.Fatal(err)
	}
	os.WriteFile(d+`\licencias\LEEME.md`, indice, 0o644)
	for _, jar := range []string{"jna-5.19.1-cf327da3e9cf5a5d77c8a4354032929.jar", "jnadie-1.0-cf327da3e9cf5a5d77c8a4354032929.jar"} {
		os.WriteFile(d+`\app\`+jar, []byte("jar"), 0o644)
	}
	out, _ := exec.Command("python", `..\..\..\scripts\comprobar-instalador.py`, d).CombinedOutput()
	if !strings.Contains(string(out), "app/jnadie-1.0-cf327da3e9cf5a5d77c8a4354032929.jar: sin licencia") {
		t.Errorf("no avisa de la biblioteca sin licencia: %s", out)
	}
	if strings.Contains(string(out), "app/jna-5.19.1") {
		t.Errorf("se queja de una que sí la tiene: %s", out)
	}
}
