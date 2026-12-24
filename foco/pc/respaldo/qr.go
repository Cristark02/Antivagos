// Package respaldo ofrece un QR cuando el móvil no contesta por la red. El QR es
// un enlace foco:// (foco/docs/arquitectura.md) que abre la cámara del móvil.
package respaldo

import (
	"encoding/base64"
	"errors"

	"foco/sincro"

	"rsc.io/qr"
)

// Los dos QR que hay: el estado actual y el código de emparejamiento.
const (
	Sync = "sync"
	Pair = "pair"
)

// puntos por cuadro: con el QR de sync, unos 400 de lado.
const puntos = 5

// QR da en PNG el QR de ahora mismo; el de Sync caduca enseguida.
func QR(tipo string, n *sincro.Nodo, codigo string) ([]byte, error) {
	var enlace string
	switch tipo {
	case Sync:
		datos, ok := n.Firmado()
		if !ok {
			return nil, errors.New("Aún no hay nada que enviar: empieza, pausa o para en Focus Timer.")
		}
		enlace = "foco://sync?m=" + base64.RawURLEncoding.EncodeToString(datos)
	case Pair:
		enlace = "foco://pair?c=" + codigo
	default:
		return nil, errors.New("tipo de QR desconocido: " + tipo)
	}
	q, err := qr.Encode(enlace, qr.L) // en una pantalla sobra la corrección mínima
	if err != nil {
		return nil, err
	}
	q.Scale = puntos
	return q.PNG(), nil
}
