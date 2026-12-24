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

	"foco/focustimer"
	"foco/sincro"
)

const nombre = "foco"

func main() {
	log.SetFlags(log.Ltime)
	if err := sincronizar(); err != nil {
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
	nodo.Hola()
	return <-fin
}
