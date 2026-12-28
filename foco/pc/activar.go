package main

import (
	"errors"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
)

// El ayudante atiende a un solo usuario y el paquete no sabe a cuál: lo dice él
// desde la ventana, una vez, con «pkexec foco activar».
const (
	usuarioAyudante = "/etc/foco/usuario" // lo lee foco-helper.service
	unidadPaquete   = "/usr/lib/systemd/system/foco-helper.service"
	unidadAMano     = "/etc/systemd/system/foco-helper.service" // la de install.sh, que lleva el usuario dentro
)

func lineaUsuario(uid int) string { return fmt.Sprintf("FOCO_UID=%d\n", uid) }

// activar apunta quién manda en el ayudante, en vez del que hubiera, y lo arranca.
// quien es PKEXEC_UID: lo pone pkexec, no quien lo llama.
func activar(quien, fichero string, reiniciar func() error) error {
	uid, err := strconv.ParseUint(quien, 10, 31)
	if err != nil || uid == 0 {
		return errors.New("se usa desde la ventana, o con «pkexec foco activar»")
	}
	if err := os.MkdirAll(filepath.Dir(fichero), 0o755); err != nil {
		return err
	}
	if err := os.WriteFile(fichero+".nuevo", []byte(lineaUsuario(int(uid))), 0o644); err != nil {
		return err
	}
	if err := os.Chmod(fichero+".nuevo", 0o644); err != nil { // diga lo que diga umask
		return err
	}
	if err := os.Rename(fichero+".nuevo", fichero); err != nil {
		return err
	}
	return reiniciar()
}

func reiniciarAyudante() error {
	if salida, err := exec.Command("systemctl", "restart", "foco-helper.service").CombinedOutput(); err != nil {
		return fmt.Errorf("no arranca el bloqueo: %w: %s", err, salida)
	}
	return nil
}

// porActivar dice si el paquete está puesto y su ayudante no atiende a uid.
func porActivar(paquete, aMano, usuario string, uid int) bool {
	if _, err := os.Stat(paquete); err != nil {
		return false
	}
	if _, err := os.Stat(aMano); err == nil {
		return false
	}
	datos, _ := os.ReadFile(usuario)
	return string(datos) != lineaUsuario(uid)
}
