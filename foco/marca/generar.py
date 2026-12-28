#!/usr/bin/env python3
"""Genera todos los iconos de Foco a partir de foco.svg. Solo usa la biblioteca estándar.

Uso: generar.py               escribe los ficheros
     generar.py --comprobar   no escribe nada; falla si alguno no es el que saldría
     generar.py --muestra F   guarda en F un PNG con la marca a varios tamaños
"""
import math
import re
import struct
import sys
import xml.etree.ElementTree as ET
import zlib
from functools import lru_cache
from pathlib import Path

AQUI = Path(__file__).resolve().parent
RAIZ = AQUI.parent.parent
SVG = "{http://www.w3.org/2000/svg}"
AVISO = "Generado por foco/marca/generar.py a partir de foco.svg: no lo edites a mano."


# --- El maestro ---------------------------------------------------------------

def puntos(trazo):
    """Los contornos de un trazo como polígonos. Entiende M H V L A Z absolutas."""
    fichas = re.findall(r"[A-Za-z]|-?\d*\.?\d+", trazo)
    contornos, actual, i, x, y, orden = [], [], 0, 0.0, 0.0, ""

    def toma(n):
        nonlocal i
        i += n
        return [float(f) for f in fichas[i - n:i]]

    while i < len(fichas):
        if fichas[i].isalpha():
            orden = fichas[i]
            i += 1
        if orden == "Z":
            contornos.append(actual)
            actual = []
            continue
        x0, y0 = x, y
        if orden in "ML":
            x, y = toma(2)
        elif orden == "H":
            x, = toma(1)
        elif orden == "V":
            y, = toma(1)
        elif orden == "A":
            r, ry, giro, grande, sentido, x, y = toma(7)
            assert r == ry and not giro and not grande, "solo arcos de circunferencia cortos"
            actual += arco(x0, y0, r, sentido, x, y)
        else:
            raise ValueError(f"orden {orden!r} sin implementar")
        actual.append((x, y))
    return contornos


def arco(x0, y0, r, sentido, x1, y1, pasos=48):
    dx, dy = x1 - x0, y1 - y0
    largo = math.hypot(dx, dy)
    alto = math.sqrt(max(0.0, r * r - largo * largo / 4)) * (1 if sentido else -1)
    cx, cy = (x0 + x1) / 2 - dy / largo * alto, (y0 + y1) / 2 + dx / largo * alto
    a0, a1 = math.atan2(y0 - cy, x0 - cx), math.atan2(y1 - cy, x1 - cx)
    if sentido and a1 <= a0:
        a1 += 2 * math.pi
    if not sentido and a1 >= a0:
        a1 -= 2 * math.pi
    return [(cx + r * math.cos(a0 + (a1 - a0) * k / pasos),
             cy + r * math.sin(a0 + (a1 - a0) * k / pasos)) for k in range(1, pasos)]


maestro = {p.get("id"): p for p in ET.parse(AQUI / "foco.svg").iter(SVG + "path")}
FONDO, MARCA = (maestro[i].get("d") for i in ("fondo", "marca"))
COLOR_FONDO, COLOR_MARCA = (maestro[i].get("fill") for i in ("fondo", "marca"))
DX, DY, ESCALA = map(float, re.fullmatch(
    r"translate\((\S+) (\S+)\) scale\((\S+)\)", maestro["marca"].get("transform")).groups())
EN_ICONO = (ESCALA, DX, DY)

_todos = [p for c in puntos(MARCA) for p in c]
X0, X1 = min(p[0] for p in _todos), max(p[0] for p in _todos)
Y0, Y1 = min(p[1] for p in _todos), max(p[1] for p in _todos)


def centrada(lado, alto):
    """Escala y posición para que la marca mida ALTO, centrada en un cuadrado de LADO."""
    escala = alto / (Y1 - Y0)
    return tuple(round(v, 4) for v in (
        escala, lado / 2 - escala * (X0 + X1) / 2, lado / 2 - escala * (Y0 + Y1) / 2))


# --- Imágenes -----------------------------------------------------------------

