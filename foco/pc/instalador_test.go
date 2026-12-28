package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"testing"
)

// simular ejecuta un guion con una casa vacía y, por delante en el PATH, unas
// órdenes falsas que anotan si alguien las llama. Solo se usa con --dry-run o
// con opciones que deben fallar.
func simular(t *testing.T, guion string, args ...string) (salida string, fallo error) {
	t.Helper()
	casa, falsas := t.TempDir(), t.TempDir()
	marca := filepath.Join(t.TempDir(), "llamadas")
	for _, orden := range []string{"sudo", "systemctl", "go", "ufw", "install", "rm"} {
		os.WriteFile(filepath.Join(falsas, orden),
			[]byte("#!/bin/sh\necho "+orden+" \"$@\" >>"+marca+"\nexit 1\n"), 0o755)
	}
	cmd := exec.Command("bash", append([]string{guion}, args...)...)
	cmd.Env = []string{"HOME=" + casa, "PATH=" + falsas + ":/usr/bin:/bin"}
	datos, fallo := cmd.CombinedOutput()
	if llamadas, err := os.ReadFile(marca); err == nil {
		t.Fatalf("%s %v ha ejecutado:\n%s", guion, args, llamadas)
	}
	if quedan, _ := os.ReadDir(casa); len(quedan) != 0 {
		t.Fatalf("%s %v ha escrito en la casa del usuario", guion, args)
	}
	return string(datos), fallo
}

func contiene(t *testing.T, salida string, trozos ...string) {
	t.Helper()
	for _, trozo := range trozos {
		if !strings.Contains(salida, trozo) {
			t.Errorf("falta %q en:\n%s", trozo, salida)
		}
	}
}

func TestLosGuionesNoTienenErroresDeSintaxis(t *testing.T) {
	for _, guion := range []string{"install.sh", "uninstall.sh"} {
		if salida, err := exec.Command("bash", "-n", guion).CombinedOutput(); err != nil {
			t.Errorf("%s: %v\n%s", guion, err, salida)
		}
	}
}

func TestInstallDryRunListaCadaCambio(t *testing.T) {
	salida, err := simular(t, "install.sh", "--dry-run")
	if err != nil {
		t.Fatal(err, salida)
	}
	contiene(t, salida,
		"go build", "/usr/local/bin/foco", "/etc/foco/blocklist.json",
		"/etc/systemd/system/foco-helper.service", "helper --uid ", "RuntimeDirectory=foco",
		".config/systemd/user/foco.service",
		"systemctl daemon-reload", "enable foco-helper.service", "restart foco-helper.service",
		"--user daemon-reload", "--user enable foco.service", "--user restart foco.service",
		"ufw allow 53570/udp", ".config/foco/codigo")
}

func TestUninstallDryRunDeshaceTodo(t *testing.T) {
	salida, err := simular(t, "uninstall.sh", "--dry-run")
	if err != nil {
		t.Fatal(err, salida)
	}
	contiene(t, salida,
		"--user disable --now foco.service", "disable --now foco-helper.service",
		"helper --limpiar", "/usr/local/bin/foco", "/etc/foco",
		"/etc/systemd/system/foco-helper.service", ".config/systemd/user/foco.service",
		"ufw delete allow 53570/udp", ".config/foco", ".local/state/foco")
	if strings.Index(salida, "helper --limpiar") > strings.Index(salida, "rm -f /usr/local/bin/foco") {
		t.Error("borra el binario antes de quitar el bloqueo")
	}
}

// Una errata como --dryrun no puede acabar instalando.
func TestUnaOpcionDesconocidaNoHaceNada(t *testing.T) {
	for _, guion := range []string{"install.sh", "uninstall.sh"} {
		for _, args := range [][]string{{"--dryrun"}, {"-n"}, {"--dry-run", "x"}} {
			if salida, err := simular(t, guion, args...); err == nil {
				t.Errorf("%s %v no falla:\n%s", guion, args, salida)
			}
		}
	}
}

func TestInstallExplicaElQR(t *testing.T) {
	salida, err := simular(t, "install.sh", "--dry-run")
	if err != nil {
		t.Fatal(err, salida)
	}
	contiene(t, salida, "== QR de respaldo", "foco emparejar")
}

