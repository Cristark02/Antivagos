package sincro

import (
	"fmt"
	"net"
	"syscall"
	"time"
	"unsafe"
)

const (
	relojArranque = 7 // CLOCK_BOOTTIME: como el monótono, pero cuenta la suspensión
	siesta        = 10 * time.Second
)

// Reloj da el tiempo desde que arrancó el equipo, también el suspendido, como
// elapsedRealtime en Android. Con time.Now las diferencias no cuentan la
// suspensión: al despertar, el PC corregiría al móvil con una cuenta atrasada.
func Reloj() time.Time {
	var t syscall.Timespec
	_, _, fallo := syscall.Syscall(syscall.SYS_CLOCK_GETTIME, relojArranque, uintptr(unsafe.Pointer(&t)), 0)
	if fallo != 0 {
		return time.Now() // Linux lo tiene desde 2.6.39
	}
	return time.Unix(t.Unix())
}

// Huella da una función que devuelve otro valor cuando hay que volver a abrir
// la red: el multicast saldría por otra interfaz o el equipo ha estado
// suspendido. Hay que llamarla más a menudo que cada 10 s.
func Huella(ahora func() time.Time) func() string {
	ultima, siestas := ahora(), 0
	return func() string {
		t := ahora()
		if t.Sub(ultima) > siesta {
			siestas++
		}
		ultima = t
		return fmt.Sprint(siestas, " ", origen())
	}
}

// HayRed dice si el multicast tendría por dónde salir.
func HayRed() bool { return origen() != "" }

// origen es la dirección desde la que el sistema enviaría al grupo, o nada sin
// red. Conectar un socket UDP no envía nada.
func origen() string {
	conn, err := net.DialUDP("udp4", nil, &net.UDPAddr{IP: net.ParseIP(GrupoMulticast), Port: PuertoMulticast})
	if err != nil {
		return ""
	}
	defer conn.Close()
	return conn.LocalAddr().(*net.UDPAddr).IP.String()
}
