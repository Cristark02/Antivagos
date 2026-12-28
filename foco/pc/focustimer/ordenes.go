package focustimer

import (
	"context"
	"errors"
	"os"
	"slices"
	"strconv"
	"strings"
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const interfazSesion = nombre + ".Session"

// Lo que se puede pedir desde la ventana de Foco.
const (
	Empezar = "empezar"
	Pausar  = "pausar"
	Seguir  = "seguir"
	Saltar  = "saltar"
	Parar   = "parar"
)

// Acciones son las que tienen sentido en cada estado.
func Acciones(estado string) []string {
	switch estado {
	case sincro.Running:
		return []string{Pausar, Saltar, Parar}
	case sincro.Paused:
		return []string{Seguir, Saltar, Parar}
	}
	return []string{Empezar}
}

type orden struct {
	accion   string
	ctx      context.Context
	contesta chan error
}

// Ordenar hace en Focus Timer lo que el usuario pide en Foco, y si está cerrado
// lo arranca por detrás. El cambio vuelve por sus señales, como si lo hubiera
// hecho allí: así sale por la red una sola vez.
func (p *Puente) Ordenar(accion string) error {
	if !slices.Contains([]string{Empezar, Pausar, Seguir, Saltar, Parar}, accion) {
		return errors.New("no se conoce esa acción")
	}
	if err := p.arrancar(); err != nil {
		return err
	}
	ctx, fin := context.WithTimeout(context.Background(), p.esperaOrden)
	defer fin()
	o := orden{accion, ctx, make(chan error, 1)}
	select {
	case p.ordenes <- o:
	case <-ctx.Done():
		return errNoContesta
	}
	select {
	case err := <-o.contesta:
		return err
	case <-ctx.Done():
		return errNoContesta
	}
}

var errNoContesta = errors.New("Focus Timer no contesta")

// activar pide a D-Bus que arranque Focus Timer si está cerrado. Así arranca como
// servicio, sin enseñar su ventana, y sigue en marcha aunque no haya ninguna.
func (p *Puente) activar() error {
	ctx, fin := context.WithTimeout(context.Background(), p.esperaOrden)
	defer fin()
	// Se pregunta antes: sin instalar como servicio, D-Bus da error aunque esté abierto.
	var abierto bool
	if p.conn.BusObject().CallWithContext(ctx, "org.freedesktop.DBus.NameHasOwner", 0, nombre).Store(&abierto) == nil && abierto {
		return nil
	}
	err := p.conn.BusObject().CallWithContext(ctx, "org.freedesktop.DBus.StartServiceByName", 0, nombre, uint32(0)).Err
	var deBus dbus.Error
	if errors.As(err, &deBus) && deBus.Name == "org.freedesktop.DBus.Error.ServiceUnknown" {
		return errors.New("Focus Timer no está instalado")
	}
	if err != nil {
		return errors.New("Focus Timer no arranca")
	}
	return nil
}

// atender hace las órdenes que esperaban a que Focus Timer estuviera listo.
func (p *Puente) atender() {
	if !p.abierto {
		return
	}
	for _, o := range p.pendientes {
		if o.ctx.Err() == nil { // si no, ya se ha dicho que no se pudo
			o.contesta <- p.hacer(o.accion)
		}
	}
	p.pendientes = nil
}

func (p *Puente) hacer(accion string) error {
	metodo := interfaz + map[string]string{
		Empezar: ".Start", Pausar: ".Pause", Seguir: ".Resume", Saltar: ".Skip", Parar: ".Stop"}[accion]
	if accion == Seguir {
		switch {
		case p.actual.fin != -1: // acabada: falta confirmar la siguiente
			metodo = interfazSesion + ".Advance"
		case p.actual.esperando():
			metodo = interfaz + ".Start"
			p.pedido = true
		}
	}
	return p.llamar(metodo).Err
}

// Plan es lo que Focus Timer tiene por delante estando parado.
type Plan struct {
	Hechas, Etapas int
	Dura           time.Duration // del foco siguiente
}

// Siguiente dice qué viene, o nada si Focus Timer está cerrado: no lo arranca.
func Siguiente(conn *dbus.Conn) (s Plan) {
	for _, c := range listarCiclos(conn) {
		if peso, _ := c["weight"].Value().(float64); peso > 0 {
			s.Etapas++
			if c["status"].Value() != "scheduled" {
				s.Hechas++
			}
		}
	}
	var fase map[string]dbus.Variant
	if preguntar(conn, ".GetNextTimeBlock", &fase) {
		principio, _ := fase["start_time"].Value().(int64)
		final, _ := fase["end_time"].Value().(int64)
		s.Dura = time.Duration(max(final-principio, 0)) * time.Microsecond
	}
	return s
}

// Guardado dice lo mismo con Focus Timer cerrado, leyendo sus ajustes. Ahí solo
// está lo que se ha cambiado: lo demás vale lo que trae de serie.
func Guardado(fichero string) Plan {
	datos, err := os.ReadFile(fichero)
	if err != nil {
		return Plan{}
	}
	dura, etapas, dentro := 1500, 4, false
	for _, linea := range strings.Split(string(datos), "\n") {
		if strings.HasPrefix(linea, "[") {
			dentro = strings.TrimSpace(linea) == "[io/github/focustimerhq/FocusTimer]"
		}
		clave, valor, _ := strings.Cut(linea, "=")
		n, err := strconv.Atoi(strings.TrimPrefix(strings.TrimSpace(valor), "uint32 "))
		if !dentro || err != nil || n < 1 {
			continue
		}
		switch clave {
		case "pomodoro-duration":
			dura = min(n, 14400) // sus topes
		case "cycles":
			etapas = min(n, 6)
		}
	}
	return Plan{Etapas: etapas, Dura: time.Duration(dura) * time.Second}
}

func preguntar(conn *dbus.Conn, metodo string, respuesta any) bool {
	ctx, fin := context.WithTimeout(context.Background(), time.Second)
	defer fin()
	return conn.Object(nombre, ruta).CallWithContext(ctx, interfazSesion+metodo, dbus.FlagNoAutoStart).Store(respuesta) == nil
}

func listarCiclos(conn *dbus.Conn) (ciclos []map[string]dbus.Variant) {
	preguntar(conn, ".ListCycles", &ciclos)
	return ciclos
}

// Ciclo dice por cuál va Focus Timer y cuántos son, o 0 si está cerrado o parado.
func Ciclo(conn *dbus.Conn) (n, de int) {
	return contarCiclos(listarCiclos(conn))
}

// contarCiclos no cuenta los que se saltaron: pesan 0 y Focus Timer pone otro en su lugar.
func contarCiclos(ciclos []map[string]dbus.Variant) (n, de int) {
	for _, c := range ciclos {
		peso, _ := c["weight"].Value().(float64)
		if c["status"].Value() == "in-progress" {
			n = de + 1
		}
		if peso > 0 {
			de++
		}
	}
	return min(n, de), de * min(n, 1)
}
