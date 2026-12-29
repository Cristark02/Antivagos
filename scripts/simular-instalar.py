#!/usr/bin/env python3
"""Abre la ventana de Linux como si faltara Focus Timer. No instala, cambia ni envía nada.

Uso: scripts/simular-instalar.py [bien|sin-internet|sin-flatpak|sin-sitio|falla]
Todo va en una casa temporal y un bus privado, con un flatpak de mentira.
"""
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

PC = pathlib.Path(__file__).resolve().parent.parent / "foco/pc"
BUS = """<busconfig><type>session</type><listen>unix:tmpdir=/tmp</listen><auth>EXTERNAL</auth>
<policy context="default"><allow send_destination="*" eavesdrop="true"/><allow eavesdrop="true"/><allow own="*"/></policy></busconfig>"""
XML = """<node><interface name="app.foco.Pomodoro">
<method name="Estado"><arg type="a{sv}" direction="out"/></method><method name="Buscar"/>
</interface></node>"""
MODOS = ("bien", "sin-internet", "sin-flatpak", "sin-sitio", "falla")


def fuera(modo):
    with tempfile.TemporaryDirectory(prefix="foco") as casa:
        pathlib.Path(casa, "bus.conf").write_text(BUS)
        pathlib.Path(casa, "bin").mkdir()
        if modo != "sin-flatpak":
            shutil.copy(PC / "respaldo/testdata/flatpak-falso.sh", casa + "/bin/flatpak")
        for orden in ("sleep", "mkdir"):  # solo lo que usa el falso: el flatpak de verdad no está en el PATH
            os.symlink(shutil.which(orden), f"{casa}/bin/{orden}")
        entorno = {k: v for k, v in os.environ.items() if k in ("LANG", "DISPLAY", "XAUTHORITY", "GDK_BACKEND", "BROADWAY_DISPLAY")}
        sesion = os.environ.get("XDG_RUNTIME_DIR", "")
        if os.environ.get("WAYLAND_DISPLAY"):
            entorno["WAYLAND_DISPLAY"] = os.path.join(sesion, os.environ["WAYLAND_DISPLAY"])
        entorno.update(HOME=casa, XDG_DATA_HOME=casa + "/datos", XDG_CONFIG_HOME=casa + "/ajustes", XDG_RUNTIME_DIR=casa,
                       XDG_DATA_DIRS="/usr/share", FLATPAK_SYSTEM_DIR=casa + "/sistema", PATH=casa + "/bin",
                       GSETTINGS_BACKEND="memory", GTK_A11Y="none", FALSO=modo, FALSO_PAUSA="0.5")
        return subprocess.run([shutil.which("dbus-run-session"), f"--dbus-daemon={shutil.which('dbus-daemon')}",
                               f"--config-file={casa}/bus.conf", "--", "/usr/bin/python3", __file__, "--dentro"],
                              env=entorno).returncode


def dentro():
    programa = "".join((PC / "respaldo" / f"{trozo}.py").read_text(encoding="utf-8")
                       for trozo in ("ventana", "textos", "marca", "principal"))
    v = {"__name__": "foco"}
    exec(compile(programa, "ventana", "exec"), v)
    Gio, GLib = v["Gio"], v["GLib"]
    version = re.search(r'version *= "(.+?)"', (PC / "main.go").read_text(encoding="utf-8"))[1]
    estado = {"modo": "focus", "estado": "stopped", "transcurrido_ms": 0, "duracion_ms": 0, "bloqueo": "no", "bloqueo_motivo": "",
              "movil": "nunca", "movil_hace_s": 0, "focus_timer": False, "red": True, "avisar": True, "version": version}

    def atender(_bus, _de, _ruta, _interfaz, metodo, _args, llamada):
        if metodo != "Estado":
            llamada.return_value(None)
            return
        tipos = {str: "s", bool: "b", int: "x"}
        datos = {k: GLib.Variant(tipos[type(x)], x) for k, x in estado.items()}
        datos["servicios"] = GLib.Variant("a(sb)", [(s, True) for s in v["SERVICIOS"]])
        llamada.return_value(GLib.Variant("(a{sv})", (datos,)))

    bus = Gio.bus_get_sync(Gio.BusType.SESSION)
    bus.register_object(v["RUTA"], Gio.DBusNodeInfo.new_for_xml(XML).interfaces[0], atender, None, None)
    Gio.bus_own_name_on_connection(bus, v["NOMBRE"], 0, None, None)
    v["pedir_qr"] = lambda *_: (None, "Es una simulación: aquí no hay QR.")
    sys.argv = ["foco", "ventana"]
    return v["main"]()


if __name__ == "__main__":
    if sys.argv[1:] == ["--dentro"]:
        sys.exit(dentro())
    if len(sys.argv) > 2 or sys.argv[1:] and sys.argv[1] not in MODOS:
        sys.exit(__doc__)
    sys.exit(fuera(sys.argv[1] if len(sys.argv) == 2 else "bien"))
