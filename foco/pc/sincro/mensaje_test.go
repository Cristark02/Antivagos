package sincro

import (
	"encoding/json"
	"os"
	"testing"
)

type vectores struct {
	Key   string `json:"key"`
	Cases []struct {
		Name      string `json:"name"`
		Message   string `json:"message"`
		Valid     bool   `json:"valid"`
		Canonical string `json:"canonical"`
	} `json:"cases"`
}

func TestVectores(t *testing.T) {
	datos, err := os.ReadFile("../../vectors/messages.json")
	if err != nil {
		t.Fatal(err)
	}
	var v vectores
	if err := json.Unmarshal(datos, &v); err != nil {
		t.Fatal(err)
	}
	if len(v.Cases) < 15 {
		t.Fatalf("solo %d casos", len(v.Cases))
	}
	for _, c := range v.Cases {
		t.Run(c.Name, func(t *testing.T) {
			m, err := Abrir([]byte(c.Message), v.Key)
			if (err == nil) != c.Valid {
				t.Fatalf("válido = %v, se esperaba %v (error: %v)", err == nil, c.Valid, err)
			}
			if c.Valid && m.canonico() != c.Canonical {
				t.Fatalf("canónico = %q, se esperaba %q", m.canonico(), c.Canonical)
			}
		})
	}
}

func TestFirmarYAbrir(t *testing.T) {
	original := Mensaje{Type: TipoState, Rev: num(3), Device: "pc-1", Mode: Focus,
		Status: Running, ElapsedMs: num(0), DurationMs: num(1500000)}
	datos := original.Firmar("clave")
	m, err := Abrir(datos, "clave")
	if err != nil {
		t.Fatal(err)
	}
	if m.canonico() != original.canonico() {
		t.Fatalf("canónico = %q, se esperaba %q", m.canonico(), original.canonico())
	}
	if _, err := Abrir(datos, "otra"); err == nil {
		t.Fatal("se aceptó con otra clave")
	}
}
