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
