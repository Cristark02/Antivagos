// Foco para Linux: sincroniza Focus Timer con el móvil y bloquea durante el foco.
package main

import (
	"context"
	"crypto/sha256"
	"fmt"
	"log"
	"os"
	"os/signal"
	"syscall"
	"time"

	"foco/bloqueo"
	"foco/focustimer"
	"foco/respaldo"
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
	case args[0] == "qr" && len(args) == 1:
		err = respaldo.Ventana(respaldo.Sync)
	case args[0] == "emparejar" && len(args) == 1:
		err = respaldo.Ventana(respaldo.Pair)
	default:
		err = fmt.Errorf("uso: %s [qr|emparejar|helper]", nombre)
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
	codigo, err := leerCodigo()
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
	bus, err := focustimer.Conectar()
	if err != nil {
		return err
	}
	defer bus.Close()
	enlace := sincro.NuevoEnlace(func() (sincro.Transporte, error) {
		red, err := sincro.AbrirUDP(nil, sincro.PuertoMulticast)
		if err != nil {
			return nil, err // no un *UDP nil dentro de la interfaz
		}
		return red, nil
	}, 5*time.Second)
	enlace.Huella = sincro.Huella(sincro.Reloj)

	puente := focustimer.NuevoPuente(bus)
	nodo := sincro.NuevoNodo(equipo(string(id)), codigo, enlace, sincro.Reloj, puente.Aplicar)
	nodo.Restaurar(leerRev(ficheroRev))
	ctx, parar := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer parar()

	fin := make(chan error, 2)
	go func() { fin <- enlace.Servir(ctx, nodo) }()
	go func() { fin <- puente.Servir(ctx, nodo) }()
	go vigilar(ctx, nodo, bloqueo.NuevaGuardia(socketAyudante, time.Now), ficheroRev)
	go func() {
		if err := respaldo.Servir(ctx, nodo, codigo); err != nil {
			log.Print("Sin QR de respaldo: ", err)
		}
	}()
	return <-fin
}

// vigilar pide bloquear o desbloquear según la cuenta del nodo, que sigue aunque
// Focus Timer esté cerrado. De paso guarda el rev cuando cambia.
func vigilar(ctx context.Context, nodo *sincro.Nodo, guardia *bloqueo.Guardia, ficheroRev string) {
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
	}
}
