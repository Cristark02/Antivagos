package bloqueo

import (
	"bufio"
	"errors"
	"io"
	"net"
	"strings"
	"time"
)

// Pedir manda una orden al ayudante y devuelve su respuesta.
func Pedir(socket, orden string) (string, error) {
	conn, err := net.DialTimeout("unix", socket, plazo)
	if err != nil {
		return "", err
	}
	defer conn.Close()
	conn.SetDeadline(time.Now().Add(plazo))
	if _, err := io.WriteString(conn, orden+"\n"); err != nil {
		return "", err
	}
	linea, err := bufio.NewReader(conn).ReadString('\n')
	return strings.TrimSuffix(linea, "\n"), err
}

func pedirOk(socket, orden string) error {
	respuesta, err := Pedir(socket, orden)
	if err == nil && respuesta != "ok" {
		err = errors.New("el ayudante responde: " + respuesta)
	}
	return err
}
