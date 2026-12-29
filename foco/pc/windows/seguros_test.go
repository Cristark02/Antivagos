//go:build windows

package main

import (
	"context"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"foco/bloqueo"

	"golang.org/x/sys/windows"
)

const (
	bloque = "# >>> foco >>>\n0.0.0.0 a.com\n:: a.com\n# <<< foco <<<\n"
	sucio  = limpio + bloque
)

// ocupar abre hosts sin compartirlo, como haría un antivirus.
func ocupar(t *testing.T, ruta string) (soltar func()) {
	t.Helper()
	nombre, _ := windows.UTF16PtrFromString(ruta)
	h, err := windows.CreateFile(nombre, windows.GENERIC_READ, 0, nil, windows.OPEN_EXISTING, 0, 0)
	if err != nil {
		t.Fatal(err)
	}
	return func() { windows.CloseHandle(h) }
}

// arrancarServicio lo deja atendiendo. parar espera a que acabe.
func arrancarServicio(t *testing.T, r rutas) (parar func() error) {
	t.Helper()
	os.MkdirAll(r.datos, 0o755)
	ctx, cancelar := context.WithCancel(context.Background())
	listo, fin := make(chan struct{}), make(chan error, 1)
	go func() { fin <- servir(ctx, r, sddlPrueba(t), func() {}, func() { close(listo) }) }()
	select {
	case <-listo:
	case err := <-fin:
		t.Fatal(err)
	case <-time.After(10 * time.Second):
		t.Fatal("no arranca")
	}
	return func() error { cancelar(); return <-fin }
}

func pedir(t *testing.T, r rutas, orden, quiero string) {
	t.Helper()
	if got, err := bloqueo.Pedir(r.socket(), orden); err != nil || got != quiero {
		t.Fatalf("%s = %q, %v; se esperaba %q", orden, got, err, quiero)
	}
}

func TestConHostsOcupadoAlArrancarNoSeRindeNiDiceQueHaDesbloqueado(t *testing.T) {
	r := rutasDePrueba(t, sucio)
	soltar := ocupar(t, r.hosts)
	parar := arrancarServicio(t, r)
	defer parar()
	if got, err := bloqueo.Pedir(r.socket(), "status"); err != nil || got != "blocked" {
		t.Errorf("status = %q, %v", got, err)
	}
	if got, _ := bloqueo.Pedir(r.socket(), "unblock"); !strings.HasPrefix(got, "error") {
		t.Errorf("unblock = %q", got)
	}
	soltar()
	for range 50 {
		if leer(t, r.hosts) == limpio {
			pedir(t, r, "status", "unblocked")
			return
		}
		time.Sleep(100 * time.Millisecond)
	}
	t.Fatal("no lo limpia al quedar libre")
}

func TestConHostsOcupadoAlPararInsiste(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	parar := arrancarServicio(t, r)
	pedir(t, r, "block", "ok")
	soltar := ocupar(t, r.hosts)
	time.AfterFunc(700*time.Millisecond, soltar)
	if err := parar(); err != nil {
		t.Error(err)
	}
	if got := leer(t, r.hosts); got != limpio {
		t.Fatalf("queda %q", got)
	}
}

// Matar el proceso a media escritura deja un trozo del bloque.
func TestTrasCualquierCorteArrancarLimpia(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	for corte := len(limpio) + len("# >>> "); corte <= len(sucio); corte++ {
		os.WriteFile(r.hosts, []byte(sucio[:corte]), 0o644)
		if err := bloqueo.NuevoAyudante(bloqueo.Hosts{Ruta: r.hosts}, r.lista(), 0, time.Now).Arrancar(); err != nil {
			t.Fatal(err)
		}
		if got := leer(t, r.hosts); got != limpio {
			t.Fatalf("corte %d: queda %q", corte, got)
		}
	}
}

