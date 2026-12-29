package bloqueo

// Procesos cierra los de un usuario por su nombre.
type Procesos struct {
	Dir   string // /proc
	UID   int
	Matar func(pid int) error
}
