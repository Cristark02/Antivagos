package respaldo

import (
	"bytes"
	"encoding/base64"
	"encoding/json"
	"image/png"
	"os"
	"strings"
	"testing"
	"time"

	"foco/sincro"

	"github.com/makiuchi-d/gozxing"
	"github.com/makiuchi-d/gozxing/qrcode"
)

const clave = "ABCD-EFGH-IJKL-2345"

// descifrar lee un PNG como lo haría la cámara, con otra biblioteca.
func descifrar(t *testing.T, imagen []byte) string {
	t.Helper()
	img, err := png.Decode(bytes.NewReader(imagen))
	if err != nil {
		t.Fatal(err)
	}
	mapa, err := gozxing.NewBinaryBitmapFromImage(img)
	if err != nil {
		t.Fatal(err)
	}
	leido, err := qrcode.NewQRCodeReader().Decode(mapa, nil)
	if err != nil {
		t.Fatal("el QR no se lee: ", err)
	}
	return leido.GetText()
}

func mensajeDe(t *testing.T, imagen []byte) sincro.Mensaje {
	t.Helper()
	datos, ok := strings.CutPrefix(descifrar(t, imagen), "foco://sync?m=")
	if !ok {
		t.Fatalf("no es un enlace sync: %q", descifrar(t, imagen))
	}
	crudo, err := base64.RawURLEncoding.DecodeString(datos)
	if err != nil {
		t.Fatal(err)
	}
	m, err := sincro.Abrir(crudo, clave)
	if err != nil {
		t.Fatalf("MAC no válido en %s: %v", crudo, err)
	}
	return m
}

type reloj struct{ t time.Time }

func (r *reloj) ahora() time.Time { return r.t }

func nodoDe(red sincro.Red, r *reloj, id string) *sincro.Nodo {
	return sincro.NuevoNodo(id, clave, red, r.ahora, func(sincro.Estado) {})
}

func enFoco(elapsed time.Duration) sincro.Estado {
	return sincro.Estado{Mode: sincro.Focus, Status: sincro.Running, Elapsed: elapsed, Duration: 25 * time.Minute}
}

func TestElQRLlevaElMensajeFirmado(t *testing.T) {
	r := &reloj{time.Unix(1_000_000, 0)}
	n := nodoDe((&sincro.Bus{}).Conectar(), r, "pc-a1b2c3d4")
	n.Restaurar(6)
	n.Cambio(enFoco(754 * time.Second))

	imagen, err := QR(Sync, n, clave)
	if err != nil {
		t.Fatal(err)
	}
	m := mensajeDe(t, imagen)
	if m.Type != sincro.TipoState || *m.Rev != 7 || m.Device != "pc-a1b2c3d4" || m.Mode != sincro.Focus ||
		m.Status != sincro.Running || *m.ElapsedMs != 754_000 || *m.DurationMs != 1_500_000 {
		t.Fatalf("mensaje = %+v", m)
	}
}

func TestElTiempoAvanzaEntreDosQR(t *testing.T) {
	r := &reloj{time.Unix(1_000_000, 0)}
	n := nodoDe((&sincro.Bus{}).Conectar(), r, "pc-1")
	n.Cambio(enFoco(time.Minute))
	uno, _ := QR(Sync, n, clave)
	r.t = r.t.Add(1500 * time.Millisecond)
	dos, _ := QR(Sync, n, clave)
	a, b := mensajeDe(t, uno), mensajeDe(t, dos)
	if *b.ElapsedMs-*a.ElapsedMs != 1500 || *a.Rev != *b.Rev {
		t.Fatalf("elapsed %d y %d, rev %d y %d", *a.ElapsedMs, *b.ElapsedMs, *a.Rev, *b.Rev)
	}
}

// Recién arrancado aún no hay un cambio que contar: mejor decirlo que dar un QR que no vale.
func TestSinNingunCambioNoHayQR(t *testing.T) {
	n := nodoDe((&sincro.Bus{}).Conectar(), &reloj{time.Unix(1_000_000, 0)}, "pc-1")
	n.Restaurar(6)
	if _, err := QR(Sync, n, clave); err == nil {
		t.Fatal("no da error")
	}
	if _, err := QR("otra", n, clave); err == nil {
		t.Fatal("un tipo desconocido no da error")
	}
}

func TestElQRDeEmparejarLlevaElCodigo(t *testing.T) {
	imagen, err := QR(Pair, nil, clave)
	if err != nil {
		t.Fatal(err)
	}
	if s := descifrar(t, imagen); s != "foco://pair?c="+clave {
		t.Fatalf("enlace = %q", s)
	}
}

func TestLosQRLlenanLaVentana(t *testing.T) {
	n := nodoDe((&sincro.Bus{}).Conectar(), &reloj{time.Unix(1_000_000, 0)}, "pc-a1b2c3d4")
	n.Cambio(enFoco(time.Minute))
	for _, tipo := range []string{Sync, Pair} {
		imagen, _ := QR(tipo, n, clave)
		if c, err := png.DecodeConfig(bytes.NewReader(imagen)); err != nil || c.Width < 300 || c.Width > 380 {
			t.Errorf("%s mide %d, %v", tipo, c.Width, err)
		}
	}
}

// El mismo caso lo lee el móvil en QrTest.kt.
func TestLosEnlacesSonLosDelCasoComun(t *testing.T) {
	var caso struct{ Key, Sync, Pair string }
	datos, err := os.ReadFile("../../vectors/qr.json")
	if err != nil {
		t.Fatal(err)
	}
	if err := json.Unmarshal(datos, &caso); err != nil {
		t.Fatal(err)
	}
	n := nodoDe((&sincro.Bus{}).Conectar(), &reloj{time.Unix(1_000_000, 0)}, "pc-a1b2c3d4")
	n.Restaurar(6)
	n.Cambio(enFoco(754 * time.Second))
	for tipo, quiero := range map[string]string{Sync: caso.Sync, Pair: caso.Pair} {
		imagen, err := QR(tipo, n, caso.Key)
		if err != nil {
			t.Fatal(err)
		}
		if got := descifrar(t, imagen); got != quiero {
			t.Errorf("%s = %s", tipo, got)
		}
	}
}
