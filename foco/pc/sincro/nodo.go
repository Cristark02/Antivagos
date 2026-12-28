package sincro

import (
	"sync"
	"time"
)

const (
	reenvios      = 2 // además del primer envío
	entreReenvios = 100 * time.Millisecond
	repeticion    = 5 * time.Second
	plazoAck      = 2 * time.Second
	tolerancia    = 2 * time.Second
)

// Estado es la cuenta de un temporizador en un instante.
type Estado struct {
	Mode, Status      string
	Elapsed, Duration time.Duration
}

// Nodo aplica las reglas de sincronización. No tiene reloj ni hilos propios:
// hay que llamar a Tick a menudo (cada 50 ms sobra).
type Nodo struct {
	id, clave string
	red       Red
	ahora     func() time.Time
	alCambiar func(Estado) // aplica en la app un estado llegado de fuera

	mu     sync.Mutex
	rev    int64
	autor  string // device de quien hizo el cambio rev
	estado Estado
	desde  time.Time // cuándo valía estado.Elapsed

	quedan    int // reenvíos pendientes
	proximo   time.Time
	sinAck    bool
	limiteAck time.Time
	peerVisto bool
	oido      time.Time // el último mensaje de otro equipo, o cero
	callado   bool      // el último cambio propio se quedó sin ack
}

func NuevoNodo(id, clave string, red Red, ahora func() time.Time, alCambiar func(Estado)) *Nodo {
	return &Nodo{id: id, clave: clave, red: red, ahora: ahora, alCambiar: alCambiar,
		estado: Estado{Mode: Focus, Status: Stopped}, desde: ahora()}
}

// Cambio anota un cambio hecho por el usuario y lo envía. Si coincide con lo
// que ya se sabe (el eco de un estado aplicado) no hace nada.
func (n *Nodo) Cambio(e Estado) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if parecidos(n.actual(), e) {
		return
	}
	n.rev++
	n.autor = n.id
	n.guardar(e)
	ahora := n.ahora()
	n.quedan = reenvios
	n.proximo = ahora.Add(entreReenvios)
	n.sinAck, n.callado = true, false
	n.limiteAck = ahora.Add(plazoAck)
	n.enviarEstado()
}

// Local anota un estado que el usuario no ha cambiado (el inicial o un cambio
// automático de fase): no sube rev ni se envía.
func (n *Nodo) Local(e Estado) {
	n.mu.Lock()
	defer n.mu.Unlock()
	n.guardar(e)
}

// Hola pide el estado a los demás: al arrancar, encender la pantalla o cambiar de red.
// Antes repite el cambio hecho aquí que nadie haya confirmado: pudo ser sin red.
func (n *Nodo) Hola() {
	n.mu.Lock()
	defer n.mu.Unlock()
	if n.sinAck || n.callado {
		n.quedan = reenvios
		n.proximo = n.ahora().Add(entreReenvios)
		n.enviarEstado()
	}
	n.enviar(Mensaje{Type: TipoHello, Device: n.id})
}

// Estado devuelve la cuenta ahora mismo.
func (n *Nodo) Estado() Estado {
	n.mu.Lock()
	defer n.mu.Unlock()
	return n.actual()
}

// Restaurar recupera el rev de antes de reiniciar, para que los cambios nuevos
// no parezcan antiguos. El estado llega después, de la app o de otro equipo.
func (n *Nodo) Restaurar(rev int64) {
	n.mu.Lock()
	defer n.mu.Unlock()
	n.rev = rev
}

// Rev es el número del último cambio conocido.
func (n *Nodo) Rev() int64 {
	n.mu.Lock()
	defer n.mu.Unlock()
	return n.rev
}

// Firmado es el mensaje state de ahora mismo, para el QR. Da false si aún no se
// conoce ningún cambio: sin autor, el mensaje no valdría.
func (n *Nodo) Firmado() ([]byte, bool) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if n.autor == "" {
		return nil, false
	}
	return n.mensaje().Firmar(n.clave), true
}

// PeerVisto es false si aún no se ha oído a nadie o el último cambio no tuvo ack.
func (n *Nodo) PeerVisto() bool {
	n.mu.Lock()
	defer n.mu.Unlock()
	return n.peerVisto
}

// SinRespuesta dice si el último cambio hecho aquí sigue sin ack pasado el plazo,
// y cuál es. Si la respuesta llega tarde, deja de decirlo.
func (n *Nodo) SinRespuesta() (rev int64, si bool) {
	n.mu.Lock()
	defer n.mu.Unlock()
	return n.rev, n.callado
}

// Oido dice cuánto hace del último mensaje de otro equipo, si ha habido alguno.
// Es solo para enseñarlo: no cambia ninguna regla.
func (n *Nodo) Oido() (hace time.Duration, si bool) {
	n.mu.Lock()
	defer n.mu.Unlock()
	if n.oido.IsZero() {
		return 0, false
	}
	return n.ahora().Sub(n.oido), true
}

