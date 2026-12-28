package bloqueo

import (
	"bufio"
	"context"
	"errors"
	"io"
	"log"
	"net"
	"os"
	"strings"
	"sync"
	"syscall"
	"time"
)

const (
	sinSeñales = 30 * time.Second // sin un block en este tiempo, desbloquea
	cadaRepaso = time.Second
	plazo      = 5 * time.Second // para cada conexión

	OrdenBloquear    = "block"
	OrdenDesbloquear = "unblock"
	OrdenEstado      = "status"
	OrdenServicio    = "service" // seguida de un servicio de la lista y on u off

	si, no = "on", "off"
)

// Ayudante es la parte que corre como root. Del usuario solo admite estas
// órdenes; qué dominios y procesos son los lee él de su lista.
type Ayudante struct {
	hosts    Hosts
	lista    string
	uid      int // el único usuario al que atiende
	ahora    func() time.Time
	Procesos Procesos

	mu        sync.Mutex
	bloqueado bool
	señal     time.Time
	cerrar    []string
}

func NuevoAyudante(h Hosts, lista string, uid int, ahora func() time.Time) *Ayudante {
	return &Ayudante{hosts: h, lista: lista, uid: uid, ahora: ahora,
		Procesos: Procesos{Dir: "/proc", UID: uid, Matar: terminar}}
}

// Arrancar limpia lo que dejara una ejecución anterior.
func (a *Ayudante) Arrancar() error {
	a.mu.Lock()
	defer a.mu.Unlock()
	return a.desbloquear()
}

// Orden atiende una orden y devuelve la respuesta.
func (a *Ayudante) Orden(orden string) string {
	a.mu.Lock()
	defer a.mu.Unlock()
	var err error
	switch orden {
	case OrdenBloquear:
		err = a.bloquear()
	case OrdenDesbloquear:
		err = a.desbloquear()
	case OrdenEstado:
		if a.bloqueado {
			return "blocked"
		}
		return "unblocked"
	default:
		if !strings.HasPrefix(orden, OrdenServicio+" ") {
			return "error: orden desconocida"
		}
		err = a.elegir(orden)
	}
	if err != nil {
		log.Printf("%q: %v", orden, err)
		return "error: " + err.Error()
	}
	return "ok"
}

// Tick desbloquea si faltan señales y, si no, vuelve a cerrar lo que se haya abierto.
func (a *Ayudante) Tick() {
	a.mu.Lock()
	defer a.mu.Unlock()
	if !a.bloqueado {
		return
	}
	if a.ahora().Sub(a.señal) < sinSeñales {
		a.Procesos.Cerrar(a.cerrar)
		return
	}
	log.Print("Sin señales de foco: desbloqueo")
	if err := a.desbloquear(); err != nil {
		log.Print(err) // se reintenta en el siguiente
	}
}

func (a *Ayudante) bloquear() error {
	if err := a.aplicar(); err != nil {
		return err
	}
	a.señal = a.ahora()
	return nil
}

func (a *Ayudante) aplicar() error {
	// Se lee cada vez: así valen los cambios del usuario sin reiniciar nada.
	l, err := leerElegida(a.lista)
	if err != nil {
		return err
	}
	if err := a.hosts.Aplicar(l.Dominios()); err != nil {
		return err
	}
	a.bloqueado, a.cerrar = true, l.Procesos()
	a.Procesos.Cerrar(a.cerrar)
	return nil
}

func (a *Ayudante) desbloquear() error {
	if err := a.hosts.Quitar(); err != nil {
		return err
	}
	a.bloqueado = false
	return nil
}

// Escuchar abre el socket. Puede conectarse cualquiera: quién es se comprueba
// con sus credenciales.
func Escuchar(socket string) (*net.UnixListener, error) {
	// El de una ejecución anterior impediría escuchar.
	if info, err := os.Lstat(socket); err == nil && info.Mode()&os.ModeSocket != 0 {
		os.Remove(socket)
	}
	oyente, err := net.ListenUnix("unix", &net.UnixAddr{Name: socket, Net: "unix"})
	if err != nil {
		return nil, err
	}
	if err := os.Chmod(socket, 0o666); err != nil {
		oyente.Close()
		return nil, err
	}
	return oyente, nil
}

// Servir atiende el socket hasta que acabe ctx, y al salir desbloquea.
func (a *Ayudante) Servir(ctx context.Context, oyente *net.UnixListener) error {
	ctx, parar := context.WithCancel(ctx)
	var hilos sync.WaitGroup
	hilos.Add(1)
	go func() {
		defer hilos.Done()
		reloj := time.NewTicker(cadaRepaso)
		defer reloj.Stop()
		for {
			select {
			case <-reloj.C:
				a.Tick()
			case <-ctx.Done():
				oyente.Close()
				return
			}
		}
	}()

	var fallo error
	for {
		conn, err := oyente.AcceptUnix()
		if err != nil {
			if !errors.Is(err, net.ErrClosed) {
				fallo = err
			}
			break
		}
		hilos.Add(1)
		go func() {
			defer hilos.Done()
			a.atender(conn)
		}()
	}
	parar()
	hilos.Wait()
	return errors.Join(fallo, a.Arrancar())
}

func (a *Ayudante) atender(conn *net.UnixConn) {
	defer conn.Close()
	conn.SetDeadline(time.Now().Add(plazo))
	// Las órdenes son cortas: lo que pase de aquí no acaba en salto de línea.
	linea, err := bufio.NewReader(io.LimitReader(conn, 64)).ReadString('\n')
	if err != nil {
		return
	}
	respuesta := "error: usuario no autorizado"
	if uid, err := quien(conn); err == nil && uid == a.uid {
		respuesta = a.Orden(strings.TrimSuffix(linea, "\n"))
	}
	io.WriteString(conn, respuesta+"\n")
}

// quien da el usuario del otro extremo, según el núcleo.
func quien(conn *net.UnixConn) (int, error) {
	crudo, err := conn.SyscallConn()
	if err != nil {
		return 0, err
	}
	var cred *syscall.Ucred
	var fallo error
	err = crudo.Control(func(fd uintptr) {
		cred, fallo = syscall.GetsockoptUcred(int(fd), syscall.SOL_SOCKET, syscall.SO_PEERCRED)
	})
	if err := errors.Join(err, fallo); err != nil {
		return 0, err
	}
	return int(cred.Uid), nil
}
