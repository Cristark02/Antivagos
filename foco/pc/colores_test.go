package main

import (
	"encoding/json"
	"math"
	"os/exec"
	"regexp"
	"strconv"
	"strings"
	"testing"
)

type paleta map[string]map[string]string

func leerColores(t *testing.T) (p paleta) {
	t.Helper()
	if err := json.Unmarshal([]byte(leerDoc(t, "foco/marca/colores.json")), &p); err != nil {
		t.Fatal(err)
	}
	return p
}

// contraste es el de las normas de accesibilidad (WCAG 2).
func contraste(a, b string) float64 {
	luz := func(color string) float64 {
		total := 0.0
		for i, peso := range []float64{0.2126, 0.7152, 0.0722} {
			n, err := strconv.ParseUint(color[1+2*i:3+2*i], 16, 8)
			if err != nil {
				panic(err)
			}
			c := float64(n) / 255
			if c <= 0.04045 {
				c /= 12.92
			} else {
				c = math.Pow((c+0.055)/1.055, 2.4)
			}
			total += peso * c
		}
		return total
	}
	x, y := luz(a), luz(b)
	return (math.Max(x, y) + 0.05) / (math.Min(x, y) + 0.05)
}

func TestLosColoresSeLeen(t *testing.T) {
	p := leerColores(t)
	marca := p["marca"]
	if marca["verde"] != "#17423A" || marca["coral"] != "#FF6B57" || marca["crema"] != "#F6E9D2" {
		t.Error("la marca es", marca)
	}
	if len(p["claro"]) != len(p["oscuro"]) || len(p["claro"]) < 30 {
		t.Errorf("%d colores en claro y %d en oscuro", len(p["claro"]), len(p["oscuro"]))
	}
	fondos := []string{"surface", "surfaceBright", "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer"}
	todos := append([]string{"surfaceContainerHigh", "surfaceContainerHighest"}, fondos...)
	for _, tema := range []string{"claro", "oscuro"} {
		c := p[tema]
		lee := func(texto, fondo string) {
			if c[texto] == "" || c[fondo] == "" {
				t.Fatalf("%s: falta %s o %s", tema, texto, fondo)
			}
			if n := contraste(c[texto], c[fondo]); n < 4.5 {
				t.Errorf("%s: %s sobre %s queda en %.2f", tema, texto, fondo, n)
			}
		}
		for _, x := range []string{"Primary", "PrimaryContainer", "Secondary", "SecondaryContainer", "Tertiary",
			"TertiaryContainer", "Error", "ErrorContainer", "Background", "SurfaceVariant"} {
			lee("on"+x, strings.ToLower(x[:1])+x[1:])
		}
		lee("inverseOnSurface", "inverseSurface")
		lee("inversePrimary", "inverseSurface")
		for _, fondo := range todos {
			for _, texto := range []string{"onSurface", "onSurfaceVariant", "primary", "secondary", "tertiary", "error"} {
				lee(texto, fondo)
			}
		}
		for _, fondo := range fondos {
			lee("outline", fondo) // Tomato escribe con él el número de la sesión
		}
		for papel, color := range c {
			if color == marca["coral"] {
				t.Errorf("%s: %s es coral, y se escribe con él o encima", tema, papel)
			}
		}
	}
}

// Lo que usa la ventana sale del mismo fichero que lo del móvil.
func TestLaVentanaUsaLosColoresComunes(t *testing.T) {
	p := leerColores(t)
	marca := leerDoc(t, "foco/pc/respaldo/marca.py")
	salida, err := exec.Command("/usr/bin/python3", "-I", "-c", marca+`
import json
print(json.dumps({"marca": MARCA, "claro": ACENTO[False], "oscuro": ACENTO[True]}))`).CombinedOutput()
	if err != nil {
		t.Fatal(string(salida))
	}
	var hay paleta
	if err := json.Unmarshal(salida, &hay); err != nil {
		t.Fatal(err)
	}
	for nombre, color := range p["marca"] {
		if hay["marca"][nombre] != color {
			t.Errorf("%s es %s en la ventana", nombre, hay["marca"][nombre])
		}
	}
	for _, tema := range []string{"claro", "oscuro"} {
		quiero := map[string]string{"accent_bg_color": p[tema]["primary"], "accent_fg_color": p[tema]["onPrimary"], "accent_color": p[tema]["primary"]}
		for nombre, color := range quiero {
			if hay[tema][nombre] != color {
				t.Errorf("%s: %s es %q y no %s", tema, nombre, hay[tema][nombre], color)
			}
		}
	}
	// Ni uno escrito a mano
	for _, f := range []string{"ventana.py", "textos.py", "principal.py"} {
		if suelto := regexp.MustCompile(`#[0-9A-Fa-f]{6}\b|0x[0-9A-Fa-f]{2} / 255`).FindString(leerDoc(t, "foco/pc/respaldo/"+f)); suelto != "" {
			t.Errorf("%s: color suelto %s", f, suelto)
		}
	}
}

func TestLaPantallaDeArranqueDelMovilEsDeLaMarca(t *testing.T) {
	p := leerColores(t)
	contiene(t, leerDoc(t, "androidApp/src/main/res/values/splash.xml"), p["claro"]["surface"])
	contiene(t, leerDoc(t, "androidApp/src/main/res/values-night/splash.xml"), p["oscuro"]["surface"])
}