@lru_cache(None)
def cobertura(trazo, lado, escala, dx, dy, finas=8):
    """Cuánto tapa el trazo cada píxel, de 0 a 1."""
    poligonos = [[(x * escala + dx, y * escala + dy) for x, y in c] for c in puntos(trazo)]
    bordes = [(a, b) for c in poligonos for a, b in zip(c, c[1:] + c[:1]) if a[1] != b[1]]
    total = [0.0] * (lado * lado)
    for fila in range(lado * finas):
        y = (fila + 0.5) / finas
        cortes = sorted(a[0] + (y - a[1]) * (b[0] - a[0]) / (b[1] - a[1])
                        for a, b in bordes if (a[1] <= y) != (b[1] <= y))
        base = fila // finas * lado
        for izq, der in zip(cortes[::2], cortes[1::2]):
            izq, der = max(izq, 0.0), min(der, float(lado))
            for px in range(int(izq), min(lado, math.ceil(der))):
                total[base + px] += (min(der, px + 1) - max(izq, px)) / finas
    return total


def rgb(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))


def pintar(lado, capas):
    """RGBA de LADO x LADO. Cada capa: color y cobertura, o None si lo llena todo."""
    pixeles = bytearray()
    capas = [(rgb(color), tapa) for color, tapa in capas]
    for i in range(lado * lado):
        r = g = b = a = 0.0
        for color, tapa in capas:
            t = 1.0 if tapa is None else min(1.0, tapa[i])
            r, g, b = (v * (1 - t) + c * t for v, c in zip((r, g, b), color))
            a = a * (1 - t) + t
        pixeles += bytes(round(v / a) if a else 0 for v in (r, g, b)) + bytes([round(a * 255)])
    return bytes(pixeles)


def png(ancho, alto, pixeles):
    def trozo(tipo, datos):
        return struct.pack(">I", len(datos)) + tipo + datos + struct.pack(">I", zlib.crc32(tipo + datos))
    paso = ancho * 4
    filas = b"".join(b"\0" + pixeles[i:i + paso] for i in range(0, len(pixeles), paso))
    return (b"\x89PNG\r\n\x1a\n" + trozo(b"IHDR", struct.pack(">2I5B", ancho, alto, 8, 6, 0, 0, 0))
            + trozo(b"IDAT", zlib.compress(filas, 9)) + trozo(b"IEND", b""))


@lru_cache(None)
def icono(lado, lleno=False):
    """El icono en PNG; LLENO, sin esquinas redondas, para quien las recorta él."""
    k = lado / 100
    escala, dx, dy = (v * k for v in EN_ICONO)
    return png(lado, lado, pintar(lado, [
        (COLOR_FONDO, None if lleno else cobertura(FONDO, lado, k, 0, 0)),
        (COLOR_MARCA, cobertura(MARCA, lado, escala, dx, dy))]))


def ico(lados):
    imagenes = [icono(n) for n in lados]
    cabecera, sitio = struct.pack("<3H", 0, 1, len(lados)), 6 + 16 * len(lados)
    for lado, imagen in zip(lados, imagenes):
        cabecera += struct.pack("<4B2H2I", lado % 256, lado % 256, 0, 0, 1, 32, len(imagen), sitio)
        sitio += len(imagen)
    return cabecera + b"".join(imagenes)


def icns(tipos):
    cuerpo = b"".join(t + struct.pack(">I", len(icono(n)) + 8) + icono(n) for t, n in tipos)
    return b"icns" + struct.pack(">I", len(cuerpo) + 8) + cuerpo


# --- Textos -------------------------------------------------------------------

def vector(tamaño, lado, donde, color):
    escala, dx, dy = donde
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {AVISO} -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{tamaño}dp"
    android:height="{tamaño}dp"
    android:viewportWidth="{lado}"
    android:viewportHeight="{lado}">
    <group
        android:scaleX="{escala}"
        android:scaleY="{escala}"
        android:translateX="{dx}"
        android:translateY="{dy}">
        <path
            android:fillColor="{color}"
            android:pathData="{MARCA}" />
    </group>
</vector>
"""


def simbolico():
    escala, dx, dy = centrada(16, 14)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 16 16">
  <!-- {AVISO} -->
  <path fill="#2e3436" transform="translate({dx} {dy}) scale({escala})" d="{MARCA}"/>
</svg>
"""


def color_fondo():
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {AVISO} -->
<resources>
    <color name="ic_launcher_background">{COLOR_FONDO}</color>
