// Foco para Linux: sincroniza Focus Timer con el móvil y bloquea durante el foco.
package main

import (
	"context"
	"crypto/sha256"
	"fmt"
	"log"
	"os"
	"os/signal"
	"path/filepath"
	"sync/atomic"
	"syscall"
	"time"

	"foco/bloqueo"
	"foco/focustimer"
	"foco/respaldo"
	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const (
	nombre  = "foco"
	version = "2.1.1" // como app-versionName, en gradle/libs.versions.toml, salvo el último número
)

func main() {
	log.SetFlags(log.Ltime)
	var err error
	switch args := os.Args[1:]; {
	case len(args) == 0:
		err = sincronizar()
	case args[0] == "helper":
		err = ayudar(args[1:])
	case args[0] == "version" && len(args) == 1:
		fmt.Println(version)
	case args[0] == "activar" && len(args) == 1:
		err = activar(os.Getenv("PKEXEC_UID"), usuarioAyudante, reiniciarAyudante)
	case args[0] == "ventana" && len(args) == 1:
		respaldo.ArrancarServicio()
		err = respaldo.Ventana(respaldo.Principal)
	case args[0] == "qr" && len(args) == 1:
		err = respaldo.Ventana(respaldo.Sync)
	case args[0] == "emparejar" && len(args) == 1:
		err = respaldo.Ventana(respaldo.Pair)
	default:
		err = fmt.Errorf("uso: %s [ventana|qr|emparejar|activar|version|helper]", nombre)
	}
	if err != nil {
		fmt.Fprintf(os.Stderr, "%s: %v\n", nombre, err)
		os.Exit(1)
	}
}

// equipo da un device estable sin guardar nada. El id de la máquina es privado:
// solo sale un resumen.
func equipo(idMaquina string) string {
	return fmt.Sprintf("pc-%x", sha256.Sum256([]byte(nombre+idMaquina)))[:len("pc-")+8]
}

func sincronizar() error {
	codigo, err := codigoDeSiempre()
	if err != nil {
		return err
	}
	ficheroRev, err := rutaRev()
	if err != nil {
		return err
	}
	id, err := os.ReadFile("/etc/machine-id")
	if err != nil {
		return err
	}
	dir, err := os.UserConfigDir()
	if err != nil {
		return err
	}
	casa, err := os.UserHomeDir()
	if err != nil {
		return err
	}
	bus, err := focustimer.Conectar()
	if err != nil {
		return err
	}
	defer bus.Close()
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	return servir(ctx, bus, ajustes{codigo: codigo, equipo: equipo(string(id)), rev: ficheroRev,
		sinAviso:  filepath.Join(dir, nombre, "sin-aviso"),
		ajustesFT: filepath.Join(casa, ".var/app", focustimer.Nombre, "config/glib-2.0/settings/keyfile"), socket: socketAyudante, lista: listaBloqueo,
		abrirRed: func() (sincro.Transporte, error) {
			red, err := sincro.AbrirUDP(nil, sincro.PuertoMulticast)
			if err != nil {
				return nil, err // no un *UDP nil dentro de la interfaz
			}
			return red, nil
		}})
}

// ajustes es lo que cambia entre el equipo de verdad y las pruebas.
type ajustes struct {
	codigo, equipo                          string
	rev, sinAviso, ajustesFT, socket, lista string // rutas
	abrirRed                                func() (sincro.Transporte, error)
}

func servir(ctx context.Context, bus *dbus.Conn, a ajustes) error {
	enlace := sincro.NuevoEnlace(a.abrirRed, 5*time.Second)
	enlace.Huella = sincro.Huella(sincro.Reloj)
	puente := focustimer.NuevoPuente(bus)
	nodo := sincro.NuevoNodo(a.equipo, a.codigo, enlace, sincro.Reloj, puente.Aplicar)
	nodo.Restaurar(leerRev(a.rev))

	var sinBloqueo atomic.Value // lo último que falló, para la ventana
	sinBloqueo.Store("")
	fin := make(chan error, 2)
	go func() { fin <- enlace.Servir(ctx, nodo) }()
	go func() { fin <- puente.Servir(ctx, nodo) }()
	go vigilar(ctx, nodo, bloqueo.NuevaGuardia(a.socket, time.Now), a.rev, &sinBloqueo)
	go func() {
		panel := respaldo.Panel{Nodo: nodo, Codigo: a.codigo, Version: version, Socket: a.socket, Lista: a.lista,
			SinAviso: a.sinAviso, AjustesFT: a.ajustesFT, Ordenar: puente.Ordenar, HayRed: sincro.HayRed, FalloBloqueo: func() string { return sinBloqueo.Load().(string) },
			PorActivar: func() bool { return porActivar(unidadPaquete, unidadAMano, usuarioAyudante, os.Getuid()) }}
		if err := respaldo.Servir(ctx, panel); err != nil {
			log.Print("Sin ventana ni QR de respaldo: ", err)
		}
	}()
	return <-fin
}

// vigilar pide bloquear o desbloquear según la cuenta del nodo, que sigue aunque
// Focus Timer esté cerrado. De paso guarda el rev cuando cambia.
func vigilar(ctx context.Context, nodo *sincro.Nodo, guardia *bloqueo.Guardia, ficheroRev string, sinBloqueo *atomic.Value) {
	reloj := time.NewTicker(500 * time.Millisecond)
	defer reloj.Stop()
	ultimo, guardado := "", nodo.Rev()
	for {
		select {
		case <-ctx.Done():
			return
		case <-reloj.C:
		}
		if rev := nodo.Rev(); rev != guardado {
			if err := guardarRev(ficheroRev, rev); err != nil {
				log.Print("No se pudo guardar el rev: ", err)
			} else {
				guardado = rev
			}
		}
		fallo := ""
		if err := guardia.Revisar(nodo.Estado()); err != nil {
			fallo = err.Error()
		}
		if fallo != ultimo && fallo != "" {
			log.Print("Sin bloqueo: ", fallo)
		}
		ultimo = fallo
		sinBloqueo.Store(fallo)
	}
}