// Recibir procesa un mensaje de la red. Lo que no esté bien firmado se ignora.
func (n *Nodo) Recibir(datos []byte) {
	if string(datos) == buscan { // aún sin emparejar: solo se dice que hay un ordenador
		n.red.Enviar([]byte(aqui))
		return
	}
	m, err := Abrir(datos, n.clave)
	if err != nil {
		return
	}
	if nuevo, ok := n.procesar(m); ok {
		n.alCambiar(nuevo) // sin el cerrojo: la app puede volver a llamar al nodo
	}
}

// procesar devuelve el estado que la app debe aplicar, si lo hay.
func (n *Nodo) procesar(m Mensaje) (Estado, bool) {
	n.mu.Lock()
	defer n.mu.Unlock()

	propio := m.Device == n.id
	if !propio {
		n.peerVisto, n.oido = true, n.ahora()
	}

	switch m.Type {
	case TipoHello:
		if !propio && n.autor != "" {
			n.enviarEstado()
		}
	case TipoAck:
		if !propio && *m.Rev >= n.rev {
			n.sinAck, n.callado = false, false
		}
	case TipoState:
		e := Estado{Mode: m.Mode, Status: m.Status,
			Elapsed:  time.Duration(*m.ElapsedMs) * time.Millisecond,
			Duration: time.Duration(*m.DurationMs) * time.Millisecond}
		aplicar := false
		switch {
		case *m.Rev > n.rev || (*m.Rev == n.rev && m.Device > n.autor):
			// Si es propio, este equipo se ha reiniciado y recupera su cambio.
			n.rev, n.autor = *m.Rev, m.Device
			n.quedan, n.sinAck, n.callado = 0, false, false
			aplicar = true
		case *m.Rev == n.rev && m.Device == n.autor && !propio:
			// Repetición: solo corrige derivas.
			actual := n.actual()
			aplicar = !parecidos(actual, e) && !enElCambioDeFase(actual, e)
		default:
			return Estado{}, false // antiguo o eco propio
		}
		if !propio {
			n.enviar(Mensaje{Type: TipoAck, Rev: num(n.rev), Device: n.id})
		}
		if aplicar {
			n.guardar(e)
			return e, true
		}
	}
	return Estado{}, false
}

// Tick hace lo que depende del tiempo: reenvíos, repeticiones y plazo del ack.
func (n *Nodo) Tick() {
	n.mu.Lock()
	defer n.mu.Unlock()
	ahora := n.ahora()

	if n.sinAck && !ahora.Before(n.limiteAck) {
		n.sinAck, n.callado = false, true
		n.peerVisto = false
	}

	if ahora.Before(n.proximo) {
		return
	}
	switch {
	case n.quedan > 0:
		n.quedan--
	case n.autor != n.id || n.estado.Status != Running:
		return
	}
	n.proximo = ahora.Add(repeticion)
	if n.quedan > 0 {
		n.proximo = ahora.Add(entreReenvios)
	}
	n.enviarEstado()
}

func (n *Nodo) guardar(e Estado) {
	n.estado, n.desde = e, n.ahora()
}

func (n *Nodo) actual() Estado {
	e := n.estado
	if e.Status == Running {
		e.Elapsed = min(e.Elapsed+n.ahora().Sub(n.desde), max(e.Duration, e.Elapsed))
	}
	return e
}

func (n *Nodo) enviarEstado() {
	n.enviar(n.mensaje())
}

func (n *Nodo) mensaje() Mensaje {
	e := n.actual()
	return Mensaje{Type: TipoState, Rev: num(n.rev), Device: n.autor, Mode: e.Mode, Status: e.Status,
		ElapsedMs: num(e.Elapsed.Milliseconds()), DurationMs: num(e.Duration.Milliseconds())}
}

func (n *Nodo) enviar(m Mensaje) {
	// Un envío perdido (sin red) se cubre con los reenvíos y el hello.
	_ = n.red.Enviar(m.Firmar(n.clave))
}

func parecidos(a, b Estado) bool {
	return a.Mode == b.Mode && a.Status == b.Status && a.Duration == b.Duration &&
		(a.Elapsed-b.Elapsed).Abs() <= tolerancia
}

// enElCambioDeFase dice si a y b están a menos de la tolerancia pero a distinto
// lado de un cambio de fase: uno está acabando y el otro acaba de empezar.
func enElCambioDeFase(a, b Estado) bool {
	distancia := func(antes, despues Estado) time.Duration {
		return max(antes.Duration-antes.Elapsed, 0) + despues.Elapsed
	}
	return a.Mode != b.Mode && a.Status == b.Status &&
		min(distancia(a, b), distancia(b, a)) <= tolerancia
}