</resources>
"""


# --- Qué va en cada sitio -------------------------------------------------------

def ficheros():
    comun = "shared/src/commonMain/composeResources/drawable/"
    android = "androidApp/src/main/"
    hicolor = "foco/pc/iconos/hicolor/"
    # En el icono adaptable solo se ve seguro un círculo de 66 de los 108.
    adaptable, pequeño = centrada(108, 50), centrada(24, 20)
    salida = {
        comun + "ic_launcher_foreground.xml": vector(108, 108, adaptable, COLOR_MARCA),
        comun + "ic_launcher_monochrome.xml": vector(108, 108, adaptable, "#000000"),
        # Conservan el nombre que les dio Tomato para no cambiar el código que los usa.
        comun + "tomato_logo_notification.xml": vector(24, 24, pequeño, "#000000"),
        android + "res/drawable/tomato_logo_quick_tile.xml": vector(24, 24, pequeño, "#e3e3e3"),
        android + "res/values/ic_launcher_background.xml": color_fondo(),
        android + "ic_launcher-playstore.png": icono(512, lleno=True),
        hicolor + "scalable/apps/app.foco.Pomodoro.svg": (AQUI / "foco.svg").read_text("utf-8"),
        hicolor + "symbolic/apps/app.foco.Pomodoro-symbolic.svg": simbolico(),
        # La versión de escritorio de Tomato: Foco no la publica, pero se compila.
        "shared/src/jvmMain/composeResources/drawable/logo.png": icono(512),
        "desktopApp/src/main/logo.ico": ico([16, 24, 32, 48, 64, 128, 256]),
        "desktopApp/src/main/logo.icns": icns([(b"ic07", 128), (b"ic08", 256), (b"ic09", 512)]),
    }
    for idioma in ("en-US", "es-ES"):
        salida[f"fastlane/metadata/android/{idioma}/images/icon.png"] = icono(512)
    return {ruta: d.encode() if isinstance(d, str) else d for ruta, d in salida.items()}


def sin_comprimir(datos):
    """Los PNG que haya dentro, descomprimidos: cada versión de zlib comprime distinto."""
    imagenes, i = [], datos.find(b"\x89PNG")
    while i >= 0:
        i += 8
        cabecera, comprimido, tipo = b"", b"", b""
        while tipo != b"IEND":
            largo, tipo = struct.unpack(">I4s", datos[i:i + 8])
            cuerpo = datos[i + 8:i + 8 + largo]
            cabecera += cuerpo if tipo == b"IHDR" else b""
            comprimido += cuerpo if tipo == b"IDAT" else b""
            i += largo + 12
        imagenes.append((cabecera, zlib.decompress(comprimido)))
        i = datos.find(b"\x89PNG", i)
    return imagenes or datos


def distinto(ruta, datos):
    try:
        actual = (RAIZ / ruta).read_bytes()
        return actual != datos and sin_comprimir(actual) != sin_comprimir(datos)
    except (OSError, struct.error, zlib.error):
        return True


def muestra(destino):
    """La marca sola y el icono a 16, 48 y 512 px, sobre claro y sobre oscuro."""
    lados, ancho, alto = (16, 48, 512), 1240, 1120
    lienzo = bytearray()
    for y in range(alto):
        lienzo += bytes((250, 250, 250, 255) if y < alto // 2 else (30, 30, 30, 255)) * ancho
    for mitad, tinta in enumerate(("#2e3436", "#ffffff")):
        x = 16
        for lado in lados:
            solo = pintar(lado, [(tinta, cobertura(MARCA, lado, *centrada(lado, lado * 14 / 16)))])
            k = lado / 100
            entero = pintar(lado, [(COLOR_FONDO, cobertura(FONDO, lado, k, 0, 0)),
                                   (COLOR_MARCA, cobertura(MARCA, lado, *(v * k for v in EN_ICONO)))])
            for imagen in (solo, entero):
                for i in range(lado * lado):
                    a = imagen[i * 4 + 3] / 255
                    p = ((mitad * alto // 2 + 24 + i // lado) * ancho + x + i % lado) * 4
                    for c in range(3):
                        lienzo[p + c] = round(lienzo[p + c] * (1 - a) + imagen[i * 4 + c] * a)
                x += lado + 12
    Path(destino).write_bytes(png(ancho, alto, bytes(lienzo)))


def main(args):
    if args[:1] == ["--muestra"] and len(args) == 2:
        muestra(args[1])
        return 0
    if args not in ([], ["--comprobar"]):
        print(__doc__, file=sys.stderr)
        return 2
    cambian = {r: d for r, d in ficheros().items() if distinto(r, d)}
    for ruta, datos in cambian.items():
        if args:
            print("no es el que genera foco/marca/generar.py:", ruta)
        else:
            (RAIZ / ruta).parent.mkdir(parents=True, exist_ok=True)
            (RAIZ / ruta).write_bytes(datos)
            print("escrito", ruta)
    return 1 if args and cambian else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
