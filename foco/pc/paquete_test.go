package main

import (
	"archive/tar"
	"bytes"
	"errors"
	"io"
	"io/fs"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"runtime"
	"sort"
	"strings"
	"sync"
	"testing"
)

// construir crea el paquete una sola vez para todas las pruebas.
var construir = sync.OnceValues(func() (string, error) {
	dir, err := os.MkdirTemp("", "foco-deb-")
	if err != nil {
		return "", err
	}
	salida, err := exec.Command("../../scripts/paquete.sh", dir).CombinedOutput()
	if err != nil {
		os.RemoveAll(dir)
		return "", errors.Join(err, errors.New(string(salida)))
	}
	debs, _ := filepath.Glob(dir + "/*.deb")
	if len(debs) != 1 {
		return "", errors.New("no hay un .deb: " + string(salida))
	}
	return debs[0], nil
})

func TestMain(m *testing.M) {
	// Se leen aquí para que go test no dé por bueno un resultado guardado si cambian.
	os.ReadFile("../../scripts/paquete.sh")
	guiones, _ := filepath.Glob("paquete/*")
	for _, g := range append(guiones, "install.sh", "uninstall.sh", "comun.sh") {
		os.ReadFile(g)
	}
	codigo := m.Run()
	if deb, err := construir(); err == nil {
		os.RemoveAll(filepath.Dir(deb))
	}
	os.Exit(codigo)
}

func elPaquete(t *testing.T) string {
	t.Helper()
	deb, err := construir()
	if err != nil {
		t.Fatal(err)
	}
	return deb
}

type entrada struct {
	tar.Header
	datos []byte
}

// contenido lee un tar del paquete: --fsys-tarfile o --ctrl-tarfile.
func contenido(t *testing.T, deb, cual string) map[string]entrada {
	t.Helper()
	crudo, err := exec.Command("dpkg-deb", cual, deb).Output()
	if err != nil {
		t.Fatal(err)
	}
	hay := map[string]entrada{}
	for r := tar.NewReader(bytes.NewReader(crudo)); ; {
		h, err := r.Next()
		if err == io.EOF {
			return hay
		}
		if err != nil {
			t.Fatal(err)
		}
		datos, _ := io.ReadAll(r)
		hay[strings.TrimPrefix(h.Name, ".")] = entrada{*h, datos}
	}
}

func TestElContenidoDelPaquete(t *testing.T) {
	deb := elPaquete(t)
	if !regexp.MustCompile(`/foco_` + regexp.QuoteMeta(version) + `_` + runtime.GOARCH + `\.deb$`).MatchString(deb) {
		t.Error("nombre: ", deb)
	}
	quiero := map[string]int64{
		"/usr/bin/foco": 0o755,
		"/usr/lib/systemd/system/foco-helper.service":                           0o644,
		"/usr/lib/systemd/user/foco.service":                                    0o644,
		"/usr/share/applications/app.foco.Ventana.desktop":                      0o644,
		"/usr/share/icons/hicolor/scalable/apps/app.foco.Pomodoro.svg":          0o644,
		"/usr/share/icons/hicolor/symbolic/apps/app.foco.Pomodoro-symbolic.svg": 0o644,
		"/usr/share/foco/blocklist.json":                                        0o644,
		"/usr/share/doc/foco/copyright":                                         0o644,
		"/usr/share/lintian/overrides/foco":                                     0o644,
		"/usr/share/doc/foco/changelog.gz":                                      0o644,
	}
	hay := contenido(t, deb, "--fsys-tarfile")
	var sobran []string
	for ruta, e := range hay {
		if e.Uid != 0 || e.Gid != 0 || e.Uname != "root" || e.Gname != "root" {
			t.Errorf("%s es de %s:%s", ruta, e.Uname, e.Gname)
		}
		if e.Typeflag == tar.TypeDir {
			if e.Mode&0o7777 != 0o755 {
				t.Errorf("%s: %o", ruta, e.Mode)
			}
			continue
		}
		modo, esperado := quiero[ruta]
		if !esperado {
			sobran = append(sobran, ruta)
		} else if e.Typeflag != tar.TypeReg || e.Mode&0o7777 != modo {
			t.Errorf("%s: tipo %c, modo %o", ruta, e.Typeflag, e.Mode)
		}
		delete(quiero, ruta)
	}
	sort.Strings(sobran)
	if len(sobran) != 0 || len(quiero) != 0 {
		t.Fatalf("sobran %v\nfaltan %v", sobran, quiero)
	}

	lanzador := string(hay["/usr/share/applications/app.foco.Ventana.desktop"].datos)
	contiene(t, lanzador, "Exec=/usr/bin/foco ventana\n", "Icon=app.foco.Pomodoro\n")
	contiene(t, string(hay["/usr/lib/systemd/system/foco-helper.service"].datos),
		"ExecStart=/usr/bin/foco helper --uid ${FOCO_UID}\n", "ExecStopPost=/usr/bin/foco helper --limpiar\n",
		"EnvironmentFile="+usuarioAyudante+"\n", "ConditionPathExists="+usuarioAyudante+"\n")
	contiene(t, string(hay["/usr/lib/systemd/user/foco.service"].datos), "ExecStart=/usr/bin/foco\n")
	contiene(t, string(hay["/usr/share/doc/foco/copyright"].datos),
		"/usr/share/common-licenses/GPL-3", "nsh07", "Georg Reinke", "Russ Cox", "The Go Authors")
	lista, _ := os.ReadFile("../blocklist.json")
	if !bytes.Equal(lista, hay["/usr/share/foco/blocklist.json"].datos) {
		t.Error("la lista no es la del proyecto")
	}
	bin := filepath.Join(t.TempDir(), "foco")
	os.WriteFile(bin, hay["/usr/bin/foco"].datos, 0o755)
	if v, err := exec.Command(bin, "version").Output(); err != nil || strings.TrimSpace(string(v)) != version {
		t.Errorf("foco version = %q, %v", v, err)
	}
}

