package focustimer

import (
	"time"

	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const parado = "stopped"

// foto son las propiedades de Focus Timer. Los tiempos van en microsegundos
// (los de día, desde 1970) y -1 significa «sin definir».
type foto struct {
	estadoFT string // State
	duracion int64  // Duration
	desfase  int64  // Offset: tiempo en pausa, menos lo adelantado
	inicio   int64  // StartedTime
	pausa    int64  // PausedTime
	fin      int64  // FinishedTime
}

// poner actualiza la foto con las propiedades que vengan.
func (f *foto) poner(props map[string]dbus.Variant) {
	for clave, destino := range map[string]any{
		"State": &f.estadoFT, "Duration": &f.duracion, "Offset": &f.desfase,
		"StartedTime": &f.inicio, "PausedTime": &f.pausa, "FinishedTime": &f.fin,
	} {
		if v, ok := props[clave]; ok {
			_ = v.Store(destino) // con otro tipo se queda el valor anterior
		}
	}
}

// transcurrido hace la misma cuenta que Focus Timer.
func (f foto) transcurrido(ahora int64) int64 {
	if f.inicio == -1 {
		return 0
	}
	if f.pausa != -1 {
		ahora = min(ahora, f.pausa)
	}
	if f.fin != -1 {
		ahora = min(ahora, f.fin)
	}
	return min(max(ahora-f.inicio-f.desfase, 0), f.duracion)
}

// esperando dice si la fase está puesta pero sin empezar: tras un descanso,
// Focus Timer espera a notar actividad.
func (f foto) esperando() bool { return f.estadoFT != parado && f.inicio == -1 }

func (f foto) estado(ahora time.Time) sincro.Estado {
	if f.estadoFT == parado {
		return sincro.Estado{Mode: sincro.Focus, Status: sincro.Stopped}
	}
	e := sincro.Estado{
		Mode:     modo(f.estadoFT),
		Status:   sincro.Running,
		Elapsed:  time.Duration(f.transcurrido(ahora.UnixMicro())) * time.Microsecond,
		Duration: time.Duration(f.duracion) * time.Microsecond,
	}
	// Sin empezar o acabada sin confirmar, la cuenta tampoco avanza.
	if f.pausa != -1 || f.inicio == -1 || f.fin != -1 {
		e.Status = sincro.Paused
	}
	return e
}

// automatico dice si Focus Timer ha pasado de una foto a otra él solo.
func automatico(antes, ahora foto) bool {
	switch {
	case ahora.fin != -1:
		return true // se ha acabado la fase
	case ahora.estadoFT == parado:
		return false
	case antes.fin != -1:
		// La siguiente empieza justo al acabar la otra o se queda esperando;
		// si la confirma el usuario, empieza más tarde.
		return ahora.inicio == antes.fin || ahora.esperando()
	}
	return antes.esperando() && antes.estadoFT == ahora.estadoFT
}

func modo(estadoFT string) string {
	switch estadoFT {
	case "pomodoro":
		return sincro.Focus
	case "long-break":
		return sincro.LongBreak
	case parado:
		return ""
	}
	return sincro.ShortBreak // «break» sale cuando todos los descansos duran igual
}

var estadosFT = map[string]string{
	sincro.Focus: "pomodoro", sincro.ShortBreak: "short-break", sincro.LongBreak: "long-break",
}
