package main

import (
	"regexp"
	"testing"
)

func TestNombre(t *testing.T) {
	if nombre != "foco" {
		t.Fatalf("nombre = %q, se esperaba %q", nombre, "foco")
	}
}

func TestEquipoEsEstableYNoRevelaLaMaquina(t *testing.T) {
	a := equipo("0123456789abcdef0123456789abcdef\n")
	if a != equipo("0123456789abcdef0123456789abcdef\n") {
		t.Fatal("cambia de una vez a otra")
	}
	if a == equipo("otra") {
		t.Fatal("dos máquinas dan lo mismo")
	}
	if !regexp.MustCompile(`^pc-[0-9a-f]{8}$`).MatchString(a) || a == "pc-01234567" {
		t.Fatalf("equipo = %q", a)
	}
}
