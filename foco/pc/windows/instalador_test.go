//go:build windows

package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"
	"testing"
	"time"

	"foco/bloqueo"

	"golang.org/x/sys/windows/registry"
)

// compilar usa Inno Setup 6. Sin él no hay instalador que probar, y falla.
func compilar(t *testing.T, guion string, args ...string) (setup string) {
	t.Helper()
	var iscc string
	for _, base := range []string{os.Getenv("LOCALAPPDATA") + `\Programs`, os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles")} {
		ruta := filepath.Join(base, "Inno Setup 6", "ISCC.exe")
		if _, err := os.Stat(ruta); err == nil {
			iscc = ruta
			break
		}
	}
	if iscc == "" {
		t.Fatal("falta Inno Setup 6: winget install JRSoftware.InnoSetup --scope user")
	}
	d := t.TempDir()
	if out, err := exec.Command(iscc, append(args, "/Qp", "/O"+d, "/Fsetup", guion)...).CombinedOutput(); err != nil {
		t.Fatalf("%v: %s", err, out)
	}
	return filepath.Join(d, "setup.exe")
}

// El desinstalador limpia hosts sin nuestro servicio, y tiene que dejar lo mismo.
func TestElDesinstaladorLimpiaHostsIgualQueElServicio(t *testing.T) {
	t.Parallel()
	var casos, quiero []string
	copia := filepath.Join(t.TempDir(), "hosts")
	poner := func(texto string) {
		os.WriteFile(copia, []byte(texto), 0o644)
		if err := (bloqueo.Hosts{Ruta: copia}).Quitar(); err != nil {
			t.Fatal(err)
		}
		casos, quiero = append(casos, texto), append(quiero, leer(t, copia))
	}
	for _, original := range []string{limpio, "127.0.0.1 localhost", "", "\n\n", "a\r", "# >", "# >>>", "# >>> otro\n",
		"\ufeff127.0.0.1 localhost\r\n", "127.0.0.1 a # espa\xf1ol \x81\x8d\x90 \xff\x00\r\n"} {
		h := bloqueo.Hosts{Ruta: filepath.Join(t.TempDir(), "hosts")}
		os.WriteFile(h.Ruta, []byte(original), 0o644)
		poner(original)
		if err := h.Aplicar([]string{"a.com", "b.com"}); err != nil {
			t.Fatal(err)
		}
		entero := leer(t, h.Ruta)
		for corte := len(original); corte <= len(entero); corte++ {
			poner(entero[:corte])
		}
		poner(entero + "10.0.0.1 impresora\r\n")
		poner(strings.ReplaceAll(strings.ReplaceAll(entero, "\r\n", "\n"), "\n", "\r\n"))
		poner(entero + entero)
	}
	setup := compilar(t, `testdata\limpiar.iss`)
	fichero := filepath.Join(t.TempDir(), "casos")
	os.WriteFile(fichero, []byte(strings.Join(casos, "\x1e")+"\x1e"), 0o644)
	exec.Command(setup, "/VERYSILENT", "/SUPPRESSMSGBOXES", "/CASOS="+fichero).Run() // sale sin instalar: código 1
	got := strings.Split(leer(t, fichero+".sale"), "\x1e")
	if len(got) != len(casos)+1 {
		t.Fatalf("salen %d casos de %d", len(got)-1, len(casos))
	}
	for i := range casos {
		if got[i] != quiero[i] {
			t.Errorf("de %q queda %q, se esperaba %q", casos[i], got[i], quiero[i])
		}
	}
}

const claveDePrueba = `Software\AntivagosPrueba`

