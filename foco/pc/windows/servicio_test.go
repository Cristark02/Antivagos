//go:build windows

package main

import (
	"context"
	"errors"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"foco/bloqueo"

	"golang.org/x/sys/windows"
)

const limpio = "127.0.0.1 localhost\r\n"

func rutasDePrueba(t *testing.T, contenido string) rutas {
	t.Helper()
	d, err := os.MkdirTemp("", "a") // t.TempDir es larga para un socket: 108 letras
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { os.RemoveAll(d) })
	r := rutas{hosts: filepath.Join(d, "hosts"), programa: filepath.Join(d, "programa"), datos: filepath.Join(d, "datos")}
	os.Mkdir(r.programa, 0o755)
	os.WriteFile(r.hosts, []byte(contenido), 0o644)
	os.WriteFile(r.lista(), []byte(`{"version":1,"services":[{"id":"a","domains":["a.com"]}]}`), 0o644)
	return r
}

func leer(t *testing.T, ruta string) string {
	t.Helper()
	datos, err := os.ReadFile(ruta)
	if err != nil {
		t.Fatal(err)
	}
	return string(datos)
}

func TestElServicioLimpiaAtiendeYLimpiaAlParar(t *testing.T) {
	r := rutasDePrueba(t, limpio+"# >>> foco >>>\n0.0.0.0 a.com\n# <<< foco <<<\n")
	if err := os.Mkdir(r.datos, 0o755); err != nil {
		t.Fatal(err)
	}
	// Un corte deja el socket anterior en el disco.
	viejo, err := bloqueo.Escuchar(r.socket())
	if err != nil {
		t.Fatal(err)
	}
	viejo.SetUnlinkOnClose(false)
	viejo.Close()

	ctx, parar := context.WithCancel(context.Background())
	listo, fin := make(chan struct{}), make(chan error, 1)
	vaciados := 0
	go func() { fin <- servir(ctx, r, sddlPrueba(t), func() { vaciados++ }, func() { close(listo) }) }()
	select {
	case <-listo:
	case err := <-fin:
		t.Fatal(err)
	case <-time.After(5 * time.Second):
		t.Fatal("no arranca")
	}
	if got := leer(t, r.hosts); got != limpio {
		t.Fatalf("al arrancar no limpia: %q", got)
	}
	if got, err := bloqueo.Pedir(r.socket(), "block"); err != nil || got != "ok" {
		t.Fatalf("block = %q, %v", got, err)
	}
	if !strings.Contains(leer(t, r.hosts), "\n0.0.0.0 a.com\n") {
		t.Fatal("no bloquea")
	}
	parar()
	if err := <-fin; err != nil {
		t.Fatal(err)
	}
	if got := leer(t, r.hosts); got != limpio {
		t.Fatalf("al parar no limpia: %q", got)
	}
	if vaciados < 2 {
		t.Errorf("la caché DNS se ha vaciado %d veces", vaciados)
	}
}

// En las pruebas quien se conecta es el usuario que las lanza.
func sddlPrueba(t *testing.T) string { return "D:P(A;;FA;;;" + usuario(t) + ")" }

func usuario(t *testing.T) string {
	t.Helper()
	u, err := windows.GetCurrentProcessToken().GetTokenUser()
	if err != nil {
		t.Fatal(err)
	}
	return u.User.Sid.String()
}

func TestQuienTieneLaSesionSoloPuedeConectarse(t *testing.T) {
	ruta := filepath.Join(t.TempDir(), "s")
	oyente, err := bloqueo.Escuchar(ruta)
	if err != nil {
		t.Fatal(err)
	}
	defer oyente.Close()
	// Sin ser administrador vale lo mismo que otro usuario con la sesión abierta.
	defer proteger(ruta, sddlPrueba(t))
	if err := proteger(ruta, sddlSocket); err != nil {
		t.Fatal(err)
	}
	go func() {
		for {
			c, err := oyente.Accept()
			if err != nil {
				return
			}
			c.Close()
		}
	}()
	if _, err := bloqueo.Pedir(ruta, "status"); err == nil || strings.Contains(err.Error(), "forbidden") {
		t.Fatalf("no deja conectarse: %v", err) // el oyente cierra sin contestar: EOF
	}
	if windows.GetCurrentProcessToken().IsElevated() {
		return // un administrador sí puede leerlo
	}
	if _, err := os.ReadFile(ruta); err == nil {
		t.Error("se puede leer")
	}
}

