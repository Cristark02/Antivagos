//go:build windows

// antivagos-servicio: la parte de Antivagos para Windows que corre como
// SYSTEM. Solo edita su bloque de hosts; no abre la red ni cierra programas.
package main

import (
	"context"
	"errors"
	"fmt"
	"io"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"time"

	"foco/bloqueo"

	"golang.org/x/sys/windows"
	"golang.org/x/sys/windows/svc"
)

func main() {
	if err := principal(os.Args[1:]); err != nil {
		fmt.Fprintln(os.Stderr, "Error:", err)
		os.Exit(1)
	}
}

func principal(args []string) error {
	r, err := rutasDeVerdad()
	if err != nil {
		return err
	}
	if esServicio, err := svc.IsWindowsService(); err != nil {
		return err
	} else if esServicio {
		return svc.Run(nombre, servicio{r})
	}
	if len(args) == 2 && args[0] == "probar" {
		return probar(args[1])
	}
	instala := len(args) == 2 && args[0] == "instalar"
	if !instala && !(len(args) == 1 && (args[0] == "quitar" || args[0] == "parar")) {
		return errors.New("uso: " + exeServicio + " instalar RUTA_DE_ANTIVAGOS.EXE | parar | quitar")
	}
	if !windows.GetCurrentProcessToken().IsElevated() {
		return errors.New("hay que abrir PowerShell como administrador")
	}
	if args[0] == "parar" {
		return pararTodo(r, scm{})
	}
	if !instala {
		if err := quitar(r, scm{}, enSistema); err != nil {
			return err
		}
		fmt.Println("Quitado. hosts queda sin nada de Antivagos.")
		return nil
	}
	yo, err := os.Executable()
	if err != nil {
		return err
	}
	if err := instalar(r, yo, args[1], scm{}, enSistema); err != nil {
		return err
	}
	fmt.Println("Instalado y en marcha.")
	return nil
}

// probar sirve con el hosts y la lista de una carpeta, sin administrador y sin
// tocar nada del sistema: para los tests de la app. Acaba al cerrarse su entrada.
func probar(carpeta string) error {
	ctx, parar := context.WithCancel(context.Background())
	defer parar()
	go func() {
		io.Copy(io.Discard, os.Stdin)
		parar()
	}()
	r := rutas{hosts: filepath.Join(carpeta, "hosts"), programa: carpeta, datos: carpeta}
	return servir(ctx, r, sddlSocket, func() {}, func() { fmt.Println("listo") })
}

func rutasDeVerdad() (rutas, error) {
	sistema, err1 := windows.GetSystemDirectory()
	programas, err2 := windows.KnownFolderPath(windows.FOLDERID_ProgramFiles, 0)
	datos, err3 := windows.KnownFolderPath(windows.FOLDERID_ProgramData, 0)
	return rutas{
		hosts:    filepath.Join(sistema, "drivers", "etc", "hosts"),
		programa: filepath.Join(programas, "Antivagos"),
		datos:    filepath.Join(datos, "Antivagos"),
	}, errors.Join(err1, err2, err3)
}

// enSistema ejecuta un programa de System32, por su ruta completa.
func enSistema(programa string, args ...string) error {
	return enPlazo(time.Minute, programa, args...)
}

// enPlazo lo corta si no ha acabado a tiempo.
func enPlazo(plazo time.Duration, programa string, args ...string) error {
	ctx, parar := context.WithTimeout(context.Background(), plazo)
	defer parar()
	sistema, err := windows.GetSystemDirectory()
	if err != nil {
		return err
	}
	if salida, err := exec.CommandContext(ctx, filepath.Join(sistema, programa), args...).CombinedOutput(); err != nil {
		return fmt.Errorf("%s: %w: %s", programa, err, salida)
	}
	return nil
}

// servicio es lo que ve el gestor de servicios.
type servicio struct{ r rutas }

func (s servicio) Execute(_ []string, pedidos <-chan svc.ChangeRequest, estado chan<- svc.Status) (bool, uint32) {
	estado <- svc.Status{State: svc.StartPending}
	if err := prepararCarpeta(s.r.datos, sddlCarpeta); err != nil {
		return true, 1
	}
	if f, err := os.Create(filepath.Join(s.r.datos, "servicio.log")); err == nil {
		defer f.Close()
		log.SetOutput(&tope{f, 256 << 10})
	}
	ctx, parar := context.WithCancel(context.Background())
	defer parar()
	fin := make(chan error, 1)
	go func() {
		fin <- servir(ctx, s.r, sddlSocket, vaciarDNS, func() {
			estado <- svc.Status{State: svc.Running, Accepts: svc.AcceptStop | svc.AcceptShutdown}
		})
	}()
	for {
		select {
		case p := <-pedidos:
			switch p.Cmd {
			case svc.Interrogate:
				estado <- p.CurrentStatus
			case svc.Stop, svc.Shutdown:
				log.Print("Windows pide parar: orden ", p.Cmd) // 1, a mano; 5, al apagar
				estado <- svc.Status{State: svc.StopPending, WaitHint: 10_000}
				parar()
			}
		case err := <-fin: // ya ha limpiado hosts
			if err != nil {
				log.Print(err)
				return true, 2
			}
			return false, 0
		}
	}
}

// servir limpia lo que quedara de antes y atiende el socket hasta que acabe ctx.
// Al salir vuelve a limpiar.
func servir(ctx context.Context, r rutas, sddl string, vaciar, listo func()) error {
	ayudante := bloqueo.NuevoAyudante(bloqueo.Hosts{Ruta: r.hosts}, r.lista(), 0, time.Now)
	ayudante.AlCambiar = vaciar
	if err := insistir(ayudante.Arrancar); err != nil {
		log.Print("No se pudo limpiar hosts: ", err) // la app recibirá el error al bloquear
	}
	oyente, err := bloqueo.Escuchar(r.socket())
	if err != nil {
		return err
	}
	// Hasta aquí solo valen los permisos de la carpeta, más estrictos.
	if err := proteger(r.socket(), sddl); err != nil {
		oyente.Close()
		return err
	}
	listo()
	err = ayudante.Servir(ctx, oyente)
	// Al salir limpia. Si hosts estaba ocupado, insiste: después no queda nadie.
	if estado := ayudante.Orden(bloqueo.OrdenEstado); estado != "unblocked" {
		return insistir(ayudante.Arrancar)
	}
	return err
}

// vaciarDNS se llama con el ayudante ocupado: si se colgara, nadie desbloquearía.
func vaciarDNS() {
	if err := enPlazo(5*time.Second, "ipconfig.exe", "/flushdns"); err != nil {
		log.Print(err)
	}
}

// tope deja de escribir al llegar a un tamaño: el registro no puede llenar el disco.
type tope struct {
	w     io.Writer
	queda int
}

func (t *tope) Write(p []byte) (int, error) {
	if t.queda < len(p) {
		return len(p), nil
	}
	t.queda -= len(p)
	return t.w.Write(p)
}