func TestLaFichaDelPaquete(t *testing.T) {
	hay := contenido(t, elPaquete(t), "--ctrl-tarfile")
	for _, guion := range []string{"/preinst", "/postinst", "/prerm", "/postrm"} {
		if e, ok := hay[guion]; !ok || e.Mode&0o7777 != 0o755 || e.Uid != 0 {
			t.Errorf("%s: %v, modo %o", guion, ok, e.Mode)
		}
	}
	ficha := string(hay["/control"].datos)
	contiene(t, ficha, "Package: foco\n", "Version: "+version+"\n", "Architecture: "+runtime.GOARCH+"\n",
		"python3-gi", "python3-gi-cairo", "gir1.2-gtk-4.0", "gir1.2-adw-1", "pkexec | policykit-1", "Installed-Size: ")
	if strings.Contains(ficha, "@") && !strings.Contains(ficha, "@users.noreply.github.com>") {
		t.Error("la ficha lleva un correo de verdad")
	}
}

// El paquete recomienda flatpak, pero al instalarse no descarga nada: Focus Timer se pide desde la ventana.
func TestElPaqueteNoDescargaNada(t *testing.T) {
	hay := contenido(t, elPaquete(t), "--ctrl-tarfile")
	contiene(t, string(hay["/control"].datos), "\nRecommends: flatpak\n")
	for _, guion := range []string{"/preinst", "/postinst", "/prerm", "/postrm"} {
		if orden := regexp.MustCompile(`flatpak|flathub|curl|wget|https?://|\bapt`).Find(hay[guion].datos); orden != nil {
			t.Errorf("%s: lleva %q", guion, orden)
		}
	}
}

// Nada del equipo que lo compila: ni rutas, ni nombre, ni código.
func TestElPaqueteNoLlevaNadaDeEsteEquipo(t *testing.T) {
	deb := elPaquete(t)
	aqui, _ := filepath.Abs("../..")
	casa, _ := os.UserHomeDir()
	equipo, _ := os.Hostname()
	prohibido := []string{aqui, casa, "/home/"}
	if len(equipo) > 5 { // uno corto saldría por casualidad
		prohibido = append(prohibido, equipo)
	}
	codigos := regexp.MustCompile(`\b[A-Z2-7]{4}(-[A-Z2-7]{4}){3}\b`)
	for _, cual := range []string{"--fsys-tarfile", "--ctrl-tarfile"} {
		for ruta, e := range contenido(t, deb, cual) {
			for _, p := range prohibido {
				if bytes.Contains(e.datos, []byte(p)) {
					t.Errorf("%s contiene %q", ruta, p)
				}
			}
			if codigos.Match(e.datos) {
				t.Errorf("%s lleva algo con forma de código", ruta)
			}
		}
	}
}

