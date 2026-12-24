// Foco para Linux: sincroniza Focus Timer con el móvil y bloquea durante el foco.
package main

import (
	"context"
	"crypto/sha256"
	"errors"
	"fmt"
	"log"
	"os"
	"os/signal"
	"syscall"
	"time"

	"foco/bloqueo"
	"foco/focustimer"
	"foco/sincro"
)

const nombre = "foco"

func main() {
	log.SetFlags(log.Ltime)
	var err error
	switch args := os.Args[1:]; {
	case len(args) == 0:
		err = sincronizar()
	case args[0] == "helper":
		err = ayudar(args[1:])
	default:
		err = fmt.Errorf("uso: %s [helper]", nombre)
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
	codigo := os.Getenv("FOCO_CODIGO")
	if codigo == "" {
		return errors.New("falta el código de emparejamiento en FOCO_CODIGO")
	}
	id, err := os.ReadFile("/etc/machine-id")
	if err != nil {
		return err
	}
	bus, err := focustimer.Conectar()
	if err != nil {
		return err
	}
	defer bus.Close()
	red, err := sincro.AbrirUDP(nil, sincro.PuertoMulticast)
	if err != nil {
		return err
	}
	defer red.Cerrar()

	puente := focustimer.NuevoPuente(bus)
	nodo := sincro.NuevoNodo(equipo(string(id)), codigo, red, time.Now, puente.Aplicar)
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()

	fin := make(chan error, 2)
	go func() { fin <- red.Servir(nodo) }()
	go func() { fin <- puente.Servir(ctx, nodo) }()
	go vigilar(ctx, nodo, bloqueo.NuevaGuardia(socketAyudante, time.Now))
	nodo.Hola()
	return <-fin
}

// vigilar pide bloquear o desbloquear según la cuenta del nodo, que sigue aunque
// Focus Timer esté cerrado.
func vigilar(ctx context.Context, nodo *sincro.Nodo, guardia *bloqueo.Guardia) {
	reloj := time.NewTicker(500 * time.Millisecond)
	defer reloj.Stop()
	ultimo := ""
	for {
		select {
		case <-ctx.Done():
			return
		case <-reloj.C:
		}
		fallo := ""
		if err := guardia.Revisar(nodo.Estado()); err != nil {
			fallo = err.Error()
		}
		if fallo != ultimo && fallo != "" {
			log.Print("Sin bloqueo: ", fallo)
		}
		ultimo = fallo
	}
}
