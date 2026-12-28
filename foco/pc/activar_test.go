package main

import (
	"errors"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"testing"

	"foco/respaldo"
)

func TestElPrimerArranqueCreaElCodigo(t *testing.T) {
	dir := t.TempDir()
	t.Setenv("XDG_CONFIG_HOME", dir)
	t.Setenv("FOCO_CODIGO", "")
	codigo, err := codigoDeSiempre()
	if err != nil {
		t.Fatal(err)
	}
	if !regexp.MustCompile(`^[A-Z2-7]{4}(-[A-Z2-7]{4}){3}$`).MatchString(codigo) {
		t.Fatal("el código no tiene la forma que espera el móvil")
	}
	ruta := filepath.Join(dir, "foco", "codigo")
	info, err := os.Stat(ruta)
	if err != nil || info.Mode().Perm() != 0o600 {
		t.Fatalf("permisos: %v, %v", info, err)
	}
	if info, _ := os.Stat(filepath.Dir(ruta)); info.Mode().Perm() != 0o700 {
		t.Fatalf("carpeta: %v", info.Mode())
	}
	if otra, err := codigoDeSiempre(); err != nil || otra != codigo {
		t.Fatal("el segundo arranque cambia el código")
	}
	if quedan, _ := os.ReadDir(filepath.Dir(ruta)); len(quedan) != 1 {
		t.Fatal("deja restos: ", quedan)
	}
	// Vacío, por un corte al escribir: vale como si no estuviera.
	os.WriteFile(ruta, nil, 0o600)
	if otra, err := codigoDeSiempre(); err != nil || otra == "" || otra == codigo {
		t.Fatal("no repone un código vacío: ", err)
	}
}

// Si no se puede leer, hay que decirlo: cambiarlo desemparejaría el móvil.
func TestUnCodigoIlegibleNoSeCambia(t *testing.T) {
	dir := t.TempDir()
	t.Setenv("XDG_CONFIG_HOME", dir)
	t.Setenv("FOCO_CODIGO", "")
	ruta := filepath.Join(dir, "foco", "codigo")
	os.MkdirAll(ruta, 0o700) // una carpeta: falla también como root
	if _, err := codigoDeSiempre(); err == nil {
		t.Fatal("no da error")
	}
	if info, err := os.Stat(ruta); err != nil || !info.IsDir() {
		t.Fatal("lo ha tocado")
	}
}

func TestActivarGuardaQuienLoPide(t *testing.T) {
	dir := filepath.Join(t.TempDir(), "foco")
	fichero := filepath.Join(dir, "usuario")
	reinicios := 0
	bien := func() error { reinicios++; return nil }
	for _, malo := range []string{"", "0", "-1", "root", "1000\nX=1", "1000 "} {
		if activar(malo, fichero, bien) == nil {
			t.Errorf("acepta %q", malo)
		}
	}
	if _, err := os.Stat(fichero); err == nil || reinicios != 0 {
		t.Fatal("ha activado algo")
	}
	for _, uid := range []string{"1000", "1001"} { // el último que lo pide se lo queda
		if err := activar(uid, fichero, bien); err != nil {
			t.Fatal(err)
		}
		datos, _ := os.ReadFile(fichero)
		if string(datos) != "FOCO_UID="+uid+"\n" {
			t.Fatalf("fichero = %q", datos)
		}
	}
	if info, _ := os.Stat(fichero); info.Mode().Perm() != 0o644 {
		t.Fatal(info.Mode()) // la ventana lo lee como usuario
	}
	if reinicios != 2 {
		t.Fatal("reinicios = ", reinicios)
	}
	if activar("1000", fichero, func() error { return errors.New("no arranca") }) == nil {
		t.Fatal("calla que el servicio no arranca")
	}
}

func TestCuandoHaceFaltaActivar(t *testing.T) {
	dir := t.TempDir()
	paquete, aMano, usuario := filepath.Join(dir, "p"), filepath.Join(dir, "m"), filepath.Join(dir, "u")
	prueba := func(cuando string, quiero bool) {
		t.Helper()
		if hay := porActivar(paquete, aMano, usuario, 1000); hay != quiero {
			t.Errorf("%s: %v", cuando, hay)
		}
	}
	prueba("sin nada instalado", false)
	os.WriteFile(paquete, nil, 0o644)
	prueba("recién instalado el paquete", true)
	os.WriteFile(usuario, []byte("FOCO_UID=1001\n"), 0o644)
	prueba("activado para otro", true)
	os.WriteFile(usuario, []byte("FOCO_UID=1000\n"), 0o644)
	prueba("activado", false)
	os.Remove(usuario)
	os.WriteFile(aMano, nil, 0o644)
	prueba("con install.sh", false)
}

// La ventana es lo primero que se abre tras instalar: deja el servicio en marcha.
func TestLaVentanaArrancaElServicio(t *testing.T) {
	falsas := t.TempDir()
	marca := filepath.Join(falsas, "llamadas")
	os.WriteFile(filepath.Join(falsas, "systemctl"), []byte("#!/bin/sh\necho \"$@\" >>"+marca+"\nexit 1\n"), 0o755)
	t.Setenv("PATH", falsas+":/usr/bin:/bin")
	respaldo.ArrancarServicio() // aunque falle, la ventana se abre y lo cuenta
	datos, _ := os.ReadFile(marca)
	if strings.TrimSpace(string(datos)) != "--user enable --now foco.service" {
		t.Fatalf("llamadas = %q", datos)
	}
}

// «foco activar» solo sabe para quién es por pkexec, y sin él no hace nada.
func TestActivarExigePkexec(t *testing.T) {
	cmd := exec.Command("go", "run", ".", "activar")
	cmd.Env = append(os.Environ(), "PKEXEC_UID=", "PATH="+t.TempDir()+":"+os.Getenv("PATH"))
	if salida, err := cmd.CombinedOutput(); err == nil || !strings.Contains(string(salida), "pkexec") {
		t.Fatalf("%v: %s (uid %s)", err, salida, strconv.Itoa(os.Getuid()))
	}
}
