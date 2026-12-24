package sincro

import "sync"

// Red es por donde salen los mensajes. Lo que llega se entrega a Nodo.Recibir.
type Red interface {
	Enviar(datos []byte) error
}

// Bus es una red en memoria para las pruebas. Como el multicast, también
// devuelve cada mensaje a quien lo envió. No entrega hasta llamar a Entregar.
type Bus struct {
	mu       sync.Mutex
	puertos  []*Puerto
	cola     [][]byte
	Enviados []Enviado
}

type Enviado struct {
	Origen *Puerto
	Datos  []byte
}

type Puerto struct {
	bus  *Bus
	oyen func([]byte)
}

func (b *Bus) Conectar() *Puerto {
	b.mu.Lock()
	defer b.mu.Unlock()
	p := &Puerto{bus: b}
	b.puertos = append(b.puertos, p)
	return p
}

// Oir fija quién recibe en este puerto; con nil queda desconectado.
func (p *Puerto) Oir(f func([]byte)) {
	p.bus.mu.Lock()
	defer p.bus.mu.Unlock()
	p.oyen = f
}

func (p *Puerto) Enviar(datos []byte) error {
	p.bus.mu.Lock()
	defer p.bus.mu.Unlock()
	p.bus.cola = append(p.bus.cola, datos)
	p.bus.Enviados = append(p.bus.Enviados, Enviado{p, datos})
	return nil
}

// Entregar reparte lo pendiente, incluidas las respuestas que provoque.
func (b *Bus) Entregar() {
	for {
		b.mu.Lock()
		if len(b.cola) == 0 {
			b.mu.Unlock()
			return
		}
		datos := b.cola[0]
		b.cola = b.cola[1:]
		var oyentes []func([]byte)
		for _, p := range b.puertos {
			if p.oyen != nil {
				oyentes = append(oyentes, p.oyen)
			}
		}
		b.mu.Unlock()
		for _, f := range oyentes {
			f(datos)
		}
	}
}
