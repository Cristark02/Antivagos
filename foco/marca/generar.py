#!/usr/bin/env python3
"""Genera los iconos de Antivagos a partir de antivagos.svg, y los colores y las caras para las dos aplicaciones. Solo usa la biblioteca estándar.

Uso: generar.py               escribe los ficheros
     generar.py --comprobar   no escribe nada; falla si alguno no es el que saldría
     generar.py --muestra F   guarda en F un PNG con la marca a varios tamaños
"""
import json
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
AVISO = "Generado por foco/marca/generar.py a partir de antivagos.svg: no lo edites a mano."
COLORES = json.loads((AQUI / "colores.json").read_text("utf-8"))
CARAS = ("foco", "pausa", "descanso")


# --- El maestro ---------------------------------------------------------------

def elipse(cx, cy, rx, ry):
    kx, ky = rx * 0.5523, ry * 0.5523
    return [("M", cx - rx, cy), ("C", cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry),
            ("C", cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy),
            ("C", cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry),
            ("C", cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy), ("Z",)]


def redondeado(ancho, alto, r):
    k = r * (1 - 0.5523)
    return [("M", r, 0), ("L", ancho - r, 0), ("C", ancho - k, 0, ancho, k, ancho, r),
            ("L", ancho, alto - r), ("C", ancho, alto - k, ancho - k, alto, ancho - r, alto),
            ("L", r, alto), ("C", k, alto, 0, alto - k, 0, alto - r),
            ("L", 0, r), ("C", 0, k, k, 0, r, 0), ("Z",)]


def ordenes(trazo):
    """Un trazo de SVG con M L C Q Z absolutas, con las Q pasadas a C."""
    fichas, i, x, y, orden, salida = re.findall(r"[A-Za-z]|-?\d*\.?\d+", trazo), 0, 0, 0, "", []
    while i < len(fichas):
        if fichas[i].isalpha():
            orden, i = fichas[i], i + 1
        if orden not in "MLCQZ":
            raise ValueError(f"orden {orden!r} sin implementar")
        n = {"M": 2, "L": 2, "C": 6, "Q": 4, "Z": 0}[orden]
        v, i = [float(f) for f in fichas[i:i + n]], i + n
        if orden == "Q":
            a, b, x1, y1 = v
            v = [x + (a - x) * 2 / 3, y + (b - y) * 2 / 3, x1 + (a - x1) * 2 / 3, y1 + (b - y1) * 2 / 3, x1, y1]
        salida.append(("C" if orden == "Q" else orden, *(round(n, 3) for n in v)))
        if v:
            x, y = v[-2:]
    return salida


def capas(nombre):
    """Lo que hay en un dibujo, de atrás adelante: (órdenes, relleno, borde, grosor). La primera es el fondo."""
    salida = []

    def baja(nodo, heredado):
        estilo = {k: nodo.get(k, heredado.get(k)) for k in ("fill", "stroke", "stroke-width")}
        medida = lambda *claves: [float(nodo.get(c)) for c in claves]
        tipo = nodo.tag.removeprefix(SVG)
        if tipo == "rect":
            forma = redondeado(*medida("width", "height", "rx"))
        elif tipo == "ellipse":
            forma = elipse(*medida("cx", "cy", "rx", "ry"))
        elif tipo == "circle":
            forma = elipse(*medida("cx", "cy", "r", "r"))
        elif tipo == "path":
            forma = ordenes(nodo.get("d"))
        else:
            assert tipo in ("svg", "g", "title"), f"<{tipo}> sin implementar"
            forma = None
        if forma:
            relleno, borde = (None if estilo[k] in (None, "none") else estilo[k] for k in ("fill", "stroke"))
            sueltos = {relleno, borde} - {None, *COLORES["marca"].values()}
            assert not sueltos, f"{nombre}.svg: {sueltos} no está en colores.json"
            salida.append((forma, relleno, borde, float(estilo["stroke-width"] or 0) if borde else 0))
        for hijo in nodo:
            baja(hijo, estilo)

    baja(ET.parse(AQUI / f"{nombre}.svg").getroot(), {})
    return salida


def contornos(forma, pasos=24):
    """Los puntos de cada trozo del trazo."""
    salida = []
    for orden, *v in forma:
        if orden == "M":
            salida.append([tuple(v)])
        elif orden == "L":
            salida[-1].append(tuple(v))
        elif orden == "C":
            x0, y0 = salida[-1][-1]
            for k in range(1, pasos + 1):
                t = k / pasos
                p = ((1 - t) ** 3, 3 * t * (1 - t) ** 2, 3 * t * t * (1 - t), t ** 3)
                salida[-1].append((p[0] * x0 + p[1] * v[0] + p[2] * v[2] + p[3] * v[4],
                                   p[0] * y0 + p[1] * v[1] + p[2] * v[3] + p[3] * v[5]))
    return salida