// origen es la carpeta donde el instalador ha dejado los ficheros.
func origen(t *testing.T) (servicio, app string) {
	t.Helper()
	d := t.TempDir()
	servicio, app = filepath.Join(d, exeServicio), filepath.Join(d, "Antivagos.exe")
	os.WriteFile(servicio, []byte("exe"), 0o644)
	os.WriteFile(app, []byte("app"), 0o644)
	os.WriteFile(filepath.Join(d, ficheroLista), []byte(`{"version":1,"services":[{"id":"a","domains":["a.com"]}]}`), 0o644)
	return
}

func TestFalleLoQueFalleHostsQuedaLimpio(t *testing.T) {
	yo, app := origen(t)
	for _, fallo := range []string{"", "parar", "crear", "show", "delete", " add ", "arrancar", "quitar"} {
		r := rutasDePrueba(t, sucio)
		f := &falso{fallaEn: fallo}
		err := instalar(r, yo, app, f, f.correr)
		if falla := fallo != "" && fallo != "show" && fallo != "quitar"; (err != nil) != falla {
			t.Errorf("instalar con fallo %q: %v", fallo, err)
		}
		if got := leer(t, r.hosts); got != limpio {
			t.Errorf("instalar con fallo %q: queda %q", fallo, got)
		}
		os.WriteFile(r.hosts, []byte(sucio), 0o644)
		quitar(r, f, f.correr)
		if got := leer(t, r.hosts); got != limpio {
			t.Errorf("quitar con fallo %q: queda %q", fallo, got)
		}
	}
}

func TestInstalarBloquearActualizarYDesinstalarDejaHostsIgual(t *testing.T) {
	for _, original := range []string{limpio, "\ufeff# mío\r\n127.0.0.1 localhost", ""} {
		r := rutasDePrueba(t, original)
		yo, app := origen(t)
		f := &falso{}
		ciclo := func(cambia func()) {
			if err := instalar(r, yo, app, f, f.correr); err != nil {
				t.Fatal(err)
			}
			parar := arrancarServicio(t, r)
			pedir(t, r, "block", "ok")
			cambia()
			if err := parar(); err != nil {
				t.Fatal(err)
			}
		}
		ciclo(func() {})
		if err := pararTodo(r, f); err != nil {
			t.Fatal(err)
		}
		ciclo(func() {})
		if err := quitar(r, f, f.correr); err != nil {
			t.Fatal(err)
		}
		if got := leer(t, r.hosts); got != original {
			t.Errorf("queda %q, se esperaba %q", got, original)
		}
		// El usuario añade una línea durante el foco: se conserva.
		if !strings.HasSuffix(original, "\n") {
			continue
		}
		const suya = "10.0.0.1 impresora\r\n"
		ciclo(func() { os.WriteFile(r.hosts, []byte(leer(t, r.hosts)+suya), 0o644) })
		if got := leer(t, r.hosts); got != original+suya {
			t.Errorf("queda %q, se esperaba %q", got, original+suya)
		}
	}
}

func TestSiNoSePuedeLimpiarHostsNoSeQuitaElServicio(t *testing.T) {
	r := rutasDePrueba(t, sucio)
	defer ocupar(t, r.hosts)()
	f := &falso{}
	if quitar(r, f, f.correr) == nil {
		t.Error("no da error")
	}
	if len(f.hechas) != 0 {
		t.Errorf("ha hecho %q", f.hechas) // él sigue intentándolo
	}
}

func TestSinFicheroHostsNoHayNadaQueLimpiar(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	os.Remove(r.hosts)
	f := &falso{}
	if err := quitar(r, f, f.correr); err != nil {
		t.Error(err)
	}
}

// En esa carpeta están también la app y el desinstalador, que son cosa suya.
func TestQuitarNoBorraLaCarpetaDelPrograma(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	f := &falso{}
	if err := quitar(r, f, f.correr); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(r.lista()); err != nil {
		t.Error(err)
	}
}

