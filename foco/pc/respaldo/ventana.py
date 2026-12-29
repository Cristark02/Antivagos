"""Los QR de Antivagos. Sigue en textos.py y principal.py: los tres son un solo programa."""
import math
import sys

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Adw, Gdk, Gio, GLib, Gtk, Pango

NOMBRE = "app.foco.Pomodoro"
RUTA = "/app/foco/Pomodoro"
ID_VENTANA = "app.foco.Ventana"  # el de su .desktop; NOMBRE ya es de foco en el bus
LADO = 380  # como lado en qr.go

TEXTOS = {
    "sync": ("Pasar al móvil", "Escanéalo con la cámara del móvil. Se renueva solo cada segundo."),
    "pair": ("Emparejar el móvil", "Escanéalo con la cámara del móvil. Lleva tu código: no lo compartas."),
}

Gtk.Window.set_default_icon_name(NOMBRE)
abiertas = {}  # la ventana de cada tipo de QR


def motivo(error):
    """Lo que dice un fallo de D-Bus, sin el nombre del error."""
    if error.matches(Gio.dbus_error_quark(), Gio.DBusError.FAILED):
        return error.message.split(": ", 1)[-1]
    return "Antivagos no está en marcha. Ábrelo desde el menú de aplicaciones para arrancarlo."


def pedir_qr(bus, tipo):
    """La imagen del QR de ahora, o el motivo por el que no lo hay."""
    try:
        respuesta = bus.call_sync(
            NOMBRE, RUTA, NOMBRE, "QR", GLib.Variant("(s)", (tipo,)), GLib.VariantType("(ay)"),
            Gio.DBusCallFlags.NO_AUTO_START, 900, None)
        return Gdk.Texture.new_from_bytes(respuesta.get_child_value(0).get_data_as_bytes()), ""
    except GLib.Error as error:
        return None, motivo(error)


def codigo_oculto():
    """El código para escribirlo a mano, tapado hasta que se pida."""
    pila = Gtk.Stack(hhomogeneous=False)
    boton = Gtk.Button(label="Mostrar el código", halign=Gtk.Align.CENTER)
    pila.add_named(boton, "boton")

    def mostrar(_):
        try:
            with open(GLib.get_user_config_dir() + "/foco/codigo", encoding="utf-8") as fichero:
                codigo = Gtk.Label(label=fichero.read().strip(), selectable=True, css_classes=["title-3", "monospace"])
        except OSError:
            codigo = Gtk.Label(label="No se puede leer el código. Vuelve a instalar Antivagos.", wrap=True)
        pila.add_named(codigo, "codigo")
        pila.set_visible_child_name("codigo")

    boton.connect("clicked", mostrar)
    return pila


def abrir_qr(app, tipo, padre=None):
    if tipo in abiertas:
        abiertas[tipo].present()
        return
    titulo, texto = TEXTOS[tipo]
    imagen = Gtk.Picture(can_shrink=False, halign=Gtk.Align.CENTER, valign=Gtk.Align.CENTER)
    imagen.set_size_request(LADO, LADO)
    imagen.update_property([Gtk.AccessibleProperty.LABEL], ["Código QR"])
    fallo = Gtk.Label(wrap=True, justify=Gtk.Justification.CENTER, max_width_chars=36)
    fallo.set_size_request(LADO, LADO)
    pila = Gtk.Stack()
    pila.add_named(imagen, "imagen")
    pila.add_named(fallo, "fallo")
    caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_start=24, margin_end=24, margin_bottom=24)
    caja.append(pila)
    pie = Gtk.Label(label=texto, wrap=True, justify=Gtk.Justification.CENTER, max_width_chars=40)
    caja.append(pie)
    otro = lambda _: (win.close(), abrir_qr(app, "pair", padre))
    caja.append(codigo_oculto() if tipo == "pair" else sin_emparejar(otro))
    todo = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
    todo.append(Adw.HeaderBar())
    todo.append(caja)
    win = Adw.ApplicationWindow(application=app, title=titulo, resizable=False, content=todo, transient_for=padre)
    bus = Gio.bus_get_sync(Gio.BusType.SESSION)

    def renovar():
        textura, por_que = pedir_qr(bus, tipo)
        imagen.set_paintable(textura)
        fallo.set_label(por_que)
        pie.set_opacity(1 if textura else 0)  # sin QR no hay nada que escanear
        pila.set_visible_child_name("imagen" if textura else "fallo")
        return GLib.SOURCE_CONTINUE

    renovar()
    reloj = GLib.timeout_add(1000, renovar)
    win.connect("close-request", lambda _: GLib.source_remove(reloj) and abiertas.pop(tipo) and False)
    abiertas[tipo] = win
    win.present()
