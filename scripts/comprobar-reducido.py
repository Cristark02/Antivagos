#!/usr/bin/env python3
"""Comprueba que R8 no ha quitado del APK reducido lo que se crea por su nombre.

Uso: comprobar-reducido.py DEXDUMP APK MANIFIESTO

Android y las bibliotecas crean estas clases por reflexión. Si a una le falta el constructor,
la app compila y se cierra al usarla: le pasó a la base de datos de WorkManager.
"""
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
VACIO = "()V"
TRABAJO = "(Landroid/content/Context;Landroidx/work/WorkerParameters;)V"
# De quién heredan las clases que se crean por reflexión, y con qué constructor.
BASES = {
    "androidx.room.RoomDatabase": VACIO,
    "androidx.room3.RoomDatabase": VACIO,
    "androidx.work.ListenableWorker": TRABAJO,
    "androidx.glance.appwidget.action.ActionCallback": VACIO,
    "androidx.startup.Initializer": VACIO,
}
# Las que tienen que estar: si no salen, es que la comprobación ya no mira nada.
FIJAS = {
    "androidx.work.impl.WorkDatabase_Impl": VACIO,
    "org.nsh07.pomodoro.data.AppDatabase_Impl": VACIO,
    "androidx.work.OverwritingInputMerger": VACIO,
    "androidx.glance.session.SessionWorker": TRABAJO,
    "org.nsh07.pomodoro.widget.StartServiceAction": VACIO,
}

# La declara una biblioteca de Compose que no trae la clase: tampoco está en la versión de pruebas.
AJENAS = {"org.jetbrains.androidx.compose.ui.tooling.PreviewActivity"}


def leer_dex(dexdump, apk):
    """{clase: (padres, abstracta, constructores que no son privados)}"""
    clases = {}
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(apk) as z:
        dex = [z.extract(n, tmp) for n in z.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
        for fichero in dex:
            p = subprocess.Popen([dexdump, fichero], stdout=subprocess.PIPE, text=True, errors="replace")
            nombre = metodo = tipo = None
            for linea in p.stdout:
                campo, _, valor = linea.strip().partition(":")
                campo, valor = campo.strip(), valor.strip()
                if campo == "Class descriptor":
                    nombre = valor.strip("'")[1:-1].replace("/", ".")
                    clases[nombre] = [set(), False, set()]
                elif campo == "Access flags":
                    clases[nombre][1] = "ABSTRACT" in valor
                elif campo == "Superclass" or (campo.startswith("#") and re.fullmatch(r"'L[^']*;'", valor)):
                    clases[nombre][0].add(valor.strip("'")[1:-1].replace("/", "."))
                elif campo == "name":
                    metodo = valor.strip("'")
                elif campo == "type":
                    tipo = valor.strip("'")
                elif campo == "access" and metodo == "<init>" and "PRIVATE" not in valor:
                    clases[nombre][2].add(tipo)
            if p.wait() != 0:
                sys.exit(f"dexdump no puede leer {apk}")
    return clases


def hereda(clases, nombre, base):
    return any(p == base or hereda(clases, p, base) for p in clases.get(nombre, [()])[0])


def del_manifiesto(fichero):
    app = ET.parse(fichero).getroot().find("application")
    yield app.get(ANDROID + "name")
    for c in app:
        if c.tag in ("activity", "service", "receiver", "provider"):
            yield c.get(ANDROID + "name")
        for m in c.findall("meta-data"):
            if m.get(ANDROID + "value") == "androidx.startup":
                yield m.get(ANDROID + "name")


def main():
    dexdump, apk, manifiesto = sys.argv[1:]
    clases = leer_dex(dexdump, apk)
    pedidas = [*FIJAS.items(), *((n, VACIO) for n in del_manifiesto(manifiesto) if n not in AJENAS)]
    for nombre, (_, abstracta, _) in clases.items():
        if not abstracta:
            pedidas += [(nombre, c) for base, c in BASES.items() if hereda(clases, nombre, base)]
    fallos = []
    for nombre, constructor in sorted(set(pedidas)):
        if nombre not in clases:
            fallos.append(f"falta la clase {nombre}")
        elif constructor not in clases[nombre][2]:
            fallos.append(f"falta el constructor {constructor} de {nombre}")
    if fallos:
        print("El código reducido se cerraría al usar esto (androidApp/proguard-rules-foss.pro):")
        print("\n".join(fallos))
        return 1
    print(f"{len(set(pedidas))} clases bien")
    return 0


if __name__ == "__main__":
    sys.exit(main())
