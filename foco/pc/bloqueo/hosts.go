// Package bloqueo corta las webs y apps de la lista durante el foco.
package bloqueo

import (
	"errors"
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
		// De solo lectura, pero sin nada que cambiar: no es un fallo.
		if datos, errLeer := os.ReadFile(h.Ruta); errLeer == nil && como(string(datos)) == string(datos) {
			return nil
		}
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
	// En UTF-16 el sistema no lo entiende, y un bloque en UTF-8 lo estropearía más.
	if strings.HasPrefix(antes, "\xff\xfe") || strings.HasPrefix(antes, "\xfe\xff") {
		return errors.New(h.Ruta + " está en UTF-16: no se toca")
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
			esFin := strings.TrimSuffix(linea, "\r") == fin // un editor pudo cambiar los saltos
			if !nuestra && !esFin {
				break
			}
			hasta += len(linea)
			if entera {
				hasta++
			}
			if esFin {
				break
			}
		}
		antes, despues := s[:desde], s[hasta:]
		sinRetorno := strings.TrimSuffix(marca, "\r")
		if despues == "" && len(sinRetorno) > len(inicio) && strings.HasPrefix(inicioSinSalto, sinRetorno) {
			antes = strings.TrimSuffix(antes, "\n")
			if sinRetorno != marca {
				antes = strings.TrimSuffix(antes, "\r")
			}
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