// instalar ejecuta install.sh de verdad con un go falso en ~/.local/bin y otro
// en el PATH. Los dos fallan al compilar, y sudo y systemctl también son falsos:
// nunca llega a instalar nada.
func instalar(t *testing.T, enCasa, enSistema string) (salida, llamadas string) {
	t.Helper()
	casa, falsas := t.TempDir(), t.TempDir()
	marca := filepath.Join(t.TempDir(), "llamadas")
	orden := func(ruta, version string) {
		guion := "#!/bin/sh\necho \"$0 $*\" >>" + marca + "\n"
		if version != "" {
			guion += "[ \"$1\" = version ] && echo 'go version " + version + " linux/amd64' && exit 0\n"
		}
		os.MkdirAll(filepath.Dir(ruta), 0o755)
		if err := os.WriteFile(ruta, []byte(guion+"exit 1\n"), 0o755); err != nil {
			t.Fatal(err)
		}
	}
	for _, nombre := range []string{"sudo", "systemctl", "ufw", "firewall-cmd"} {
		orden(filepath.Join(falsas, nombre), "")
	}
	orden(filepath.Join(falsas, "go"), enSistema)
	if enCasa != "" {
		orden(filepath.Join(casa, ".local/bin/go"), enCasa)
	}
	cmd := exec.Command("bash", "install.sh")
	// FOCO_PAQUETE: que no mire si este equipo tiene puesto el .deb
	cmd.Env = []string{"HOME=" + casa, "PATH=" + falsas + ":/usr/bin:/bin", "FOCO_PAQUETE=" + filepath.Join(casa, "no-hay")}
	datos, err := cmd.CombinedOutput()
	if err == nil {
		t.Fatalf("con un go falso no puede acabar bien:\n%s", datos)
	}
	hechas, _ := os.ReadFile(marca)
	if strings.Contains(string(hechas), "sudo") || strings.Contains(string(hechas), "systemctl") {
		t.Fatalf("ha seguido después de fallar:\n%s", hechas)
	}
	return string(datos), string(hechas)
}

func TestInstallPrefiereElGoDelUsuario(t *testing.T) {
	_, llamadas := instalar(t, "go1.27.1", "go1.18.1")
	if !strings.Contains(llamadas, "/.local/bin/go build") {
		t.Errorf("no compila con el de ~/.local/bin:\n%s", llamadas)
	}
}

func TestInstallExplicaQueGoEsAntiguo(t *testing.T) {
	for _, version := range []string{"go1.18.1", "go1.20", "go1.9"} {
		salida, llamadas := instalar(t, "", version)
		contiene(t, salida, "Go "+strings.TrimPrefix(version, "go"), "1.21", "https://go.dev/dl")
		if strings.Contains(llamadas, "go build") {
			t.Errorf("%s: intenta compilar", version)
		}
	}
	// Desde 1.21, go se baja solo la versión que pide go.mod.
	for _, version := range []string{"go1.21.0", "go1.27.1", "go1.28rc1", "go2.0"} {
		if _, llamadas := instalar(t, "", version); !strings.Contains(llamadas, "go build") {
			t.Errorf("%s: no intenta compilar", version)
		}
	}
}

const (
	icono      = "/usr/local/share/icons/hicolor/scalable/apps/app.foco.Pomodoro.svg"
	iconoLinea = "/usr/local/share/icons/hicolor/symbolic/apps/app.foco.Pomodoro-symbolic.svg"
)

func TestElIconoSeInstalaYSeQuita(t *testing.T) {
	for _, guion := range []string{"install.sh", "uninstall.sh"} {
		salida, err := simular(t, guion, "--dry-run")
		if err != nil {
			t.Fatal(err, salida)
		}
		contiene(t, salida, icono, iconoLinea)
	}
	for _, ruta := range []string{icono, iconoLinea} {
		if _, err := os.Stat("iconos" + strings.TrimPrefix(ruta, "/usr/local/share/icons")); err != nil {
			t.Error(err)
		}
	}
}

// Con el .deb puesto, install.sh taparía sus unidades y uninstall.sh borraría
// la configuración que necesita. Solo se carga comun.sh, que no ejecuta nada.
func TestConElPaquetePuestoLosGuionesNoSiguen(t *testing.T) {
	cargar := func(paquete string, args ...string) (string, error) {
		cmd := exec.Command("bash", append([]string{"-c", "source ./comun.sh; echo sigue", "guion"}, args...)...)
		cmd.Env = []string{"HOME=" + t.TempDir(), "PATH=/usr/bin:/bin", "FOCO_PAQUETE=" + paquete}
		salida, err := cmd.CombinedOutput()
		return string(salida), err
	}
	puesto := filepath.Join(t.TempDir(), "foco-helper.service")
	if salida, err := cargar(puesto); err != nil || salida != "sigue\n" {
		t.Errorf("sin el paquete no sigue: %v\n%s", err, salida)
	}
	if err := os.WriteFile(puesto, nil, 0o644); err != nil {
		t.Fatal(err)
	}
	salida, err := cargar(puesto)
	if err == nil || strings.Contains(salida, "sigue") {
		t.Errorf("con el paquete sigue:\n%s", salida)
	}
	contiene(t, salida, "paquete", "apt remove foco")
	if salida, err = cargar(puesto, "--dry-run"); err != nil {
		t.Errorf("el simulacro no sigue: %v", err)
	}
	contiene(t, salida, "paquete", "sigue")
}

// Foco no se presenta como obra de quien lo publica: lo dice el README.
func TestAcercaDeNoAtribuyeLaAutoria(t *testing.T) {
	codigo, err := os.ReadFile("respaldo/principal.py")
	if err != nil {
		t.Fatal(err)
	}
	if strings.Contains(string(codigo), "developer_name") {
		t.Error("«Acerca de» presenta a alguien como autor de Foco")
	}
	contiene(t, string(codigo), "generado con Claude Code")
}
