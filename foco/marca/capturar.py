#!/usr/bin/env python3
"""Capturas de la ventana de Foco, con datos inventados y sin tocar la sesión.

Uso: foco/marca/capturar.py CARPETA. Necesita GTK 4, libadwaita, dbus-run-session y gtk4-broadwayd.
Todo va en una casa temporal, un bus privado y una pantalla que no se ve.
"""
import ctypes
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor

AQUI = pathlib.Path(__file__).resolve().parent
PC = AQUI.parent / "pc"
CODIGO = "ABCD-EFGH-JKMN-2345"  # falso
BUS = """<busconfig><type>session</type><listen>unix:tmpdir=/tmp</listen><auth>EXTERNAL</auth>
<policy context="default"><allow send_destination="*" eavesdrop="true"/><allow eavesdrop="true"/><allow own="*"/></policy></busconfig>"""


def fuera(carpeta):
    """Todas, repartidas en tres pantallas a la vez."""
    with ThreadPoolExecutor(3) as grupos:
        return max(grupos.map(lambda n: grupo(carpeta, n), range(3)))


def grupo(carpeta, n):
    pantalla_n = f":{97 + n}"
    with tempfile.TemporaryDirectory() as casa:
        os.makedirs(casa + "/.config/foco")
        pathlib.Path(casa, ".config/foco/codigo").write_text(CODIGO)
        pathlib.Path(casa, "bus.conf").write_text(BUS)
        entorno = {"HOME": casa, "XDG_RUNTIME_DIR": casa, "PATH": "/usr/bin:/bin", "LANG": os.environ.get("LANG", "C.UTF-8"),
                   "GDK_BACKEND": "broadway", "BROADWAY_DISPLAY": pantalla_n, "GSETTINGS_BACKEND": "memory", "GTK_A11Y": "none",
                   "FOTOGRAMAS": os.environ.get("FOTOGRAMAS", "")}
        pantalla = subprocess.Popen(["gtk4-broadwayd", "--address=127.0.0.1", pantalla_n], env=entorno,
                                    stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        try:
            time.sleep(1)
            return subprocess.run(["dbus-run-session", "--config-file=" + casa + "/bus.conf", "--",
                                   "/usr/bin/python3", __file__, "--dentro", carpeta, str(n)], env=entorno).returncode
        finally:
            pantalla.terminate()
            pantalla.wait()


BASE = {"modo": "focus", "estado": "running", "transcurrido_ms": 396_000, "duracion_ms": 1_500_000, "bloqueo": "si",
        "bloqueo_motivo": "", "movil": "conectado", "movil_hace_s": 2, "focus_timer": True, "red": True,
        "avisar": True, "version": "2.0.1", "ciclo": 2, "ciclos": 4}
PARADO = {"estado": "stopped", "transcurrido_ms": 0, "duracion_ms": 0, "bloqueo": "no", "ciclo": 0, "ciclos": 0}
LISTO = {**PARADO, "hechas": 1, "etapas": 4, "proxima_ms": 1_500_000}
FALLOS = {"bloqueo": "fallo", "bloqueo_motivo": "El servicio de bloqueo no está en marcha.", "movil": "no_contesta", "focus_timer": False, "ciclo": 0, "ciclos": 0}
ACABADO = {"modo": "short_break", "estado": "paused", "transcurrido_ms": 300_000, "duracion_ms": 300_000, "bloqueo": "no"}
# nombre: estado, ancho, alto, oscuro, qué se abre
CAPTURAS = {
    "foco": ({}, 440, 768, False, None),
    "foco-oscuro": ({}, 440, 768, True, None),
    "foco-estrecha": ({}, 340, 700, False, None),
    "ajustes": ({}, 440, 1080, False, "ajustes"),
    "ajustes-abajo": ({}, 440, 700, False, "abajo"),
    "ajustes-oscuro": ({}, 440, 1080, True, "ajustes"),
    "ajustes-estrecha": ({**PARADO, "focus_timer": False}, 340, 1180, False, "ajustes"),
    "pausa": ({"estado": "paused"}, 440, 768, False, None),
    "descanso-acabado": (ACABADO, 440, 768, False, None),
    "listo": (LISTO, 440, 768, False, None),
    "parado": ({**PARADO, "movil": "nunca", "focus_timer": False}, 440, 768, False, None),
    "sin-focus-timer": ({**PARADO, "focus_timer": False}, 340, 800, True, "sin instalar"),
    "por-activar": ({**PARADO, "bloqueo": "por_activar", "movil": "nunca", "focus_timer": False}, 340, 820, False, None),
    "fallos-estrecha": (FALLOS, 340, 820, False, None),
    "fallos-oscuro": ({**FALLOS, "red": False}, 340, 820, True, None),
    "sin-foco": (None, 440, 780, False, None),
    "emparejar": ({}, 440, 780, False, "pair"),
    "emparejar-codigo": ({}, 440, 780, True, "codigo"),
    "qr-sin-cambios": (PARADO, 440, 780, False, "sync"),
    "acerca": ({}, 440, 780, False, "acerca"),
    # La guía: pantalla y momento de su dibujo
    "guia-1": ({}, 440, 768, False, "guia 0 1"),
    "guia-2": ({"movil": "nunca"}, 440, 768, False, "guia 1 1"),
    "guia-2-emparejado": ({}, 440, 768, True, "guia 1 1"),
    "guia-3": ({}, 440, 768, True, "guia 2 1"),
    "guia-4": ({}, 440, 768, False, "guia 3 1"),
    "guia-4-estrecha": ({**PARADO, "bloqueo": "por_activar"}, 340, 560, True, "guia 3 1"),
}
FOTOGRAMAS = {  # con FOTOGRAMAS=1 en el entorno: para revisar las animaciones, no se guardan en el repositorio
    f"guia-{n + 1}-{int(t * 100):03}": ({}, 400, 560, n % 2 == 1, f"guia {n} {t}") for n in range(4) for t in (0, 0.3, 0.45, 0.6, 0.75, 1)
}
XML = """<node><interface name="app.foco.Pomodoro">
<method name="Estado"><arg type="a{sv}" direction="out"/></method><method name="Buscar"/>
</interface></node>"""


def dentro(carpeta, n):
    v = {"__name__": "foco"}
    for trozo in ("ventana", "textos", "marca", "principal"):
        exec(compile((PC / "respaldo" / (trozo + ".py")).read_text(), trozo, "exec"), v)
    Gio, GLib, Gtk, Adw, Gdk = (v[n] for n in ("Gio", "GLib", "Gtk", "Adw", "Gdk"))
    P = ctypes.c_void_p
    gtk = ctypes.CDLL("libgtk-4.so.1")
    for funcion in ("gtk_snapshot_to_node", "gsk_cairo_renderer_new", "gsk_renderer_render_texture"):
        getattr(gtk, funcion).restype = P
    actual = {}
    qr = GLib.Bytes.new((AQUI / "qr-falso.png").read_bytes())  # empareja con CODIGO

    def atender(_bus, _de, _ruta, _interfaz, metodo, args, llamada):
        if metodo == "Buscar":
            llamada.return_value(None)
        elif actual["e"] is None:
            llamada.return_dbus_error("org.freedesktop.DBus.Error.ServiceUnknown", "no está")
        else:
            e = {**BASE, **actual["e"]}
            tipos = {str: "s", bool: "b", int: "x"}
            datos = {k: GLib.Variant(tipos[type(x)], x) for k, x in e.items()}
            datos["servicios"] = GLib.Variant("a(sb)", [(s, s not in ("discord", "youtube")) for s in v["SERVICIOS"]])
            llamada.return_value(GLib.Variant("(a{sv})", (datos,)))

    bus = Gio.bus_get_sync(Gio.BusType.SESSION)
    bus.register_object(v["RUTA"], Gio.DBusNodeInfo.new_for_xml(XML).interfaces[0], atender, None, None)
    Gio.bus_own_name_on_connection(bus, v["NOMBRE"], 0, None, None)

    def pasa(segundos):
        fin = time.time() + segundos
        while time.time() < fin:
            GLib.MainContext.default().iteration(False)
            time.sleep(0.005)

    def guardar(ventana, nombre):
        ancho, alto = ventana.get_width(), ventana.get_height()
        foto = Gtk.Snapshot()
        papel = Gtk.WidgetPaintable.new(ventana)
        for _ in range(20):  # recién cambiada puede no haber nada pintado aún
            ventana.queue_draw()
            pasa(0.1)
        papel.snapshot(foto, ancho, alto)
        # A mano: PyGObject 3.42 no sabe manejar los nodos de GSK
        nodo = gtk.gtk_snapshot_to_node(P(int(re.search(r"GtkSnapshot at (0x[0-9a-f]+)", repr(foto))[1], 16)))
        pintor = P(gtk.gsk_cairo_renderer_new())
        gtk.gsk_renderer_realize(pintor, None, None)
        textura = gtk.gsk_renderer_render_texture(pintor, P(nodo), None)
        gtk.gdk_texture_save_to_png(P(textura), f"{carpeta}/{nombre}.png".encode())
        gtk.gsk_renderer_unrealize(pintor)
        print(nombre, ancho, alto)

    def descendientes(w):
        yield w
        hijo = w.get_first_child()
        while hijo:
            yield from descendientes(hijo)
            hijo = hijo.get_next_sibling()

    def todas(app):
        # Sin bus: la ventana espera la respuesta y aquí la daría el mismo hilo
        def pedir(_bus, tipo):
            if tipo == "sync":
                return None, "Aún no hay nada que enviar: empieza, pausa o para en Focus Timer."
            return Gdk.Texture.new_from_bytes(qr), ""
        v["pedir_qr"] = pedir
        Gtk.IconTheme.get_for_display(Gdk.Display.get_default()).add_search_path(str(PC / "iconos"))
        for nombre, (estado, ancho, alto, oscuro, que) in list((FOTOGRAMAS if os.environ.get("FOTOGRAMAS") else CAPTURAS).items())[n::3]:
            actual["e"] = estado
            Adw.StyleManager.get_default().set_color_scheme(Adw.ColorScheme.FORCE_DARK if oscuro else Adw.ColorScheme.FORCE_LIGHT)
            v["lanzador_focus_timer"] = lambda: None if que == "sin instalar" else True
            ventana = v["Principal"](app)
            ventana.set_default_size(ancho, alto)
            ventana.present()
            pasa(1)
            objetivo = ventana
            if que == "acerca":
                ventana.acerca()
                objetivo = next(w for w in Gtk.Window.list_toplevels() if isinstance(w, Adw.AboutWindow))
            elif que and que.startswith("guia"):
                hoja, momento = que.split()[1:]
                Gtk.Settings.get_default().props.gtk_enable_animations = False  # quieta
                ventana.ver_guia()
                pasa(0.5)
                ventana.guia.ir(int(hoja)) if int(hoja) else None
                pasa(0.5)
                dibujo = ventana.guia.hojas[int(hoja)].dibujo
                dibujo.t = float(momento)
                dibujo.queue_draw()
            elif que in ("ajustes", "abajo"):
                ventana.paginas.set_visible_child_name("ajustes")
                pasa(0.5)
                if que == "abajo":
                    zona = next(w for w in descendientes(ventana.paginas.get_visible_child())
                                if isinstance(w, Gtk.ScrolledWindow))
                    hasta = zona.get_vadjustment()
                    pasa(1)  # hasta que la página tiene tamaño
                    hasta.set_value(hasta.get_upper())
            elif que and que != "sin instalar":
                v["abrir_qr"](app, "pair" if que == "codigo" else que, ventana)
                objetivo = next(iter(v["abiertas"].values()))
                if que == "codigo":
                    pasa(0.3)
                    next(w for w in descendientes(objetivo) if isinstance(w, Gtk.Button) and w.get_label() == "Mostrar el código").emit("clicked")
                    pasa(1)
            pasa(1)
            guardar(objetivo, nombre)
            if objetivo is not ventana:
                objetivo.close()
            ventana.close()
            pasa(0.3)
        app.quit()

    def sin_colgarse(app):
        try:
            todas(app)
        except BaseException:
            import traceback
            traceback.print_exc()
            os._exit(1)

    app = Adw.Application(application_id=v["ID_VENTANA"])
    app.connect("activate", lambda a: (a.hold(), GLib.idle_add(sin_colgarse, a)))
    return app.run([])


if __name__ == "__main__":
    if len(sys.argv) == 4 and sys.argv[1] == "--dentro":
        sys.exit(dentro(sys.argv[2], int(sys.argv[3])))
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    os.makedirs(sys.argv[1], exist_ok=True)
    sys.exit(fuera(os.path.abspath(sys.argv[1])))