// Las dos formas de instalar protegen igual al ayudante.
func TestElAyudanteDelPaqueteEstaIgualDeEncerrado(t *testing.T) {
	guion, _ := os.ReadFile("install.sh")
	unidad, err := os.ReadFile("paquete/foco-helper.service")
	if err != nil {
		t.Fatal(err)
	}
	_, ayudante, _ := strings.Cut(string(guion), "<<UNIDAD\n") // la primera es la suya
	ayudante, _, _ = strings.Cut(ayudante, "\nUNIDAD\n")
	if !strings.Contains(ayudante, "ProtectSystem=") {
		t.Fatal("no se encuentra la unidad de install.sh")
	}
	for _, linea := range regexp.MustCompile(`(?m)^(NoNew|Capab|Restrict|Protect|ReadWrite|Private|Runtime|Restart)\w*=.*$`).FindAllString(ayudante, -1) {
		contiene(t, string(unidad), linea+"\n")
	}
}

func TestLintian(t *testing.T) {
	if _, err := exec.LookPath("lintian"); err != nil {
		t.Skip("lintian no está instalado")
	}
	if salida, err := exec.Command("lintian", "--fail-on", "error", elPaquete(t)).CombinedOutput(); err != nil {
		t.Fatalf("%v\n%s", err, salida)
	}
}

// --- Los guiones, con dpkg de verdad sobre una raíz temporal ---

const hostsLimpio = "127.0.0.1 localhost\n"
const hostsBloqueado = hostsLimpio + "# >>> foco >>>\n0.0.0.0 a.com\n:: a.com\n# <<< foco <<<\n"

// maquina es un equipo de mentira: raíz y casa temporales, y órdenes falsas que
// anotan lo que se les pide. fakeroot hace creer a dpkg que es root.
type maquina struct {
	t                        *testing.T
	raiz, casa, falsas, nota string
}

func nuevaMaquina(t *testing.T) *maquina {
	t.Helper()
	m := &maquina{t: t, raiz: t.TempDir(), casa: t.TempDir(), falsas: t.TempDir()}
	m.nota = filepath.Join(m.falsas, "llamadas")
	for _, dir := range []string{"var/lib/dpkg/info", "var/lib/dpkg/updates", "run/systemd/system", "run/user/1000"} {
		os.MkdirAll(filepath.Join(m.raiz, dir), 0o755)
	}
	m.escribir("/var/lib/dpkg/status", "")
	m.escribir("/etc/hosts", hostsLimpio)
	for _, orden := range []string{"systemctl", "firewall-cmd"} {
		m.falsa(orden, "")
	}
	m.falsa("ufw", `[ "$1" = status ] && echo "Status: active"`)
	m.falsa("getent", `[ "$2" = 1000 ] && echo "ana:x:1000:1000::`+m.casa+`:/bin/sh"`)
	m.falsa("runuser", `[ "$1 $2 $3" = "-u ana --" ] || exit 9; shift 3; exec "$@"`)
	return m
}

func (m *maquina) falsa(orden, cuerpo string) {
	os.WriteFile(filepath.Join(m.falsas, orden),
		[]byte("#!/bin/sh\necho \""+orden+" $*\" >>"+m.nota+"\n"+cuerpo+"\n"), 0o755)
}

func (m *maquina) escribir(ruta, texto string) {
	m.t.Helper()
	os.MkdirAll(filepath.Dir(m.raiz+ruta), 0o755)
	if err := os.WriteFile(m.raiz+ruta, []byte(texto), 0o644); err != nil {
		m.t.Fatal(err)
	}
}

func (m *maquina) leer(ruta string) string {
	datos, _ := os.ReadFile(m.raiz + ruta)
	return string(datos)
}

func (m *maquina) hay(ruta string) bool {
	_, err := os.Lstat(m.raiz + ruta)
	return !errors.Is(err, fs.ErrNotExist)
}

