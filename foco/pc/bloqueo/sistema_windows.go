package bloqueo

import "net"

// En Windows quién puede conectarse lo deciden los permisos del socket y de su
// carpeta, que pone foco/pc/windows.
func autorizado(*net.UnixConn, int) bool { return true }

// Los programas los cierra la app, no el servicio.
func terminar(int) error         { return nil }
func (Procesos) Cerrar([]string) {}