// El instalador de verdad, compilado para no pedir administrador, no tocar el
// servicio y dejarlo todo en una carpeta temporal.
func TestInstalarActualizarYDesinstalar(t *testing.T) {
	t.Parallel()
	origen, d := t.TempDir(), t.TempDir()
	for nombre, texto := range map[string]string{"Antivagos.exe": "app", "antivagos-servicio.exe": "servicio",
		"blocklist.json": "{}", "LICENSE.txt": "GPL", "CREDITS.md": "Tomato", `app\uno-1.0.jar`: "jar", `runtime\bin\java.dll`: "java"} {
		ruta := filepath.Join(origen, nombre)
		os.MkdirAll(filepath.Dir(ruta), 0o755)
		os.WriteFile(ruta, []byte(texto), 0o644)
	}
	raiz, _ := filepath.Abs("../../..")
	args := []string{"/DPrueba", "/DVersion=9.8.7", "/DOrigen=" + origen, "/DRaiz=" + raiz}
	setup := compilar(t, "antivagos.iss", args...)
	app, hosts := filepath.Join(d, "Antivagos"), filepath.Join(d, "hosts")
	defer registry.DeleteKey(registry.CURRENT_USER, claveDePrueba)
	instalar := func(tareas string) {
		t.Helper()
		if out, err := exec.Command(setup, "/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/DIR="+app, "/TASKS="+tareas).CombinedOutput(); err != nil {
			t.Fatalf("%v: %s", err, out)
		}
	}
	existe := func(ruta string) bool { _, err := os.Stat(filepath.Join(app, ruta)); return err == nil }
	alIniciar := func() string {
		k, err := registry.OpenKey(registry.CURRENT_USER, claveDePrueba, registry.QUERY_VALUE)
		if err != nil {
			return ""
		}
		defer k.Close()
		valor, _, _ := k.GetStringValue("Antivagos")
		return valor
	}

	instalar("inicio")
	for _, f := range []string{"Antivagos.exe", "antivagos-servicio.exe", "blocklist.json", "LICENSE.txt", "CREDITS.md", `runtime\bin\java.dll`, `menu\Antivagos.lnk`} {
		if !existe(f) {
			t.Errorf("no instala %s", f)
		}
	}
	if existe(`escritorio\Antivagos.lnk`) {
		t.Error("el acceso del escritorio no se ha pedido")
	}
	if quiero := `"` + app + `\Antivagos.exe" --oculto`; alIniciar() != quiero {
		t.Errorf("al iniciar sesión = %q, se esperaba %q", alIniciar(), quiero)
	}

	// Actualizar encima, con otras casillas y otra versión de un .jar.
	os.WriteFile(filepath.Join(app, "app", "viejo-0.9.jar"), nil, 0o644)
	os.WriteFile(filepath.Join(app, "elegidos.json"), []byte("{}"), 0o644) // lo crea el servicio
	instalar("escritorio")
	if !existe("elegidos.json") {
		t.Error("al actualizar se pierde lo elegido")
	}
	if existe(`app\viejo-0.9.jar`) || !existe(`app\uno-1.0.jar`) {
		t.Error("al actualizar se mezclan ficheros de dos versiones")
	}
	if !existe(`escritorio\Antivagos.lnk`) || alIniciar() != "" {
		t.Error("al actualizar no hace caso a las casillas")
	}

	desinstalar := func() {
		exec.Command(filepath.Join(app, "unins000.exe"), "/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART", "/HOSTS="+hosts).Run()
		// Sigue en una copia suya: se espera a que acabe.
		for range 50 {
			if !existe("unins000.exe") {
				return
			}
			time.Sleep(100 * time.Millisecond)
		}
	}
	os.WriteFile(hosts, []byte(sucio), 0o644)
	soltar := ocupar(t, hosts)
	desinstalar()
	soltar()
	if !existe("Antivagos.exe") || !existe("unins000.exe") {
		t.Fatal("sin poder limpiar hosts, no se detiene")
	}
	desinstalar()
	if got := leer(t, hosts); got != limpio {
		t.Errorf("hosts queda %q", got)
	}
	if _, err := os.Stat(app); !os.IsNotExist(err) {
		t.Error("queda la carpeta del programa")
	}
}

// Lo que pidió el usuario, leído del guion: es lo que las pruebas no instalan.
func TestElInstaladorHaceUnaAplicacionNormal(t *testing.T) {
	guion := leer(t, "antivagos.iss")
	for _, trozo := range []string{
		`#define Menu "{autoprograms}"`, `#define Escritorio "{autodesktop}"`, "PrivilegesRequired=admin",
		`UninstallDisplayIcon={app}\Antivagos.exe`, `desktopApp\src\main\logo.ico`, "runasoriginaluser",
		"MinVersion=10.0.17763", "LicenseFile=", `'instalar "{app}\Antivagos.exe"'`,
	} {
		if !strings.Contains(guion, trozo) {
			t.Errorf("falta %q", trozo)
		}
	}
}

// Defender y el estado del cortafuegos no se tocan: solo nuestra regla.
func TestNadaTocaDefenderNiApagaElCortafuegos(t *testing.T) {
	prohibido := regexp.MustCompile(`(?i)(add|set|remove)-mppreference|windows defender|windefend|mpcmdrun|` +
		`set-netfirewallprofile|advfirewall["', ]+(set|reset|import)|firewall["', ]+set|mpssvc`)
	var ficheros []string
	for _, patron := range []string{"*.go", "*.iss", "../../../scripts/*.ps1"} {
		hay, _ := filepath.Glob(patron)
		if len(hay) == 0 {
			t.Errorf("no hay %s", patron)
		}
		ficheros = append(ficheros, hay...)
	}
	for _, f := range ficheros {
		if strings.HasSuffix(f, "_test.go") {
			continue
		}
		if mal := prohibido.FindString(leer(t, f)); mal != "" {
			t.Errorf("%s: %q", f, mal)
		}
	}
}
