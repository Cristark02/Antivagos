package bloqueo

import (
	"log"
	"os"
	"path/filepath"
	"slices"
	"strconv"
	"strings"
	"syscall"
)

// El núcleo corta el nombre de un proceso a 15 letras.
const largoComm = 15

// Procesos cierra los de un usuario por su nombre.
type Procesos struct {
	Dir   string // /proc
	UID   int
	Matar func(pid int) error
}

func terminar(pid int) error { return syscall.Kill(pid, syscall.SIGTERM) }

func (p Procesos) Cerrar(nombres []string) {
	if len(nombres) == 0 {
		return
	}
	cortos := make([]string, len(nombres))
	for i, n := range nombres {
		cortos[i] = n[:min(len(n), largoComm)]
	}
	entradas, err := os.ReadDir(p.Dir)
	if err != nil {
		log.Print(err)
		return
	}
	for _, e := range entradas {
		pid, err := strconv.Atoi(e.Name())
		if err != nil {
			continue
		}
		// Un proceso puede acabar mientras se mira: los errores se saltan.
		info, err := e.Info()
		if err != nil {
			continue
		}
		if s, ok := info.Sys().(*syscall.Stat_t); !ok || int(s.Uid) != p.UID {
			continue
		}
		comm, err := os.ReadFile(filepath.Join(p.Dir, e.Name(), "comm"))
		if err != nil || !slices.Contains(cortos, strings.TrimSuffix(string(comm), "\n")) {
			continue
		}
		if err := p.Matar(pid); err != nil {
			log.Print("No se pudo cerrar ", pid, ": ", err)
		}
	}
}