// falso anota las órdenes y falla en la que se le diga.
type falso struct {
	hechas  []string
	fallaEn string
}

func (f *falso) correr(programa string, args ...string) error {
	linea := filepath.Base(programa) + " " + strings.Join(args, " ")
	f.hechas = append(f.hechas, linea)
	if f.fallaEn != "" && strings.Contains(linea, f.fallaEn) {
		return errors.New("falla " + f.fallaEn)
	}
	return nil
}
func (f *falso) Crear(ruta string) error { return f.correr("crear", ruta) }
func (f *falso) Parar() error            { return f.correr("parar") }
func (f *falso) Arrancar() error         { return f.correr("arrancar") }
func (f *falso) Quitar() error           { return f.correr("quitar") }

func TestInstalarPoneServicioYUnaReglaEstrecha(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	origen := t.TempDir()
	os.WriteFile(filepath.Join(origen, exeServicio), []byte("exe"), 0o644)
	os.WriteFile(filepath.Join(origen, ficheroLista), []byte(`{"version":1,"services":[]}`), 0o644)
	app := filepath.Join(origen, "Antivagos.exe")
	os.WriteFile(app, []byte("app"), 0o644)
	f := &falso{}
	if err := instalar(r, filepath.Join(origen, exeServicio), app, f, f.correr); err != nil {
		t.Fatal(err)
	}
	if leer(t, filepath.Join(r.programa, exeServicio)) != "exe" || !strings.Contains(leer(t, r.lista()), `"services":[]`) {
		t.Error("no copia el servicio y la lista a la carpeta protegida")
	}
	todo := strings.Join(f.hechas, "\n")
	for _, trozo := range []string{"crear " + filepath.Join(r.programa, exeServicio), "arrancar"} {
		if !strings.Contains(todo, trozo) {
			t.Errorf("falta %q en\n%s", trozo, todo)
		}
	}
	var reglas []string
	for _, h := range f.hechas {
		if strings.Contains(h, " add ") {
			reglas = append(reglas, h)
		}
	}
	if len(reglas) != 1 {
		t.Fatalf("reglas = %q", reglas)
	}
	for _, trozo := range []string{"dir=in", "action=allow", "program=" + app, "protocol=UDP", "localport=53570", "profile=private", "remoteip=localsubnet"} {
		if !strings.Contains(reglas[0], trozo) {
			t.Errorf("a la regla le falta %q: %s", trozo, reglas[0])
		}
	}
}

func TestInstalarSinLaAppNoTocaNada(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	f := &falso{}
	if instalar(r, "x", filepath.Join(t.TempDir(), "Antivagos.exe"), f, f.correr) == nil {
		t.Fatal("no da error")
	}
	if len(f.hechas) != 0 {
		t.Fatalf("ha hecho %q", f.hechas)
	}
}

func TestQuitarLimpiaHostsLoPrimeroAunqueFalleLoDemas(t *testing.T) {
	sucio := limpio + "# >>> foco >>>\n0.0.0.0 a.com\n# <<< foco <<<\n"
	for _, fallo := range []string{"", "quitar", "delete"} {
		r := rutasDePrueba(t, sucio)
		os.Mkdir(r.datos, 0o755)
		f := &falso{fallaEn: fallo}
		mirar := func(programa string, args ...string) error {
			if leer(t, r.hosts) != limpio {
				t.Error("hosts no se limpia lo primero")
			}
			return f.correr(programa, args...)
		}
		if err := quitar(r, f, mirar); (err != nil) != (fallo != "") {
			t.Errorf("fallo %q: error = %v", fallo, err)
		}
		if leer(t, r.hosts) != limpio {
			t.Errorf("fallo %q: hosts sigue sucio", fallo)
		}
		if _, err := os.Stat(r.datos); fallo == "" && !os.IsNotExist(err) {
			t.Error("queda la carpeta de datos")
		}
	}
}

// Una carpeta creada antes por otro usuario, o un enlace, no puede servir para colarse.
func TestLaCarpetaDeDatosNoPuedeSerUnEnlace(t *testing.T) {
	d := t.TempDir()
	destino, enlace := filepath.Join(d, "destino"), filepath.Join(d, "enlace")
	os.Mkdir(destino, 0o755)
	if out, err := exec.Command("cmd", "/c", "mklink", "/J", enlace, destino).CombinedOutput(); err != nil {
		t.Fatalf("%v: %s", err, out)
	}
	if prepararCarpeta(enlace, sddlPrueba(t)) == nil {
		t.Fatal("acepta un enlace")
	}
}
