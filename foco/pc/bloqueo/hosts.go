// Package bloqueo corta las webs y apps de la lista durante el foco.
package bloqueo

import (
	"fmt"
	"io"
	"os"
	"regexp"
	"strings"
)

const (
	inicio = "# >>> foco >>>"
	// El fichero no acababa en salto de línea: al quitar hay que llevarse el puesto.
	inicioSinSalto = inicio + " sin-salto"
	fin            = "# <<< foco <<<"
	// Con menos, un corte no se distingue de un comentario del usuario.
	minimoInicio = len("# >>> ")

	nulo4, nulo6 = "0.0.0.0 ", ":: "
)

var dominioValido = regexp.MustCompile(`^[a-z0-9-]+(\.[a-z0-9-]+)+$`)

// Hosts es el fichero hosts que se edita. Se escribe siempre sobre el mismo
// fichero, sin reemplazarlo, y solo desde donde cambia: lo que hay antes del
// bloque no corre peligro si se corta a medias.
type Hosts struct{ Ruta string }

// Aplicar deja al final del fichero un bloque que anula los dominios.
func (h Hosts) Aplicar(dominios []string) error {
	var bloque strings.Builder
	for _, d := range dominios {
		if !dominioValido.MatchString(d) {
			return fmt.Errorf("dominio no válido: %q", d)
		}
		bloque.WriteString(nulo4 + d + "\n" + nulo6 + d + "\n")
	}
	return h.cambiar(func(actual string) string {
		resto := sinBloque(actual)
		marca := inicio
		if resto != "" && !strings.HasSuffix(resto, "\n") {
			resto, marca = resto+"\n", inicioSinSalto
		}
		return resto + marca + "\n" + bloque.String() + fin + "\n"
	})
}

// Quitar borra el bloque, entero o a medias.
func (h Hosts) Quitar() error {
	return h.cambiar(sinBloque)
}

// Bloqueado dice si hay bloque.
func (h Hosts) Bloqueado() (bool, error) {
	datos, err := os.ReadFile(h.Ruta)
	if err != nil {
		return false, err
	}
	return sinBloque(string(datos)) != string(datos), nil
}

func (h Hosts) cambiar(como func(string) string) (err error) {
	f, err := os.OpenFile(h.Ruta, os.O_RDWR, 0)
	if err != nil {
		return err
	}
	defer func() {
		if errCierre := f.Close(); err == nil {
			err = errCierre
		}
	}()
	datos, err := io.ReadAll(f)
	if err != nil {
		return err
	}
	antes, despues := string(datos), como(string(datos))
	if antes == despues {
		return nil
	}
	igual := 0
	for igual < len(antes) && igual < len(despues) && antes[igual] == despues[igual] {
		igual++
	}
	if _, err := f.WriteAt([]byte(despues[igual:]), int64(igual)); err != nil {
		return err
	}
	if err := f.Truncate(int64(len(despues))); err != nil {
		return err
	}
	return f.Sync()
}

func sinBloque(s string) string {
	for {
		desde, marca := buscarInicio(s)
		if desde < 0 {
			return s
		}
		hasta := desde + len(marca)
		if hasta < len(s) {
			hasta++ // el salto de la marca
		}
		for hasta < len(s) {
			linea, _, entera := strings.Cut(s[hasta:], "\n")
			nuestra := strings.HasPrefix(linea, nulo4) || strings.HasPrefix(linea, nulo6) ||
				!entera && (strings.HasPrefix(nulo4, linea) || strings.HasPrefix(nulo6, linea) || strings.HasPrefix(fin, linea))
			if !nuestra && linea != fin {
				break
			}
			hasta += len(linea)
			if entera {
				hasta++
			}
			if linea == fin {
				break
			}
		}
		antes, despues := s[:desde], s[hasta:]
		if despues == "" && len(marca) > len(inicio) && strings.HasPrefix(inicioSinSalto, marca) {
			antes = strings.TrimSuffix(antes, "\n")
		}
		s = antes + despues
	}
}

// buscarInicio da la posición y el texto de la línea que abre un bloque.
func buscarInicio(s string) (int, string) {
	for desde := 0; desde < len(s); {
		linea, _, entera := strings.Cut(s[desde:], "\n")
		if strings.HasPrefix(linea, inicio) ||
			!entera && len(linea) >= minimoInicio && strings.HasPrefix(inicio, linea) {
			return desde, linea
		}
		desde += len(linea) + 1
	}
	return -1, ""
}