def capsula(a, b, r, pasos=16):
    """Un segmento con grosor y puntas redondas."""
    giro = math.atan2(b[1] - a[1], b[0] - a[0]) + math.pi / 2
    return [(c[0] + r * math.cos(g + math.pi * k / pasos), c[1] + r * math.sin(g + math.pi * k / pasos))
            for c, g in ((a, giro), (b, giro + math.pi)) for k in range(pasos + 1)]


def poligonos(capa):
    """Una capa como [(color, polígonos)]: lo que se pinta es la unión de ellos."""
    forma, relleno, borde, grosor = capa
    trozos = contornos(forma)
    if relleno:
        yield relleno, trozos
    if borde:
        yield borde, [capsula(a, b, grosor / 2) for c in trozos for a, b in zip(c, c[1:])]


FONDO, *FIGURA = capas("antivagos")
COLOR_FONDO = FONDO[1]
TINTAS = [t for capa in FIGURA for t in poligonos(capa)]
_todos = [p for _, trozos in TINTAS for c in trozos for p in c]
X0, X1 = min(p[0] for p in _todos), max(p[0] for p in _todos)
Y0, Y1 = min(p[1] for p in _todos), max(p[1] for p in _todos)
RADIO = max(math.dist(p, ((X0 + X1) / 2, (Y0 + Y1) / 2)) for p in _todos)


def centrada(lado, alto):
    """Escala y posición para que la figura mida ALTO, centrada en un cuadrado de LADO."""
    escala = alto / (Y1 - Y0)
    return tuple(round(v, 4) for v in (
        escala, lado / 2 - escala * (X0 + X1) / 2, lado / 2 - escala * (Y0 + Y1) / 2))


# --- Imágenes -----------------------------------------------------------------

def cobertura(trozos, lado, escala, dx, dy, finas=8):
    """Cuánto tapa la unión de los polígonos cada píxel, de 0 a 1."""
    filas = [[] for _ in range(lado * finas)]
    for c in trozos:
        c = [(x * escala + dx, (y * escala + dy) * finas - 0.5) for x, y in c]
        cortes = {}
        for a, b in zip(c, c[1:] + c[:1]):
            if a[1] > b[1]:
                a, b = b, a
            for fila in range(max(0, math.ceil(a[1])), min(lado * finas, math.ceil(b[1]))):
                cortes.setdefault(fila, []).append(a[0] + (fila - a[1]) * (b[0] - a[0]) / (b[1] - a[1]))
        for fila, xs in cortes.items():
            xs.sort()
            filas[fila] += zip(xs[::2], xs[1::2])
    total = [0.0] * (lado * lado)
    for fila, tramos in enumerate(filas):
        base, hecho = fila // finas * lado, 0.0
        for izq, der in sorted(tramos):
            izq, der = max(izq, hecho), min(der, float(lado))
            for px in range(int(izq), min(lado, math.ceil(der))):
                total[base + px] += max(0.0, min(der, px + 1) - max(izq, px)) / finas
            hecho = max(hecho, der)
    return total


@lru_cache(None)
def silueta(fino=4):
    """La figura en un solo color, como trazo: lo que tiene el color del fondo queda hueco."""
    lado = 100 * fino
    lleno = [0.0] * (lado * lado)
    for color, trozos in TINTAS:
        tinta = color != COLOR_FONDO
        lleno = [v * (1 - t) + t * tinta for v, t in zip(lleno, cobertura(trozos, lado, fino, 0, 0))]
    # Se sigue la línea que separa lo lleno de lo hueco, de casilla en casilla.
    sigue = {}
    for y in range(lado - 1):
        for x in range(lado - 1):
            esquinas = [(x, y), (x + 1, y), (x + 1, y + 1), (x, y + 1)]
            v = [lleno[b * lado + a] for a, b in esquinas]
            if len({n > 0.5 for n in v}) == 1:
                continue
            entra, sale = [], []
            for k in range(4):
                (ax, ay), (bx, by), va, vb = esquinas[k], esquinas[k - 3], v[k], v[k - 3]
                if (va > 0.5) != (vb > 0.5):
                    t = (0.5 - va) / (vb - va)
                    lado_ = (min((ax, ay), (bx, by)), max((ax, ay), (bx, by)))
                    (sale if va > 0.5 else entra).append(
                        (lado_, ((ax + (bx - ax) * t + 0.5) / fino, (ay + (by - ay) * t + 0.5) / fino)))
            for (desde, punto), (hasta, _) in zip(entra, sale):
                sigue[desde] = (punto, hasta)
    salida = []
    while sigue:
        punto, hasta = sigue.pop(next(iter(sigue)))
        linea = [punto]
        while hasta in sigue:
            punto, hasta = sigue.pop(hasta)
            linea.append(punto)
        medio = len(linea) // 2
        linea = aligerar(linea[:medio + 1])[:-1] + aligerar(linea[medio:] + linea[:1])[:-1]
        salida.append("M" + " L".join(f"{x:.2f} {y:.2f}" for x, y in linea) + " Z")
    return " ".join(salida)


