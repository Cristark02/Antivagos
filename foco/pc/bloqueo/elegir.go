package bloqueo

import (
	"encoding/json"
	"errors"
	"log"
	"os"
	"path/filepath"
	"strings"
)

// Servicio es uno de la lista y si se bloquea, contando lo elegido.
type Servicio struct {
	ID     string
	Activo bool
}

// Servicios da los de la lista, en su orden. La puede leer cualquiera.
func Servicios(lista string) ([]Servicio, error) {
	l, err := leerElegida(lista)
	if err != nil {
		return nil, err
	}
	var todos []Servicio
	for _, s := range l.Services {
		todos = append(todos, Servicio{s.ID, s.Enabled == nil || *s.Enabled})
	}
	return todos, nil
}

// Elegir pide al ayudante que un servicio se bloquee o deje de hacerlo.
func Elegir(socket, id string, activo bool) error {
	valor := no
	if activo {
		valor = si
	}
	return pedirOk(socket, OrdenServicio+" "+id+" "+valor)
}

// rutaElegidos va aparte de la lista: así una lista nueva no borra lo elegido.
func rutaElegidos(lista string) string {
	return filepath.Join(filepath.Dir(lista), "elegidos.json")
}

func leerElegidos(lista string) map[string]bool {
	var elegidos map[string]bool
	datos, err := os.ReadFile(rutaElegidos(lista))
	if err == nil {
		err = json.Unmarshal(datos, &elegidos)
	}
	if err != nil && !errors.Is(err, os.ErrNotExist) {
		log.Print("No se puede leer lo elegido: ", err)
	}
	if err != nil || elegidos == nil { // mejor bloquear lo de serie que nada
		return map[string]bool{}
	}
	return elegidos
}

// leerElegida es la lista con lo elegido ya puesto.
func leerElegida(ruta string) (Lista, error) {
	l, err := LeerLista(ruta)
	if err != nil {
		return l, err
	}
	elegidos := leerElegidos(ruta)
	for i := range l.Services {
		if activo, ok := elegidos[l.Services[i].ID]; ok {
			l.Services[i].Enabled = &activo
		}
	}
	return l, nil
}

// elegir atiende «service ID on|off». Solo vale un ID que esté en la lista.
func (a *Ayudante) elegir(orden string) error {
	partes := strings.Split(orden, " ")
	if len(partes) != 3 || partes[2] != si && partes[2] != no {
		return errors.New("orden desconocida")
	}
	id, activo := partes[1], partes[2] == si
	servicios, err := Servicios(a.lista)
	if err != nil {
		return err
	}
	for _, s := range servicios {
		if s.ID != id || id == "" {
			continue
		}
		if s.Activo == activo {
			return nil
		}
		if a.bloqueado && !activo {
			return errors.New("durante un foco no se puede quitar")
		}
		elegidos := leerElegidos(a.lista)
		elegidos[id] = activo
		if err := guardarElegidos(a.lista, elegidos); err != nil {
			return err
		}
		if a.bloqueado {
			return a.aplicar()
		}
		return nil
	}
	return errors.New("servicio desconocido")
}

// guardarElegidos reemplaza el fichero de golpe: un corte no lo deja a medias.
func guardarElegidos(lista string, elegidos map[string]bool) error {
	datos, err := json.Marshal(elegidos)
	if err != nil {
		return err
	}
	ruta := rutaElegidos(lista)
	if err := os.WriteFile(ruta+".nuevo", append(datos, '\n'), 0o644); err != nil {
		return err
	}
	return os.Rename(ruta+".nuevo", ruta)
}
