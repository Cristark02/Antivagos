"""Ventana con el QR de Foco. La abre «foco qr» o «foco emparejar»: no se usa sola."""
import sys

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Adw, Gdk, Gio, GLib, Gtk

NOMBRE = "app.foco.Pomodoro"
RUTA = "/app/foco/Pomodoro"
LADO = 380  # como lado en qr.go

TEXTOS = {
    "sync": ("Pasar al móvil", "Escanéalo con la cámara del móvil. Se renueva solo cada segundo."),
    "pair": ("Emparejar el móvil", "Escanéalo con la cámara del móvil. Lleva tu código: no lo compartas."),
}


def pedir_qr(bus, tipo):
    """La imagen del QR de ahora, o el motivo por el que no lo hay."""
    try:
        respuesta = bus.call_sync(
            NOMBRE, RUTA, NOMBRE, "QR", GLib.Variant("(s)", (tipo,)), GLib.VariantType("(ay)"),
            Gio.DBusCallFlags.NO_AUTO_START, 900, None)
        return Gdk.Texture.new_from_bytes(respuesta.get_child_value(0).get_data_as_bytes()), ""
    except GLib.Error as error:
        if error.matches(Gio.dbus_error_quark(), Gio.DBusError.FAILED):
            return None, error.message.split(": ", 1)[-1]  # sin el nombre del error de D-Bus
        return None, "Foco no está en marcha.\nPrueba con: systemctl --user restart foco"


def abrir(app, tipo):
    if app.get_active_window():
        app.get_active_window().present()
        return
    titulo, texto = TEXTOS[tipo]
    imagen = Gtk.Picture(can_shrink=False, halign=Gtk.Align.CENTER, valign=Gtk.Align.CENTER)
    imagen.set_size_request(LADO, LADO)
    imagen.update_property([Gtk.AccessibleProperty.LABEL], ["Código QR"])
    fallo = Gtk.Label(wrap=True, justify=Gtk.Justification.CENTER, max_width_chars=40)
    fallo.set_size_request(LADO, LADO)
    pila = Gtk.Stack()
    pila.add_named(imagen, "imagen")
    pila.add_named(fallo, "fallo")
    if tipo == "pair":  # para escribirlo a mano, si el móvil ha encontrado el ordenador
        try:
            with open(GLib.get_user_config_dir() + "/foco/codigo", encoding="utf-8") as fichero:
                texto += "\n\nO escribe este código en el móvil:\n" + fichero.read().strip()
        except OSError:
            pass  # ya lo dice el QR
    pie = Gtk.Label(label=texto, selectable=tipo == "pair", wrap=True, justify=Gtk.Justification.CENTER, max_width_chars=40)

    caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12,
                   margin_start=24, margin_end=24, margin_bottom=24)
    caja.append(pila)
    caja.append(pie)
    todo = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
    todo.append(Adw.HeaderBar())
    todo.append(caja)
    win = Adw.ApplicationWindow(application=app, title=titulo, resizable=False, content=todo)

    bus = Gio.bus_get_sync(Gio.BusType.SESSION)

    def renovar():
        textura, motivo = pedir_qr(bus, tipo)
        imagen.set_paintable(textura)
        fallo.set_label(motivo)
        pila.set_visible_child_name("imagen" if textura else "fallo")
        return GLib.SOURCE_CONTINUE

    renovar()
    GLib.timeout_add(1000, renovar)
    win.present()


def main():
    tipo = sys.argv[1]
    Gtk.Window.set_default_icon_name(NOMBRE)
    # Un id por tipo: repetir la orden trae la ventana que ya hay
    app = Adw.Application(application_id="app.foco.QR." + tipo)
    app.connect("activate", abrir, tipo)
    return app.run([])


sys.exit(main())
