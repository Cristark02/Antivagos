package bloqueo

import (
	"os"
	"path/filepath"
	"slices"
	"testing"
)

func escribirLista(t *testing.T, json string) string {
	t.Helper()
	ruta := filepath.Join(t.TempDir(), "blocklist.json")
	if err := os.WriteFile(ruta, []byte(json), 0o644); err != nil {
		t.Fatal(err)
	}
	return ruta
}

func TestOmiteLosServiciosDesactivados(t *testing.T) {
	l, err := LeerLista(escribirLista(t, `{"version":1,"services":[
		{"id":"a","domains":["a.com"],"linux_proc":["A"]},
		{"id":"b","enabled":false,"domains":["b.com"],"linux_proc":["B"]},
		{"id":"c","enabled":true,"domains":["c.com","a.com"]}]}`))
	if err != nil {
		t.Fatal(err)
	}
	if d := l.Dominios(); !slices.Equal(d, []string{"a.com", "c.com"}) {
		t.Errorf("dominios = %v", d)
	}
	if p := l.Procesos(); !slices.Equal(p, []string{"A"}) {
		t.Errorf("procesos = %v", p)
	}
}

func TestLaListaCompartidaVale(t *testing.T) {
	l, err := LeerLista("../../blocklist.json")
	if err != nil {
		t.Fatal(err)
	}
	d := l.Dominios()
	if !slices.Contains(d, "instagram.com") || slices.Contains(d, "youtube.com") || slices.Contains(d, "discord.com") {
		t.Errorf("dominios = %v", d)
	}
	if err := nuevoHosts(t, "").Aplicar(d); err != nil {
		t.Error(err)
	}
}

func TestListaRotaOAusente(t *testing.T) {
	for _, ruta := range []string{"no-existe.json", escribirLista(t, "{"), escribirLista(t, `{"version":2,"services":[]}`)} {
		if _, err := LeerLista(ruta); err == nil {
			t.Errorf("acepta %s", ruta)
		}
	}
}
