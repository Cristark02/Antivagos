// Package focustimer une un sincro.Nodo con Focus Timer por D-Bus.
package focustimer

import (
	"context"
	"errors"
	"log"
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

// Nombre de Focus Timer en el bus: si alguien lo tiene, está abierto.
const Nombre = nombre

const (
	nombre                      = "io.github.focustimerhq.FocusTimer"
	ruta        dbus.ObjectPath = "/io/github/focustimerhq/FocusTimer"
	interfaz                    = nombre + ".Timer"
	propiedades                 = "org.freedesktop.DBus.Properties"

	plazo     = 5 * time.Second        // para cada llamada
	reintento = 500 * time.Millisecond // mientras Focus Timer arranca

	// Rewind redondea a segundos enteros: por debajo de medio no mejora nada.
	precision = 500 * time.Millisecond
)

// Puente lleva al nodo lo que pasa en Focus Timer y al revés. Todo ocurre en
// el hilo de Servir; Aplicar solo le avisa.
type Puente struct {
	conn  *dbus.Conn
	app   dbus.BusObject
	nodo  *sincro.Nodo
	aviso chan struct{}

	ausente   bool // Focus Timer estaba cerrado al arrancar foco
	hayApp    bool // alguien tiene el nombre en el bus
	abierto   bool // y ya se ha leído su estado
	conocido  bool // el nodo ya tiene un estado que vale más que el de una app recién abierta
	actual    foto // según las propiedades recibidas
	vista     foto // en el último Changed
	desdeAqui dbus.Sequence

	ordenes     chan orden
	pendientes  []orden // a la espera de que Focus Timer esté listo
	pedido      bool    // el próximo Changed lo ha provocado una orden, aunque no lo parezca
	arrancar    func() error
	esperaOrden time.Duration
}

// Conectar abre el bus de sesión conservando el orden de las señales.
func Conectar() (*dbus.Conn, error) {
	return dbus.ConnectSessionBus(dbus.WithSignalHandler(dbus.NewSequentialSignalHandler()))
}

func NuevoPuente(conn *dbus.Conn) *Puente {
	p := &Puente{conn: conn, app: conn.Object(nombre, ruta), aviso: make(chan struct{}, 1),
		ordenes: make(chan orden), esperaOrden: 15 * time.Second}
	p.arrancar = p.activar
	return p
}

// Aplicar es el alCambiar del nodo. No recibe el estado por aquí: Servir se lo
// pide al nodo, y así siempre aplica el último.
func (p *Puente) Aplicar(sincro.Estado) {
	select {
	case p.aviso <- struct{}{}:
	default:
	}
}

// Servir trabaja hasta que acabe ctx o se cierre el bus.
func (p *Puente) Servir(ctx context.Context, n *sincro.Nodo) error {
	p.nodo = n
	señales := make(chan *dbus.Signal, 64)
	p.conn.Signal(señales)
	defer p.conn.RemoveSignal(señales)
	for _, filtro := range [][]dbus.MatchOption{
		{dbus.WithMatchSender(nombre), dbus.WithMatchObjectPath(ruta), dbus.WithMatchInterface(interfaz), dbus.WithMatchMember("Changed")},
		{dbus.WithMatchSender(nombre), dbus.WithMatchObjectPath(ruta), dbus.WithMatchInterface(propiedades), dbus.WithMatchArg(0, interfaz)},
		{dbus.WithMatchSender("org.freedesktop.DBus"), dbus.WithMatchMember("NameOwnerChanged"), dbus.WithMatchArg(0, nombre)},
	} {
		if err := p.conn.AddMatchSignalContext(ctx, filtro...); err != nil {
			return err
		}
	}
	if err := p.conn.BusObject().CallWithContext(ctx, "org.freedesktop.DBus.NameHasOwner", 0, nombre).Store(&p.hayApp); err != nil {
		return err
	}
	p.ausente = !p.hayApp
	p.abrir()

	reloj := time.NewTicker(reintento)
	defer reloj.Stop()
	for {
		select {
		case <-ctx.Done():
			return nil
		case <-p.aviso:
			p.remoto()
		case s, ok := <-señales:
			if !ok {
				return errors.New("se ha cerrado el bus de sesión")
			}
			// Primero lo remoto: si no, un cambio de fase lo pisaría en el nodo.
			select {
			case <-p.aviso:
				p.remoto()
			default:
			}
			p.señal(s)
		case o := <-p.ordenes:
			select {
			case <-p.aviso:
				p.remoto()
			default:
			}
			p.pendientes = append(p.pendientes, o)
		case <-reloj.C:
			p.abrir()
		}
		p.atender()
	}
}

func (p *Puente) señal(s *dbus.Signal) {
	if s.Name == "org.freedesktop.DBus.NameOwnerChanged" {
		var de, antes, ahora string
		if dbus.Store(s.Body, &de, &antes, &ahora) == nil && de == nombre {
			p.hayApp, p.abierto = ahora != "", false
			p.abrir()
		}
		return
	}
	// Lo anterior a la última lectura ya está en ella, y puede ser el eco de lo
	// que acaba de hacer aplicar.
	if !p.abierto || s.Sequence < p.desdeAqui {
		return
	}
	switch s.Name {
	case propiedades + ".PropertiesChanged":
		var de string
		var cambiadas map[string]dbus.Variant
		if len(s.Body) >= 2 && dbus.Store(s.Body[:2], &de, &cambiadas) == nil && de == interfaz {
			p.actual.poner(cambiadas)
		}
	case interfaz + ".Changed": // llega cuando todas las propiedades cuadran
		antes := p.vista
		p.vista = p.actual
		p.local(automatico(antes, p.vista) && !p.pedido)
		p.pedido = false
	}
}

// local cuenta al nodo lo que ha pasado en Focus Timer.
func (p *Puente) local(solo bool) {
	e := p.vista.estado(time.Now())
	if solo {
		p.nodo.Local(e)
		return
	}
	// Parado, Focus Timer no dice modo ni duración: no hay nada más que comparar.
	if e.Status == sincro.Stopped && p.nodo.Estado().Status == sincro.Stopped {
		return
	}
	log.Printf("Focus Timer: %s %s, %v de %v", e.Mode, e.Status, e.Elapsed.Round(time.Second), e.Duration)
	p.nodo.Cambio(e)
}

func (p *Puente) remoto() {
	p.conocido = true
	if p.abierto {
		p.aplicar(p.nodo.Estado())
	}
}

// abrir lee el estado de Focus Timer si está en marcha y aún no se ha leído.
// Coge el nombre antes de publicar la interfaz, así que puede costar varios intentos.
func (p *Puente) abrir() {
	if !p.hayApp || p.abierto || p.leer() != nil {
		return
	}
	p.abierto = true
	conocido, compartido := p.conocido, p.nodo.Estado()
	p.conocido = true
	switch {
	case (conocido || p.ausente) && compartido.Status == sincro.Stopped &&
		p.vista.estado(time.Now()).Status == sincro.Running:
		p.local(false) // el usuario la ha abierto ya empezando
	case !conocido:
		p.local(true)
	default:
		p.aplicar(compartido)
	}
}

// aplicar deja Focus Timer como e. Las señales que provoca se descartan.
func (p *Puente) aplicar(e sincro.Estado) {
	log.Printf("Remoto: %s %s, %v de %v", e.Mode, e.Status, e.Elapsed.Round(time.Second), e.Duration)
	err := p.ordenar(e)
	if err == nil {
		err = p.leer()
	}
	if err != nil {
		log.Print("No se pudo aplicar en Focus Timer: ", err)
		p.abierto = false // se vuelve a intentar al abrir
		return
	}
	// Se anota cómo ha quedado de verdad, salvo que ya haya otro estado esperando.
	if e.Status != sincro.Stopped && len(p.aviso) == 0 {
		p.local(true)
	}
}

func (p *Puente) ordenar(e sincro.Estado) error {
	recibido := time.Now()
	if err := p.leer(); err != nil {
		return err
	}
	if e.Status == sincro.Stopped {
		if p.actual.estadoFT == parado {
			return nil
		}
		return p.llamar(interfaz + ".Stop").Err
	}

	// 1. La fase, y en marcha.
	var paso *dbus.Call
	switch {
	case modo(p.actual.estadoFT) != e.Mode || p.actual.fin != -1:
		paso = p.fijar("State", estadosFT[e.Mode])
	case p.actual.inicio == -1:
		paso = p.llamar(interfaz + ".Start")
	case p.actual.pausa != -1 && e.Status == sincro.Running:
		paso = p.llamar(interfaz + ".Resume")
	}
	if paso != nil {
		if paso.Err != nil {
			return paso.Err
		}
		if err := p.leer(); err != nil {
			return err
		}
	}

	// 2. Duración y tiempo transcurrido, sin pasar por un punto en el que la
	// fase estuviera acabada: al alargar, primero la duración; al acortar, después.
	duracion := e.Duration.Microseconds()
	if duracion > p.actual.duracion {
		if err := p.fijar("Duration", duracion).Err; err != nil {
			return err
		}
	}
	var va int64
	if err := p.llamar(interfaz+".GetElapsed", int64(-1)).Store(&va); err != nil {
		return err
	}
	quiero := e.Elapsed
	if e.Status == sincro.Running {
		quiero += time.Since(recibido)
	}
	// Con un intervalo negativo, Rewind adelanta.
	if sobra := time.Duration(va)*time.Microsecond - quiero; sobra.Abs() > precision {
		if err := p.llamar(interfaz+".Rewind", sobra.Microseconds()).Err; err != nil {
			return err
		}
	}
	if duracion < p.actual.duracion {
		if err := p.fijar("Duration", duracion).Err; err != nil {
			return err
		}
	}

	// 3. La pausa.
	if e.Status == sincro.Paused && p.actual.pausa == -1 {
		return p.llamar(interfaz + ".Pause").Err
	}
	return nil
}

// leer pide todas las propiedades y las da por vistas.
func (p *Puente) leer() error {
	llamada := p.llamar(propiedades+".GetAll", interfaz)
	var props map[string]dbus.Variant
	if err := llamada.Store(&props); err != nil {
		return err
	}
	if _, ok := props["State"]; !ok {
		return errors.New("Focus Timer no publica State")
	}
	p.actual = foto{inicio: -1, pausa: -1, fin: -1}
	p.actual.poner(props)
	p.vista = p.actual
	p.desdeAqui = llamada.ResponseSequence
	return nil
}

func (p *Puente) fijar(propiedad string, valor any) *dbus.Call {
	return p.llamar(propiedades+".Set", interfaz, propiedad, dbus.MakeVariant(valor))
}

// llamar no arranca Focus Timer si está cerrado.
func (p *Puente) llamar(metodo string, args ...any) *dbus.Call {
	ctx, fin := context.WithTimeout(context.Background(), plazo)
	defer fin()
	return p.app.CallWithContext(ctx, metodo, dbus.FlagNoAutoStart, args...)
}