// dpkg devuelve lo que ha dicho y las órdenes que han llamado los guiones.
func (m *maquina) dpkg(args ...string) (salida, llamadas string, err error) {
	os.Remove(m.nota)
	cmd := exec.Command("fakeroot", append([]string{"dpkg", "--root=" + m.raiz, "--force-script-chrootless",
		"--force-depends", "--force-bad-path", "--log=/dev/null"}, args...)...)
	cmd.Env = []string{"PATH=" + m.falsas + ":/usr/bin:/bin:/usr/sbin:/sbin", "HOME=" + m.casa, "LC_ALL=C.UTF-8"}
	datos, err := cmd.CombinedOutput()
	hechas, _ := os.ReadFile(m.nota)
	return string(datos), string(hechas), err
}

func (m *maquina) bien(args ...string) string {
	m.t.Helper()
	salida, llamadas, err := m.dpkg(args...)
	if err != nil {
		m.t.Fatalf("dpkg %v: %v\n%s\n%s", args, err, salida, llamadas)
	}
	return llamadas
}

func (m *maquina) hosts(quiero string) {
	m.t.Helper()
	if hay := m.leer("/etc/hosts"); hay != quiero {
		m.t.Fatalf("hosts = %q", hay)
	}
}

func TestLosGuionesDelPaqueteNoTienenErroresDeSintaxis(t *testing.T) {
	for _, guion := range []string{"preinst", "postinst", "prerm", "postrm"} {
		for _, sh := range []string{"bash", "sh"} {
			if salida, err := exec.Command(sh, "-n", "paquete/"+guion).CombinedOutput(); err != nil {
				t.Errorf("%s -n %s: %v\n%s", sh, guion, err, salida)
			}
		}
	}
	if salida, err := exec.Command("bash", "-n", "../../scripts/paquete.sh").CombinedOutput(); err != nil {
		t.Errorf("%v\n%s", err, salida)
	}
}

func TestInstalarElPaquete(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	llamadas := m.bien("-i", elPaquete(t))
	contiene(t, llamadas, "systemctl daemon-reload", "systemctl enable foco-helper.service",
		"systemctl restart foco-helper.service", "ufw allow 53570/udp",
		"firewall-cmd --permanent --add-port=53570/udp", "firewall-cmd --reload")
	if m.leer("/etc/foco/blocklist.json") != m.leer("/usr/share/foco/blocklist.json") {
		t.Error("no pone la lista")
	}
	if m.hay("/etc/foco/usuario") {
		t.Error("se inventa a quién atender")
	}
	if quedan, _ := os.ReadDir(m.casa); len(quedan) != 0 {
		t.Error("escribe en la casa del usuario: ", quedan)
	}
	m.hosts(hostsLimpio)
}

func TestSinCortafuegosEnUsoNoLosToca(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.falsa("ufw", `echo "Status: inactive"`)
	m.falsa("firewall-cmd", "exit 252")
	llamadas := m.bien("-i", elPaquete(t))
	if strings.Contains(llamadas, "allow") || strings.Contains(llamadas, "add-port") {
		t.Fatal(llamadas)
	}
}

// personalizar deja el equipo como tras usarlo un tiempo.
func (m *maquina) personalizar() map[string]string {
	os.MkdirAll(m.casa+"/.config/foco", 0o700)
	os.MkdirAll(m.casa+"/.local/state/foco", 0o700)
	os.WriteFile(m.casa+"/.config/foco/codigo", []byte(codigoFalso), 0o600)
	os.WriteFile(m.casa+"/.local/state/foco/rev", []byte("42\n"), 0o600)
	m.escribir("/etc/foco/blocklist.json", `{"version":1,"services":[]}`)
	m.escribir("/etc/foco/elegidos.json", `{"youtube":true}`)
	return m.guardado()
}

func (m *maquina) guardado() map[string]string {
	codigo, _ := os.ReadFile(m.casa + "/.config/foco/codigo")
	rev, _ := os.ReadFile(m.casa + "/.local/state/foco/rev")
	return map[string]string{"codigo": string(codigo), "rev": string(rev), "lista": m.leer("/etc/foco/blocklist.json"),
		"elegidos": m.leer("/etc/foco/elegidos.json")}
}

