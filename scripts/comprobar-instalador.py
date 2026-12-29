"""Mira lo que va a llevar el instalador de Windows: comprobar-instalador.py CARPETA

Falla si falta algo, o si se ha colado una ruta de este equipo, un código de
emparejar o datos del usuario. Mira también dentro de los .jar.
"""
import os
import re
import sys
import zipfile
from pathlib import Path

IMPRESCINDIBLE = [
    "Antivagos.exe", "antivagos-servicio.exe", "blocklist.json", "LICENSE.txt", "CREDITS.md",
    "app/Antivagos.cfg", "runtime/bin/server/jvm.dll",
]
DATOS = {"foco.properties", "sesion.properties", "app_database", "local.properties"}
CODIGO = re.compile(rb"(?<![A-Z2-7-])[A-Z2-7]{4}(?:-[A-Z2-7]{4}){3}(?![A-Z2-7-])")


def rutas_de_aqui():
    for ruta in (Path.home(), Path(__file__).resolve().parent.parent):
        for forma in (str(ruta), ruta.as_posix(), str(ruta).replace("\\", "\\\\")):
            yield forma.lower().encode("utf-8")
            yield forma.lower().encode("utf-16-le")


def contenidos(carpeta):
    for ruta in sorted(p for p in carpeta.rglob("*") if p.is_file()):
        nombre = ruta.relative_to(carpeta).as_posix()
        yield nombre, ruta.read_bytes()
        if zipfile.is_zipfile(ruta):
            with zipfile.ZipFile(ruta) as z:
                for dentro in z.namelist():
                    yield f"{nombre}!{dentro}", z.read(dentro)


def problemas(carpeta):
    for nombre in IMPRESCINDIBLE:
        if not (carpeta / nombre).is_file():
            yield f"falta {nombre}"
    rutas = set(rutas_de_aqui())
    for nombre, datos in contenidos(carpeta):
        if os.path.basename(nombre) in DATOS:
            yield f"{nombre}: son datos del usuario"
        if CODIGO.search(datos):
            yield f"{nombre}: parece llevar un código de emparejar"  # sin enseñarlo
        bajo = datos.lower()
        if any(r in bajo for r in rutas):
            yield f"{nombre}: lleva una ruta de este equipo"


if __name__ == "__main__":
    mal = list(problemas(Path(sys.argv[1])))
    print("\n".join(mal[:40]))
    sys.exit(1 if mal else 0)
