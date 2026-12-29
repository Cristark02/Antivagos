package bloqueo

import (
	"errors"
	"net"
	"syscall"
)

func autorizado(conn *net.UnixConn, uid int) bool {
	de, err := quien(conn)
	return err == nil && de == uid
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