func (m *maquina) conserva(antes map[string]string) {
	m.t.Helper()
	for que, valor := range m.guardado() {
		if valor != antes[que] || valor == "" {
			m.t.Errorf("no conserva %s: %q", que, valor)
		}
	}
}

func TestActualizarElPaqueteConservaTodo(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.bien("-i", elPaquete(t))
	antes := m.personalizar()
	m.escribir("/etc/foco/usuario", "FOCO_UID=1000\n")
	llamadas := m.bien("-i", elPaquete(t))
	m.conserva(antes)
	if m.leer("/etc/foco/usuario") != "FOCO_UID=1000\n" {
		t.Error("olvida a quién atiende")
	}
	contiene(t, llamadas, "systemctl restart foco-helper.service",
		"--user --machine=1000@.host daemon-reload", "--user --machine=1000@.host try-restart foco.service")
	if strings.Contains(llamadas, "disable") {
		t.Error("actualizar desactiva algo:\n", llamadas)
	}
}

// Una lista que nadie ha tocado sí se renueva con el paquete.
func TestActualizarRenuevaLaListaSinCambios(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.bien("-i", elPaquete(t))
	vieja := `{"version":1,"services":[]}`
	m.escribir("/usr/share/foco/blocklist.json", vieja) // la que traía el paquete anterior
	m.escribir("/etc/foco/blocklist.json", vieja)
	m.bien("-i", elPaquete(t))
	if hay := m.leer("/etc/foco/blocklist.json"); hay == vieja || hay != m.leer("/usr/share/foco/blocklist.json") {
		t.Fatal("se queda con la lista vieja")
	}
}

// conInstallSh deja los ficheros que pone install.sh, sacados de él mismo.
func (m *maquina) conInstallSh() {
	m.t.Helper()
	guion, _ := os.ReadFile("install.sh")
	unidades := regexp.MustCompile(`(?s)<<UNIDAD\n(.*?\n)UNIDAD\n`).FindAllStringSubmatch(string(guion), -1)
	if len(unidades) != 2 {
		m.t.Fatal("install.sh ya no tiene dos unidades")
	}
	poner := strings.NewReplacer("$BINARIO", "/usr/local/bin/foco", "$(id -u)", "1000")
	m.escribir("/etc/systemd/system/foco-helper.service", poner.Replace(unidades[0][1]))
	m.escribir("/usr/local/bin/foco", "viejo")
	m.escribir(lanzador, "viejo")
	m.escribir(icono, "viejo")
	m.escribir(iconoLinea, "viejo")
	de := m.casa + "/.config/systemd/user/"
	os.MkdirAll(de+"default.target.wants", 0o755)
	os.WriteFile(de+"foco.service", []byte(poner.Replace(unidades[1][1])), 0o644)
	os.Symlink(de+"foco.service", de+"default.target.wants/foco.service")
}

func TestVenirDeInstallSh(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.conInstallSh()
	antes := m.personalizar()
	m.escribir("/etc/hosts", hostsBloqueado) // en pleno foco
	llamadas := m.bien("-i", elPaquete(t))
	m.conserva(antes)
	m.hosts(hostsLimpio)
	if hay := m.leer("/etc/foco/usuario"); hay != "FOCO_UID=1000\n" {
		t.Errorf("usuario = %q", hay)
	}
	for _, ruta := range []string{"/etc/systemd/system/foco-helper.service", "/usr/local/bin/foco", lanzador, icono, iconoLinea} {
		if m.hay(ruta) {
			t.Error("queda ", ruta)
		}
	}
	de := m.casa + "/.config/systemd/user/"
	if _, err := os.Lstat(de + "foco.service"); err == nil {
		t.Error("queda la unidad de usuario vieja, que taparía a la nueva")
	}
	if a, _ := os.Readlink(de + "default.target.wants/foco.service"); a != "/usr/lib/systemd/user/foco.service" {
		t.Errorf("al iniciar sesión arrancaría %q", a)
	}
	contiene(t, llamadas, "systemctl disable --now foco-helper.service", "try-restart foco.service")
	if strings.LastIndex(llamadas, "disable --now") > strings.Index(llamadas, "enable foco-helper.service") {
		t.Error("desactiva después de activar:\n", llamadas)
	}
}