def aligerar(linea, margen=0.04):
    """Quita los puntos que apenas se apartan de la recta."""
    if len(linea) < 3:
        return linea
    (ax, ay), (bx, by) = linea[0], linea[-1]
    largo = math.hypot(bx - ax, by - ay) or 1
    lejos, k = max((abs((bx - ax) * (y - ay) - (by - ay) * (x - ax)) / largo, k)
                   for k, (x, y) in enumerate(linea[1:-1], 1))
    if lejos < margen:
        return [linea[0], linea[-1]]
    return aligerar(linea[:k + 1], margen)[:-1] + aligerar(linea[k:], margen)


def rgb(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))


def pintar(lado, capas):
    """RGBA de LADO x LADO. Cada capa: color y cobertura, o None si lo llena todo."""
    nada = (0.0, 0.0, 0.0, 0.0)
    pixeles = [nada] * (lado * lado)
    for color, tapa in capas:
        r, g, b = rgb(color)
        lleno = (r, g, b, 1.0)
        if tapa is None:
            pixeles = [lleno] * (lado * lado)
            continue
        for i, t in enumerate(tapa):
            if t >= 1:
                pixeles[i] = lleno
            elif t:
                r0, g0, b0, a0 = pixeles[i]
                pixeles[i] = (r0 * (1 - t) + r * t, g0 * (1 - t) + g * t, b0 * (1 - t) + b * t, a0 * (1 - t) + t)
    bytes_de = lru_cache(None)(lambda p: bytes((*(round(v / p[3]) if p[3] else 0 for v in p[:3]), round(p[3] * 255))))
    return b"".join(map(bytes_de, pixeles))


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
    fondo = None if lleno else cobertura(contornos(FONDO[0]), lado, k, 0, 0)
    return png(lado, lado, pintar(lado, [(COLOR_FONDO, fondo)] + [
        (color, cobertura(trozos, lado, k, 0, 0)) for color, trozos in TINTAS]))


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

def trazo(forma):
    return " ".join(o + " ".join(f"{n:g}" for n in v) for o, *v in forma)


def vector(tamaño, lado, donde, trazos):
    """Un dibujo de Android. TRAZOS: los atributos de cada uno, sin el «android:»."""
    escala, dx, dy = donde
    dentro = "".join("\n        <path" + "".join(
        f'\n            android:{k}="{v}"' for k, v in t.items()) + " />" for t in trazos)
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
        android:translateY="{dy}">{dentro}
    </group>
</vector>
"""


def en_color(capas):
    for forma, relleno, borde, grosor in capas:
        t = {"fillColor": relleno} if relleno else {}
        if borde:
            t |= {"strokeColor": borde, "strokeWidth": f"{grosor:g}",
                  "strokeLineCap": "round", "strokeLineJoin": "round"}
        yield t | {"pathData": trazo(forma)}


def de_un_color(color):
    return [{"fillColor": color, "fillType": "evenOdd", "pathData": silueta()}]


def simbolico():
    escala, dx, dy = centrada(16, 15)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 16 16">
  <!-- {AVISO} -->
  <path fill="#2e3436" fill-rule="evenodd" transform="translate({dx} {dy}) scale({escala})" d="{silueta()}"/>
</svg>
"""


def color_fondo():
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {AVISO} -->
<resources>
    <color name="ic_launcher_background">{COLOR_FONDO}</color>
