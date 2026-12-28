package main

import (
	"context"
	"errors"
	"flag"
	"os"
	"os/signal"
	"syscall"
	"time"

	"foco/bloqueo"
)

const (
	socketAyudante = "/run/foco/helper.sock"
	listaBloqueo   = "/etc/foco/blocklist.json"
)

// ayudar es «foco helper», la parte que corre como root.
func ayudar(args []string) error {
	opciones := flag.NewFlagSet(nombre+" helper", flag.ContinueOnError)
	uid := opciones.Int("uid", -1, "usuario al que se atiende")
	hosts := opciones.String("hosts", "/etc/hosts", "fichero hosts")
	lista := opciones.String("lista", listaBloqueo, "lista de bloqueo")
	socket := opciones.String("socket", socketAyudante, "socket Unix")
	limpiar := opciones.Bool("limpiar", false, "quita el bloqueo y sale")
	if err := opciones.Parse(args); err != nil {
		return err
	}
	if *limpiar {
		return bloqueo.Hosts{Ruta: *hosts}.Quitar()
	}
	if *uid < 0 {
		return errors.New("falta --uid")
	}
	ayudante := bloqueo.NuevoAyudante(bloqueo.Hosts{Ruta: *hosts}, *lista, *uid, time.Now)
	if err := ayudante.Arrancar(); err != nil {
		return err
	}
	oyente, err := bloqueo.Escuchar(*socket)
	if err != nil {
		return err
	}
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()
	return ayudante.Servir(ctx, oyente)
}
