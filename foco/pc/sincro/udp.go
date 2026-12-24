package sincro

import (
	"errors"
	"net"
	"syscall"
	"time"
)

const (
	GrupoMulticast  = "239.255.70.67"
	PuertoMulticast = 53570
)

const cadaTick = 50 * time.Millisecond

// UDP es la Red por multicast en una interfaz.
type UDP struct {
	conn  *net.UDPConn
	grupo *net.UDPAddr
}

// AbrirUDP se une al grupo en ifi; con nil elige el sistema.
func AbrirUDP(ifi *net.Interface, puerto int) (*UDP, error) {
	grupo := &net.UDPAddr{IP: net.ParseIP(GrupoMulticast), Port: puerto}
	conn, err := net.ListenMulticastUDP("udp4", ifi, grupo)
	if err != nil {
		return nil, err
	}
	// Go desactiva la copia local; hace falta para dos procesos en un equipo.
	if err := opciones(conn, map[int]int{syscall.IP_MULTICAST_LOOP: 1, syscall.IP_MULTICAST_TTL: 1}); err != nil {
		conn.Close()
		return nil, err
	}
	return &UDP{conn, grupo}, nil
}

func opciones(conn *net.UDPConn, valores map[int]int) error {
	crudo, err := conn.SyscallConn()
	if err != nil {
		return err
	}
	var fallo error
	err = crudo.Control(func(fd uintptr) {
		for opcion, valor := range valores {
			fallo = errors.Join(fallo, syscall.SetsockoptInt(int(fd), syscall.IPPROTO_IP, opcion, valor))
		}
	})
	return errors.Join(err, fallo)
}

func (u *UDP) Enviar(datos []byte) error {
	_, err := u.conn.WriteToUDP(datos, u.grupo)
	return err
}

// Servir entrega a n lo que llega y le da sus Tick, hasta Cerrar.
func (u *UDP) Servir(n *Nodo) error {
	fin := make(chan struct{})
	defer close(fin)
	go func() {
		reloj := time.NewTicker(cadaTick)
		defer reloj.Stop()
		for {
			select {
			case <-reloj.C:
				n.Tick()
			case <-fin:
				return
			}
		}
	}()

	bufer := make([]byte, 2048) // un mensaje ocupa unos 250 bytes
	for {
		largo, _, err := u.conn.ReadFromUDP(bufer)
		if errors.Is(err, net.ErrClosed) {
			return nil
		}
		if err != nil {
			return err
		}
		n.Recibir(bufer[:largo])
	}
}

func (u *UDP) Cerrar() error {
	return u.conn.Close()
}