</resources>
"""


# --- Los colores y las caras, en el idioma de cada aplicación -------------------

def marca_kotlin():
    color = lambda c: f"Color(0xFF{c[1:]})"
    esquema = lambda tema, crea: f"    val {tema} = {crea}(\n" + "".join(
        f"        {papel} = {color(c)},\n" for papel, c in COLORES[tema].items()) + "    )\n"
    return f"""package org.nsh07.pomodoro.foco

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Los colores de Antivagos. Generado por foco/marca/generar.py a partir de colores.json: no lo edites a mano. */
object Marca {{
""" + "".join(f"    val {n.upper()} = {color(c)}\n" for n, c in COLORES["marca"].items()) + f"""
{esquema("claro", "lightColorScheme")}
{esquema("oscuro", "darkColorScheme")}}}
"""


def marca_python():
    acento = {tema == "oscuro": {"accent_bg_color": c["primary"], "accent_fg_color": c["onPrimary"],
                                 "accent_color": c["primary"]} for tema, c in COLORES.items() if tema != "marca"}
    caras = "".join(f"    {cara!r}: [\n" + "".join(f"        {capa!r},\n" for capa in capas(f"cara-{cara}")) + "    ],\n"
                    for cara in CARAS)
    return f"""# Generado por foco/marca/generar.py a partir de colores.json y las caras: no lo edites a mano.

MARCA = {COLORES["marca"]!r}
ACENTO = {{  # con el tema oscuro o no
""" + "".join(f"    {oscuro}: {c!r},\n" for oscuro, c in acento.items()) + f"""}}
CARAS = {{  # sobre 100 x 100, de atrás adelante: (órdenes, relleno, borde, grosor)
{caras}}}
"""


# --- Qué va en cada sitio -------------------------------------------------------

def ficheros():
    comun = "shared/src/commonMain/composeResources/drawable/"
    android = "androidApp/src/main/"
    hicolor = "foco/pc/iconos/hicolor/"
    # En el icono adaptable solo se ve seguro un círculo de 66 de los 108.
    adaptable, pequeño = centrada(108, 32 * (Y1 - Y0) / RADIO), centrada(24, 22)
    salida = {
        comun + "ic_launcher_foreground.xml": vector(108, 108, adaptable, en_color(FIGURA)),
        comun + "ic_launcher_monochrome.xml": vector(108, 108, adaptable, de_un_color("#000000")),
        # Conservan el nombre que les dio Tomato para no cambiar el código que los usa.
        comun + "tomato_logo_notification.xml": vector(24, 24, pequeño, de_un_color("#000000")),
        android + "res/drawable/tomato_logo_quick_tile.xml": vector(24, 24, pequeño, de_un_color("#e3e3e3")),
        android + "res/values/ic_launcher_background.xml": color_fondo(),
        android + "ic_launcher-playstore.png": icono(512, lleno=True),
        hicolor + "scalable/apps/app.foco.Pomodoro.svg": (AQUI / "antivagos.svg").read_text("utf-8"),
        hicolor + "symbolic/apps/app.foco.Pomodoro-symbolic.svg": simbolico(),
        # La versión de escritorio de Tomato: no se publica, pero se compila.
        "shared/src/jvmMain/composeResources/drawable/logo.png": icono(512),
        "desktopApp/src/main/logo.ico": ico([16, 24, 32, 48, 64, 128, 256]),
        "desktopApp/src/main/logo.icns": icns([(b"ic07", 128), (b"ic08", 256), (b"ic09", 512)]),
    }
    salida["shared/src/commonMain/kotlin/org/nsh07/pomodoro/foco/Marca.kt"] = marca_kotlin()
    salida["foco/pc/respaldo/marca.py"] = marca_python()
    for cara in CARAS:
        salida[comun + f"foco_cara_{cara}.xml"] = vector(100, 100, (1, 0, 0), en_color(capas(f"cara-{cara}")))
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
    """La figura en un color y el icono a 16, 48 y 512 px, sobre claro y sobre oscuro."""
    lados, ancho, alto = (16, 48, 512), 1240, 1120
    lienzo = bytearray()
    for y in range(alto):
        lienzo += bytes((250, 250, 250, 255) if y < alto // 2 else (30, 30, 30, 255)) * ancho
    for mitad, tinta in enumerate(("#2e3436", "#ffffff")):
        x = 16
        for lado in lados:
            # Los huecos se pintan del color de detrás.
            detras = "#fafafa" if mitad == 0 else "#1e1e1e"
            sitio = centrada(lado, lado * 15 / 16)
            solo = pintar(lado, [(tinta if color != COLOR_FONDO else detras, cobertura(t, lado, *sitio))
                                 for color, t in TINTAS])
            k = lado / 100
            entero = pintar(lado, [(COLOR_FONDO, cobertura(contornos(FONDO[0]), lado, k, 0, 0))] + [
                (color, cobertura(t, lado, k, 0, 0)) for color, t in TINTAS])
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
