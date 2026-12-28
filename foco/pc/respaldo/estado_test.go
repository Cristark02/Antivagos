package respaldo

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"testing"
	"time"

	"foco/bloqueo"
	"foco/focustimer"
	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

// publicar con lo justo para pedir un QR.
func publicar(conn *dbus.Conn, n *sincro.Nodo, codigo string) error {
	return Panel{Nodo: n, Codigo: codigo}.publicar(conn)
}

// abrirPanel publica un panel con un ayudante de verdad sobre ficheros temporales.
func abrirPanel(t *testing.T, p *pareja) (Panel, *bloqueo.Guardia) {
	t.Helper()
	dir := t.TempDir()
	hosts := bloqueo.Hosts{Ruta: filepath.Join(dir, "hosts")}
	panel := Panel{Nodo: p.pc, Codigo: clave, Version: "1.2.3", Socket: filepath.Join(dir, "s"),
		Lista: filepath.Join(dir, "blocklist.json"), SinAviso: filepath.Join(dir, "foco", "sin-aviso"),
		AjustesFT: filepath.Join(dir, "keyfile"),
		FalloBloqueo: func() string { return "" }, HayRed: func() bool { return true }}
	os.WriteFile(hosts.Ruta, nil, 0o644)
	os.WriteFile(panel.Lista, []byte(`{"version":1,"services":[
		{"id":"tiktok","domains":["tiktok.com"]},{"id":"youtube","enabled":false,"domains":["youtube.com"]}]}`), 0o644)
	ayudante := bloqueo.NuevoAyudante(hosts, panel.Lista, os.Getuid(), time.Now)
	ayudante.Procesos.Dir = t.TempDir()
	oyente, err := bloqueo.Escuchar(panel.Socket)
	if err != nil {
		t.Fatal(err)
	}
	ctx, parar := context.WithCancel(context.Background())
	fin := make(chan error)
	go func() { fin <- ayudante.Servir(ctx, oyente) }()
	t.Cleanup(func() { parar(); <-fin })
	if err := panel.publicar(conectar(t)); err != nil {
		t.Fatal(err)
	}
	return panel, bloqueo.NuevaGuardia(panel.Socket, time.Now)
}

func llamar(t *testing.T, metodo string, args ...any) *dbus.Call {
	t.Helper()
	return conectar(t).Object(Nombre, Ruta).Call(Nombre+"."+metodo, 0, args...)
}

func estado(t *testing.T) map[string]any {
	t.Helper()
	var crudo map[string]dbus.Variant
	if err := llamar(t, "Estado").Store(&crudo); err != nil {
		t.Fatal(err)
	}
	limpio := map[string]any{}
	for k, v := range crudo {
		limpio[k] = v.Value()
	}
	return limpio
}

func comprobar(t *testing.T, cuando string, quiero map[string]any) {
	t.Helper()
	e := estado(t)
	for k, v := range quiero {
		if e[k] != v {
			t.Errorf("%s: %s = %v, se esperaba %v", cuando, k, e[k], v)
		}
	}
}

func TestElEstadoEnCadaFase(t *testing.T) {
	p := nuevaPareja(true)
	_, guardia := abrirPanel(t, p)
	comprobar(t, "al arrancar", map[string]any{"modo": "focus", "estado": "stopped", "bloqueo": "no",
		"movil": "nunca", "focus_timer": false, "red": true, "avisar": true, "version": "1.2.3"})

	minutos := func(n int) int64 { return int64(n) * 60_000 }
	for _, c := range []struct {
		cuando string
		e      sincro.Estado
		pasan  int64 // ms tras 10 s
		bloquo string
	}{
		{"foco", enFoco(5 * time.Minute), minutos(5) + 10_000, "si"},
		{"pausa", sincro.Estado{Mode: sincro.Focus, Status: sincro.Paused, Elapsed: 6 * time.Minute, Duration: 25 * time.Minute}, minutos(6), "si"},
		{"descanso", sincro.Estado{Mode: sincro.ShortBreak, Status: sincro.Running, Elapsed: 0, Duration: 5 * time.Minute}, 10_000, "no"},
		{"parado", sincro.Estado{Mode: sincro.Focus, Status: sincro.Stopped}, 0, "no"},
	} {
		p.pc.Cambio(c.e)
		p.pasa(10 * time.Second)
		if err := guardia.Revisar(p.pc.Estado()); err != nil {
			t.Fatal(err)
		}
		comprobar(t, c.cuando, map[string]any{"modo": c.e.Mode, "estado": c.e.Status,
			"transcurrido_ms": c.pasan, "duracion_ms": c.e.Duration.Milliseconds(),
			"bloqueo": c.bloquo, "movil": "conectado"})
	}
}

