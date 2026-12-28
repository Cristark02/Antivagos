package main

import (
	"crypto/rand"
	"encoding/base32"
	"errors"
	"io/fs"
	"os"
	"path/filepath"
	"strconv"
	"strings"
)

var errSinCodigo = errors.New("falta el código de emparejamiento")

// leerCodigo da el código de emparejamiento: el guardado o, para probar, el de
// FOCO_CODIGO.
func leerCodigo() (string, error) {
	if c := os.Getenv("FOCO_CODIGO"); c != "" {
		return c, nil
	}
	ruta, err := rutaCodigo()
	if err != nil {
		return "", err
	}
	datos, err := os.ReadFile(ruta)
	if err != nil && !errors.Is(err, fs.ErrNotExist) {
		return "", err
	}
	codigo := strings.TrimSpace(string(datos))
	if codigo == "" {
		return "", errSinCodigo
	}
	return codigo, nil
}

func rutaCodigo() (string, error) {
	dir, err := os.UserConfigDir()
	return filepath.Join(dir, nombre, "codigo"), err
}

// codigoDeSiempre es leerCodigo, pero la primera vez lo crea.
func codigoDeSiempre() (string, error) {
	codigo, err := leerCodigo()
	if !errors.Is(err, errSinCodigo) {
		return codigo, err // si no se puede leer, cambiarlo desemparejaría el móvil
	}
	ruta, err := rutaCodigo()
	if err != nil {
		return "", err
	}
	// Como en install.sh: 80 bits al azar, en grupos de 4 para poder teclearlo.
	azar := make([]byte, 10)
	rand.Read(azar) // nunca falla: si no hay azar, para el programa
	letras := base32.StdEncoding.EncodeToString(azar)
	codigo = letras[:4] + "-" + letras[4:8] + "-" + letras[8:12] + "-" + letras[12:]
	return codigo, reemplazar(ruta, codigo+"\n")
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

func guardarRev(ruta string, rev int64) error {
	return reemplazar(ruta, strconv.FormatInt(rev, 10)+"\n")
}

// reemplazar cambia el fichero de golpe, solo para el usuario: un corte no lo
// deja a medias.
func reemplazar(ruta, texto string) error {
	if err := os.MkdirAll(filepath.Dir(ruta), 0o700); err != nil {
		return err
	}
	if err := os.WriteFile(ruta+".nuevo", []byte(texto), 0o600); err != nil {
		return err
	}
	return os.Rename(ruta+".nuevo", ruta)
}