func TestPararLimpiaAunqueElServicioNoConteste(t *testing.T) {
	r := rutasDePrueba(t, sucio)
	if pararTodo(r, &falso{fallaEn: "parar"}) == nil {
		t.Error("no da error")
	}
	if got := leer(t, r.hosts); got != limpio {
		t.Errorf("queda %q", got)
	}
}

// ProgramData es de todos: un programa cualquiera puede haber creado antes la
// carpeta, con un enlace dentro que se llame como nuestro registro.
func TestUnaCarpetaDeOtroSeApartaConLoQueLleve(t *testing.T) {
	d := t.TempDir()
	datos := filepath.Join(d, "datos")
	os.Mkdir(datos, 0o755)
	os.WriteFile(filepath.Join(datos, "servicio.log"), []byte("ajeno"), 0o644)
	if err := prepararCarpeta(datos, sddlPrueba(t)); err != nil { // sin dueño: ninguna es nuestra
		t.Fatal(err)
	}
	if dentro, err := os.ReadDir(datos); err != nil || len(dentro) != 0 {
		t.Errorf("queda %v, %v", dentro, err)
	}
	apartada, _ := filepath.Glob(filepath.Join(d, "datos.*", "servicio.log"))
	if len(apartada) != 1 || leer(t, apartada[0]) != "ajeno" {
		t.Errorf("no aparta la que había: %v", apartada)
	}
}

func TestNuestraCarpetaSeConservaYRecuperaSusPermisos(t *testing.T) {
	datos := filepath.Join(t.TempDir(), "datos")
	sddl := "O:" + usuario(t) + sddlPrueba(t)
	for vez := range 2 {
		if err := prepararCarpeta(datos, sddl); err != nil {
			t.Fatal(err)
		}
		sd, err := windows.GetNamedSecurityInfo(datos, windows.SE_FILE_OBJECT, windows.DACL_SECURITY_INFORMATION)
		if err != nil {
			t.Fatal(err)
		}
		if got := sd.String(); !strings.HasPrefix(got, "D:P") || strings.Count(got, "(") != 1 {
			t.Errorf("vez %d: permisos %s", vez, got)
		}
		if vez == 0 {
			os.WriteFile(filepath.Join(datos, "suyo"), nil, 0o644)
			if err := proteger(datos, sddlPrueba(t)+"(A;;FA;;;WD)"); err != nil {
				t.Fatal(err)
			}
		}
	}
	if _, err := os.Stat(filepath.Join(datos, "suyo")); err != nil {
		t.Error(err)
	}
}

// Mientras se vacía la caché nadie puede desbloquear: no puede tardar sin fin.
func TestUnProgramaDelSistemaQueNoAcabaSeCorta(t *testing.T) {
	antes := time.Now()
	if enPlazo(300*time.Millisecond, "ping.exe", "-n", "30", "127.0.0.1") == nil {
		t.Error("no da error")
	}
	if tarda := time.Since(antes); tarda > 5*time.Second {
		t.Errorf("tarda %v", tarda)
	}
}

func TestConLaListaDañadaNoBloqueaDeMasYDesbloquea(t *testing.T) {
	r := rutasDePrueba(t, limpio)
	parar := arrancarServicio(t, r)
	defer parar()
	pedir(t, r, "block", "ok")
	for _, mala := range []string{"", "{", `{"version":2}`, `{"version":1,"services":[{"id":"a","domains":["a.com\n1.2.3.4 banco.es"]}]}`} {
		os.WriteFile(r.lista(), []byte(mala), 0o644)
		for _, orden := range []string{"block", "service a on\r"} {
			if got, err := bloqueo.Pedir(r.socket(), orden); err != nil || !strings.HasPrefix(got, "error") {
				t.Errorf("con %q, %q = %q, %v", mala, orden, got, err)
			}
		}
		if got := leer(t, r.hosts); got != sucio {
			t.Errorf("con %q: hosts %q", mala, got)
		}
	}
	pedir(t, r, "unblock", "ok")
	if got := leer(t, r.hosts); got != limpio {
		t.Errorf("queda %q", got)
	}
}