func TestElEstadoDelMovil(t *testing.T) {
	p := nuevaPareja(false)
	abrirPanel(t, p)
	p.pc.Cambio(enFoco(0))
	p.pasa(3 * time.Second)
	comprobar(t, "sin móvil", map[string]any{"movil": "no_contesta"})

	p = nuevaPareja(true)
	n := p.pc
	p.pc.Cambio(sincro.Estado{Mode: sincro.Focus, Status: sincro.Paused, Duration: 25 * time.Minute})
	p.pasa(time.Second)
	if hace, si := n.Oido(); !si || hace > time.Second {
		t.Fatalf("oído hace %v, %v", hace, si)
	}
	if m := movil(n); m != "conectado" {
		t.Fatal(m)
	}
	p.pasa(5 * time.Minute) // en pausa nadie habla
	if m := movil(n); m != "ausente" {
		t.Fatal(m)
	}
	n.Hola() // lo que hace Buscar
	p.pasa(time.Second)
	if m := movil(n); m != "conectado" {
		t.Fatal("no contesta al saludo: ", m)
	}
}

func TestElEstadoConFocusTimerAbiertoOCerrado(t *testing.T) {
	abrirPanel(t, nuevaPareja(true))
	comprobar(t, "cerrado", map[string]any{"focus_timer": false})
	ft := conectar(t)
	if _, err := ft.RequestName(focustimer.Nombre, dbus.NameFlagDoNotQueue); err != nil {
		t.Fatal(err)
	}
	comprobar(t, "abierto", map[string]any{"focus_timer": true})
	ft.ReleaseName(focustimer.Nombre)
	comprobar(t, "cerrado otra vez", map[string]any{"focus_timer": false})
}

func TestElEstadoCuentaPorQueNoBloquea(t *testing.T) {
	p := nuevaPareja(true)
	panel, _ := abrirPanel(t, p)
	p.pc.Cambio(enFoco(0))
	panel.FalloBloqueo = func() string { return "lista rota" }
	if b, motivo := panel.bloqueo(); b != "fallo" || motivo != "lista rota" {
		t.Fatal(b, motivo)
	}
	panel.Socket += "-no-existe"
	if b, motivo := panel.bloqueo(); b != "fallo" || motivo == "" {
		t.Fatal(b, motivo)
	}
}

func TestElegirPorDBus(t *testing.T) {
	p := nuevaPareja(true)
	panel, _ := abrirPanel(t, p)
	servicios := func() string {
		var ids []string
		for _, s := range estado(t)["servicios"].([][]any) {
			if s[1].(bool) {
				ids = append(ids, s[0].(string))
			}
		}
		return strings.Join(ids, " ")
	}
	if s := servicios(); s != "tiktok" {
		t.Fatal(s)
	}
	if err := llamar(t, "Elegir", "youtube", true).Err; err != nil {
		t.Fatal(err)
	}
	if s := servicios(); s != "tiktok youtube" {
		t.Fatal(s)
	}
	if llamar(t, "Elegir", "youtube.com", true).Err == nil {
		t.Fatal("acepta un dominio")
	}
	// El ayudante aún no ha bloqueado, pero el foco ya ha empezado.
	p.pc.Cambio(enFoco(0))
	if err := llamar(t, "Elegir", "tiktok", false).Err; err == nil || !strings.Contains(err.Error(), "durante un foco") {
		t.Fatal(err)
	}
	if s := servicios(); s != "tiktok youtube" {
		t.Fatal(s)
	}
	os.Remove(panel.Lista)
	if e := estado(t); e["bloqueo"] != "fallo" {
		t.Fatal("no cuenta que falta la lista: ", e["bloqueo"])
	}
}

