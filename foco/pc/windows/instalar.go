//go:build windows

package main

import (
	"errors"
	"fmt"
	"io/fs"
	"os"
	"path/filepath"
	"strings"
	"time"

	"foco/bloqueo"
)

const (
	exeServicio  = "antivagos-servicio.exe"
	ficheroLista = "blocklist.json"
	regla        = "Antivagos"
	puerto       = "53570" // el de foco/docs/arquitectura.md
)

// rutas es lo que cambia entre el equipo de verdad y las pruebas.
type rutas struct {
	hosts    string
	programa string // solo la cambia un administrador
	datos    string // la del socket
}

func (r rutas) lista() string  { return filepath.Join(r.programa, ficheroLista) }
func (r rutas) socket() string { return filepath.Join(r.datos, "servicio.sock") }

// gestor es lo que se usa del gestor de servicios de Windows.
type gestor interface {
	Crear(ruta string) error // o lo cambia, si ya está
	Arrancar() error
	Parar() error
	Quitar() error // también lo para
}

type correr func(programa string, args ...string) error

// instalar copia el servicio y la lista a donde un usuario normal no puede
// cambiarlos, si no están ya allí, y deja entrar por el cortafuegos solo a app.
func instalar(r rutas, yo, app string, g gestor, ejecutar correr) error {
	if !filepath.IsAbs(app) {
		return errors.New("falta la ruta completa de Antivagos.exe")
	}
	if info, err := os.Stat(app); err != nil || !info.Mode().IsRegular() {
		return fmt.Errorf("no se encuentra %s", app)
	}
	exe, err := os.ReadFile(yo)
	if err != nil {
		return err
	}
	origen := filepath.Join(filepath.Dir(yo), ficheroLista)
	if _, err := bloqueo.LeerLista(origen); err != nil {
		return err
	}
	lista, err := os.ReadFile(origen)
	if err != nil {
		return err
	}
	if err := pararTodo(r, g); err != nil {
		return err
	}
	if err := os.MkdirAll(r.programa, 0o755); err != nil {
		return err
	}
	destino := filepath.Join(r.programa, exeServicio)
	if !strings.EqualFold(yo, destino) {
		if err := errors.Join(os.WriteFile(destino, exe, 0o755), os.WriteFile(r.lista(), lista, 0o644)); err != nil {
			return err
		}
	}
	if err := g.Crear(destino); err != nil {
		return err
	}
	if err := quitarRegla(ejecutar); err != nil {
		return err
	}
	if err := ejecutar("netsh.exe", "advfirewall", "firewall", "add", "rule", "name="+regla, "dir=in", "action=allow",
		"program="+app, "protocol=UDP", "localport="+puerto, "profile=private", "remoteip=localsubnet"); err != nil {
		return err
	}
	return g.Arrancar()
}

// pararTodo para el servicio y limpia hosts, conteste o no: para actualizar.
func pararTodo(r rutas, g gestor) error {
	return errors.Join(g.Parar(), limpiar(r))
}

// quitar deja hosts limpio antes que nada. Si no puede, no toca lo demás: el
// servicio sigue intentándolo. Después sigue aunque algo falle. La carpeta del
// programa la borra el desinstalador.
func quitar(r rutas, g gestor, ejecutar correr) error {
	if err := limpiar(r); err != nil {
		return err
	}
	fallos := []error{g.Quitar(), quitarRegla(ejecutar)}
	// Otra vez, ya sin servicio: la app pudo pedir bloquear entretanto.
	return errors.Join(append(fallos, limpiar(r), os.RemoveAll(r.datos))...)
}

func limpiar(r rutas) error {
	if _, err := os.Stat(r.hosts); errors.Is(err, fs.ErrNotExist) {
		return nil
	}
	return insistir(bloqueo.Hosts{Ruta: r.hosts}.Quitar)
}

func quitarRegla(ejecutar correr) error {
	if ejecutar("netsh.exe", "advfirewall", "firewall", "show", "rule", "name="+regla) != nil {
		return nil // no la hay
	}
	return ejecutar("netsh.exe", "advfirewall", "firewall", "delete", "rule", "name="+regla)
}

// insistir: un antivirus puede tener hosts abierto un momento.
func insistir(f func() error) error {
	var err error
	for range 10 {
		if err = f(); err == nil {
			return nil
		}
		time.Sleep(200 * time.Millisecond)
	}
	return err
}
