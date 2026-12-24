package main

import "testing"

func TestNombre(t *testing.T) {
	if nombre != "foco" {
		t.Fatalf("nombre = %q, se esperaba %q", nombre, "foco")
	}
}