func TestElAvisoSeQuitaYSeRecuperaDesdeLaVentana(t *testing.T) {
	panel, _ := abrirPanel(t, nuevaPareja(true))
	for _, quiere := range []bool{false, false, true, true, false} {
		if err := llamar(t, "Avisar", quiere).Err; err != nil {
			t.Fatal(err)
		}
		_, err := os.Stat(panel.SinAviso)
		if e := estado(t); e["avisar"] != quiere || (err != nil) != quiere {
			t.Fatalf("avisar = %v, fichero: %v", e["avisar"], err)
		}
	}
}

// Recién instalado el paquete, el ayudante no sabe a quién atender: no es un fallo.
func TestElEstadoCuentaQueFaltaActivar(t *testing.T) {
	panel, _ := abrirPanel(t, nuevaPareja(true))
	falta := true
	panel.PorActivar = func() bool { return falta }
	if b, _ := panel.bloqueo(); b != "por_activar" {
		t.Fatal(b)
	}
	falta = false
	if b, _ := panel.bloqueo(); b != "no" {
		t.Fatal(b)
	}
}

// Lo que no toca se rechaza aquí: así nunca arranca Focus Timer para nada.
func TestElTemporizadorPorDBus(t *testing.T) {
	p := nuevaPareja(true)
	var mu sync.Mutex // atiende otro hilo
	var pedidas []string
	panel := Panel{Nodo: p.pc, HayRed: func() bool { return true }, Ordenar: func(accion string) error {
		mu.Lock()
		defer mu.Unlock()
		pedidas = append(pedidas, accion)
		if accion == "parar" {
			return errors.New("Focus Timer no arranca")
		}
		return nil
	}}
	if err := panel.publicar(conectar(t)); err != nil {
		t.Fatal(err)
	}
	pedir := func(accion string) error { return llamar(t, "Temporizador", accion).Err }
	for _, a := range []string{"pausar", "seguir", "saltar", "parar", "otra"} {
		if pedir(a) == nil {
			t.Errorf("parado, acepta %s", a)
		}
	}
	if err := pedir("empezar"); err != nil {
		t.Error(err)
	}
	p.pc.Cambio(enFoco(0))
	if pedir("empezar") == nil {
		t.Error("en foco, acepta empezar")
	}
	if err := pedir("pausar"); err != nil {
		t.Error(err)
	}
	if err := pedir("parar"); err == nil || !strings.Contains(err.Error(), "no arranca") {
		t.Error("no cuenta el fallo: ", err)
	}
	mu.Lock()
	defer mu.Unlock()
	if hechas := strings.Join(pedidas, " "); hechas != "empezar pausar parar" {
		t.Error(hechas)
	}
}

func TestElEstadoSinCiclo(t *testing.T) {
	panel, _ := abrirPanel(t, nuevaPareja(true))
	comprobar(t, "cerrado", map[string]any{"ciclo": int64(0), "ciclos": int64(0),
		"hechas": int64(0), "etapas": int64(0), "proxima_ms": int64(0)})
	os.WriteFile(panel.AjustesFT, []byte("[io/github/focustimerhq/FocusTimer]\npomodoro-duration=3000\n"), 0o600)
	comprobar(t, "cerrado, con sus ajustes", map[string]any{"etapas": int64(4), "proxima_ms": int64(3_000_000)})
}
