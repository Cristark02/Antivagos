package main

import (
	"bytes"
	"context"
	"errors"
	"log"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"sync"
	"testing"
	"time"

	"foco/focustimer"
	"foco/respaldo"
	"foco/sincro"

	"github.com/godbus/dbus/v5"
)

const (
	codigoFalso = "ABCD-EFGH-JKMN-2345"
	enBus       = "FOCO_PRUEBA_BUS_PRIVADO"
	busVacio    = `<busconfig><type>session</type><listen>unix:tmpdir=/tmp</listen><auth>EXTERNAL</auth>
<policy context="default"><allow send_destination="*" eavesdrop="true"/><allow eavesdrop="true"/><allow own="*"/></policy></busconfig>`
)

// registro es una salida que se puede leer mientras otros escriben.
type registro struct {
	mu sync.Mutex
	b  bytes.Buffer
}

func (r *registro) Write(p []byte) (int, error) {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.b.Write(p)
}

func (r *registro) String() string {
	r.mu.Lock()
	defer r.mu.Unlock()
	return r.b.String()
}

// sinCodigo falla si la salida lleva el código, con guiones o sin ellos.
func sinCodigo(t *testing.T, de, salida string) {
	t.Helper()
	if strings.Contains(strings.ReplaceAll(salida, "-", ""), strings.ReplaceAll(codigoFalso, "-", "")) {
		t.Errorf("%s enseña el código:\n%s", de, salida)
	}
}

// El programa entero en un bus privado, sin red ni ayudante para que además
// registre fallos, y todo lo que se le puede pedir menos el QR de emparejar.
func TestElCodigoNoSaleEnElRegistroNiPorDBus(t *testing.T) {
	if os.Getenv(enBus) == "" {
		conf := filepath.Join(t.TempDir(), "bus.conf")
		os.WriteFile(conf, []byte(busVacio), 0o600)
		cmd := exec.Command("dbus-run-session", "--config-file="+conf, "--", os.Args[0], "-test.run=^"+t.Name()+"$", "-test.v")
		cmd.Env = append(os.Environ(), enBus+"=1")
		if salida, err := cmd.CombinedOutput(); err != nil || !strings.Contains(string(salida), "--- PASS: "+t.Name()) {
			t.Fatalf("%v\n%s", err, salida)
		}
		return
	}
	var dicho registro
	log.SetOutput(&dicho)
	defer log.SetOutput(os.Stderr)
	dir := t.TempDir()
	bus, err := focustimer.Conectar()
	if err != nil {
		t.Fatal(err)
	}
	defer bus.Close()
	ctx, parar := context.WithCancel(context.Background())
	fin := make(chan error, 1)
	go func() {
		fin <- servir(ctx, bus, ajustes{codigo: codigoFalso, equipo: "pc-1", rev: filepath.Join(dir, "rev"),
			sinAviso: filepath.Join(dir, "sin-aviso"), socket: filepath.Join(dir, "no-hay"), lista: filepath.Join(dir, "no-hay.json"),
			abrirRed: func() (sincro.Transporte, error) { return nil, errors.New("sin red") }})
	}()

	cliente, err := dbus.ConnectSessionBus()
	if err != nil {
		t.Fatal(err)
	}
	defer cliente.Close()
	foco := cliente.Object(respaldo.Nombre, respaldo.Ruta)
	var estado map[string]dbus.Variant
	for limite := time.Now().Add(5 * time.Second); ; time.Sleep(10 * time.Millisecond) {
		if err = foco.Call(respaldo.Nombre+".Estado", 0).Store(&estado); err == nil {
			break
		}
		if time.Now().After(limite) {
			t.Fatal(err)
		}
	}
	for clave, valor := range estado {
		sinCodigo(t, "Estado."+clave, valor.String())
	}
	for _, orden := range [][]any{
		{"QR", "sync"}, {"QR", "otro"}, {"Elegir", "tiktok", true}, {"Avisar", false}, {"Avisar", true}, {"Buscar"},
	} {
		if err := foco.Call(respaldo.Nombre+"."+orden[0].(string), 0, orden[1:]...).Err; err != nil {
			sinCodigo(t, orden[0].(string), err.Error())
		}
	}
	time.Sleep(time.Second) // que vigilar y la red digan lo suyo
	parar()
	if err := <-fin; err != nil {
		t.Fatal(err)
	}
	if !strings.Contains(dicho.String(), "Sin red") {
		t.Fatalf("no se ha recogido el registro: %q", dicho.String())
	}
	sinCodigo(t, "el registro", dicho.String())
}

// Todas las órdenes con el código guardado, sin pantalla ni bus: fallan, y al
// fallar tampoco lo enseñan. Solo pueden «foco emparejar» e install.sh.
func TestLasOrdenesNoEnseñanElCodigo(t *testing.T) {
	casa := t.TempDir()
	foco := filepath.Join(casa, "foco")
	if salida, err := exec.Command("go", "build", "-o", foco, ".").CombinedOutput(); err != nil {
		t.Fatalf("%v\n%s", err, salida)
	}
	fichero := filepath.Join(casa, ".config", "foco", "codigo")
	os.MkdirAll(filepath.Dir(fichero), 0o700)
	os.WriteFile(fichero, []byte(codigoFalso+"\n"), 0o600)
	for _, args := range [][]string{
		{}, {"qr"}, {"ventana"}, {"version"}, {"nada"}, {"helper"}, {"helper", "--nada"},
	} {
		ctx, fin := context.WithTimeout(context.Background(), 10*time.Second)
		cmd := exec.CommandContext(ctx, foco, args...)
		cmd.Env = []string{"HOME=" + casa, "PATH=/usr/bin:/bin", "XDG_RUNTIME_DIR=" + casa,
			"DBUS_SESSION_BUS_ADDRESS=unix:path=" + casa + "/no-hay", "GDK_BACKEND=x11"}
		salida, _ := cmd.CombinedOutput()
		fin()
		if len(salida) == 0 {
			t.Errorf("foco %v no dice nada", args)
		}
		sinCodigo(t, "foco "+strings.Join(args, " "), string(salida))
	}
	salida, err := simular(t, "uninstall.sh", "--dry-run")
	if err != nil {
		t.Fatal(err)
	}
	sinCodigo(t, "uninstall.sh", salida)
}