// Un «foco» ajeno en /usr/local no es nuestro, ni una unidad de usuario cambiada.
func TestNoBorraLoQueNoEsSuyo(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.escribir("/usr/local/bin/foco", "otro programa")
	m.bien("-i", elPaquete(t))
	if m.leer("/usr/local/bin/foco") != "otro programa" {
		t.Fatal("ha borrado un programa ajeno")
	}
	m = nuevaMaquina(t)
	m.conInstallSh()
	propia := m.casa + "/.config/systemd/user/foco.service"
	os.WriteFile(propia, []byte("[Service]\nExecStart=/opt/mio\n"), 0o644)
	m.bien("-i", elPaquete(t))
	if datos, _ := os.ReadFile(propia); !strings.Contains(string(datos), "/opt/mio") {
		t.Fatal("ha borrado una unidad ajena")
	}
}

func TestDesinstalarYPurgar(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.bien("-i", elPaquete(t))
	antes := m.personalizar()
	m.escribir("/etc/foco/usuario", "FOCO_UID=1000\n")
	de := m.casa + "/.config/systemd/user/default.target.wants"
	os.MkdirAll(de, 0o755)
	os.Symlink("/usr/lib/systemd/user/foco.service", de+"/foco.service")
	m.escribir("/etc/hosts", hostsBloqueado)

	llamadas := m.bien("-r", "foco")
	m.hosts(hostsLimpio)
	m.conserva(antes)
	if m.hay("/usr/bin/foco") {
		t.Fatal("queda el programa")
	}
	contiene(t, llamadas, "--user --machine=1000@.host stop foco.service", "systemctl disable --now foco-helper.service",
		"ufw delete allow 53570/udp", "firewall-cmd --permanent --remove-port=53570/udp")

	m.bien("-P", "foco")
	if m.hay("/etc/foco") {
		t.Error("queda /etc/foco")
	}
	for _, ruta := range []string{"/.config/foco", "/.local/state/foco", "/.config/systemd/user/default.target.wants/foco.service"} {
		if _, err := os.Lstat(m.casa + ruta); err == nil {
			t.Error("queda ~", ruta)
		}
	}
	if _, err := os.Stat(de); err != nil {
		t.Error("se lleva carpetas que no son suyas")
	}
	m.hosts(hostsLimpio)
}

// Falle lo que falle al desinstalar, el bloqueo se quita.
func TestUnFalloAlDesinstalarNoDejaHostsBloqueado(t *testing.T) {
	t.Parallel()
	for _, rota := range []string{"systemctl", "ufw", "firewall-cmd", "runuser", "getent"} {
		m := nuevaMaquina(t)
		m.bien("-i", elPaquete(t))
		m.escribir("/etc/foco/usuario", "FOCO_UID=1000\n")
		m.escribir("/etc/hosts", hostsBloqueado)
		m.falsa(rota, "exit 1")
		m.dpkg("-P", "foco")
		if hay := m.leer("/etc/hosts"); hay != hostsLimpio {
			t.Errorf("si falla %s, hosts = %q", rota, hay)
		}
		if m.hay("/usr/bin/foco") || m.hay("/etc/foco") {
			t.Errorf("si falla %s, se queda a medias", rota)
		}
	}
}

// Si no se puede quitar el bloqueo, no se desinstala: sin el programa no habría
// quien lo quitara. El ayudante vuelve, y al arrancar lo intenta otra vez.
func TestSiNoSePuedeLimpiarNoSeDesinstala(t *testing.T) {
	t.Parallel()
	m := nuevaMaquina(t)
	m.bien("-i", elPaquete(t))
	os.Remove(m.raiz + "/etc/hosts")
	os.Mkdir(m.raiz+"/etc/hosts", 0o755) // ilegible también para root
	salida, llamadas, err := m.dpkg("-r", "foco")
	if err == nil || !m.hay("/usr/bin/foco") {
		t.Fatalf("se ha desinstalado:\n%s", salida)
	}
	contiene(t, salida, "/etc/hosts")
	contiene(t, llamadas, "systemctl restart foco-helper.service")
	os.Remove(m.raiz + "/etc/hosts")
	m.escribir("/etc/hosts", hostsBloqueado)
	m.bien("-r", "foco")
	m.hosts(hostsLimpio)
}
