package main

import (
	"errors"
	"os"
	"path/filepath"
	"strconv"
	"strings"
)

// leerCodigo da el código de emparejamiento: el que dejó install.sh o, para
// probar, el de FOCO_CODIGO.
func leerCodigo() (string, error) {
	if c := os.Getenv("FOCO_CODIGO"); c != "" {
		return c, nil
	}
	dir, err := os.UserConfigDir()
	if err != nil {
		return "", err
	}
	datos, err := os.ReadFile(filepath.Join(dir, nombre, "codigo"))
	codigo := strings.TrimSpace(string(datos))
	if codigo == "" {
		return "", errors.Join(errors.New("falta el código de emparejamiento: ejecuta install.sh"), err)
	}
	return codigo, nil
}

// rutaRev es donde se guarda el rev entre ejecuciones.
func rutaRev() (string, error) {
	dir := os.Getenv("XDG_STATE_HOME")
	if dir == "" {
		casa, err := os.UserHomeDir()
		if err != nil {
			return "", err
		}
		dir = filepath.Join(casa, ".local", "state")
	}
	return filepath.Join(dir, nombre, "rev"), nil
}

// leerRev da 0 si no hay nada que valga: es como empezar de nuevo.
func leerRev(ruta string) int64 {
	datos, err := os.ReadFile(ruta)
	if err != nil {
		return 0
	}
	rev, err := strconv.ParseInt(strings.TrimSpace(string(datos)), 10, 64)
	if err != nil {
		return 0
	}
	return max(rev, 0)
}

// guardarRev reemplaza el fichero de golpe: un corte no lo deja a medias.
func guardarRev(ruta string, rev int64) error {
	if err := os.MkdirAll(filepath.Dir(ruta), 0o700); err != nil {
		return err
	}
	if err := os.WriteFile(ruta+".nuevo", []byte(strconv.FormatInt(rev, 10)+"\n"), 0o600); err != nil {
		return err
	}
	return os.Rename(ruta+".nuevo", ruta)
}
