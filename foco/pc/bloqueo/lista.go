package bloqueo

import (
	"encoding/json"
	"fmt"
	"os"
	"slices"
)

// Lista es blocklist.json, compartida con Android.
type Lista struct {
	Version  int `json:"version"`
	Services []struct {
		ID        string   `json:"id"`
		Enabled   *bool    `json:"enabled"` // si falta, activado
		Domains   []string `json:"domains"`
		LinuxProc []string `json:"linux_proc"`
	} `json:"services"`
}

func LeerLista(ruta string) (Lista, error) {
	var l Lista
	datos, err := os.ReadFile(ruta)
	if err != nil {
		return l, err
	}
	if err := json.Unmarshal(datos, &l); err != nil {
		return l, fmt.Errorf("%s: %w", ruta, err)
	}
	if l.Version != 1 {
		return l, fmt.Errorf("%s: versión %d desconocida", ruta, l.Version)
	}
	return l, nil
}

// Dominios de los servicios activados, sin repetir.
func (l Lista) Dominios() []string { return l.juntar(false) }

// Procesos que hay que cerrar.
func (l Lista) Procesos() []string { return l.juntar(true) }

func (l Lista) juntar(procesos bool) []string {
	var todo []string
	for _, s := range l.Services {
		if s.Enabled != nil && !*s.Enabled {
			continue
		}
		de := s.Domains
		if procesos {
			de = s.LinuxProc
		}
		for _, v := range de {
			if !slices.Contains(todo, v) {
				todo = append(todo, v)
			}
		}
	}
	return todo
}
