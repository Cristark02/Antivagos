# Va detrás de ventana.py, textos.py y principal.py: lo lanza ventana_test.go.
import os
import time
import traceback

XML = """<node><interface name="app.foco.Pomodoro">
<method name="Estado"><arg type="a{sv}" direction="out"/></method><method name="Buscar"/>
<method name="Temporizador"><arg type="s" direction="in"/></method>
</interface></node>"""
actual = {}
pedidas = []
fallar = []


def atender(_bus, _de, _ruta, _interfaz, metodo, args, llamada):
    if metodo == "Temporizador":
        pedidas.append(args.unpack()[0])
        if fallar:
            llamada.return_dbus_error("org.freedesktop.DBus.Error.Failed", "Focus Timer no arranca")
            return
    if metodo != "Estado":
        llamada.return_value(None)
        return
    tipos = {str: "s", bool: "b", int: "x"}
    datos = {k: GLib.Variant(tipos[type(x)], x) for k, x in actual.items()}
    datos["servicios"] = GLib.Variant("a(sb)", [("tiktok", True)])
    llamada.return_value(GLib.Variant("(a{sv})", (datos,)))


def pasa(segundos):
    fin = time.time() + segundos
    while time.time() < fin:
        GLib.MainContext.default().iteration(False)
        time.sleep(0.002)


def boton_con(w, texto):
    if isinstance(w, Gtk.Button) and w.get_label() == texto:
        return w
    hijo = w.get_first_child()
    while hijo:
        if hay := boton_con(hijo, texto):
            return hay
        hijo = hijo.get_next_sibling()
    return None


def comprobar(app):
    globals()["lanzador_focus_timer"] = lambda: True
    v = Principal(app)
    v.present()

    def estado(**cambios):
        actual.clear()
        actual.update(modo="focus", estado="running", transcurrido_ms=60_000, duracion_ms=1_500_000, bloqueo="si",
                      bloqueo_motivo="", movil="conectado", movil_hace_s=2, focus_timer=True, red=True, avisar=True,
                      version="1", ciclo=1, ciclos=4)
        actual.update(cambios)
        v.renovar()
        pasa(0.2)

    def pulsar(boton):
        pedidas.clear()
        boton.emit("clicked")
        pasa(0.2)
        return list(pedidas)

    # (estado, encendidos, lo que pide el botón principal)
    for cambios, encendidos, accion in (
            ({"estado": "stopped"}, [True, False, False], "empezar"),
            ({}, [True, True, True], "pausar"),
            ({"estado": "paused"}, [True, True, True], "seguir")):
        estado(**cambios)
        botones_ = [v.principal, v.saltar, v.parar]
        assert [b.get_sensitive() for b in botones_] == encendidos, cambios
        assert pulsar(v.principal) == [accion], (cambios, pedidas)
        if encendidos[1]:
            assert pulsar(v.saltar) == ["saltar"]
            assert pulsar(v.parar) == ["parar"]

    # Espacio, sin nada enfocado que lo use: lo mismo que el botón, y solo en su pestaña
    espacio = v.atajo_espacio
    assert espacio.get_trigger().to_string() == "space"
    pedidas.clear()
    espacio.get_action().activate(0, v, None)
    pasa(0.2)
    assert pedidas == ["seguir"], pedidas
    v.paginas.set_visible_child_name("ajustes")
    pedidas.clear()
    assert not espacio.get_action().activate(0, v, None)
    pasa(0.2)
    assert pedidas == [], pedidas
    v.paginas.set_visible_child_name("temporizador")

    # Al abrir, el foco del teclado está en el botón principal
    assert v.get_focus() is v.principal, v.get_focus()

    # Un fallo se cuenta, y el botón vuelve a servir
    dicho = []
    v.decir = dicho.append
    fallar.append(True)
    assert pulsar(v.principal) == ["seguir"]
    assert dicho and "Focus Timer no arranca" in dicho[0], dicho
    assert v.principal.get_sensitive()
    fallar.clear()

    # Focus Timer se cierra a medio foco: la cuenta sigue y se puede seguir pulsando
    estado(focus_timer=False, ciclo=0, ciclos=0)
    assert v.principal.get_sensitive() and not v.ciclo.get_visible()
    estado()
    assert v.ciclo.get_visible()

    # El personaje cambia de cara, y no se lee: la fase ya está escrita
    for cambios, cara_, fase in (({}, "foco", "Foco"), ({"estado": "paused"}, "pausa", "Foco en pausa"),
                                 ({"modo": "short_break"}, "descanso", "Descanso corto")):
        estado(**cambios)
        assert v.personaje.get_visible_child_name() == cara_, (cambios, v.personaje.get_visible_child_name())
        assert v.fase.get_label() == fase, v.fase.get_label()
    assert v.personaje.get_accessible_role() == Gtk.AccessibleRole.PRESENTATION
    assert v.personaje.get_transition_type() == Gtk.StackTransitionType.CROSSFADE
    estado()

    # El anillo y las etapas se dibujan y se leen sin verlos
    assert v.anillo.valor == 0.96 and v.ciclo.valores[1:] == [0, 0, 0], (v.anillo.valor, v.ciclo.valores)
    assert v.tiempo.get_label() == "24:00" and v.ciclo.get_tooltip_text() == "Ciclo 1 de 4"
    for boton, dice in ((v.principal, "Pausar"), (v.saltar, "Saltar"), (v.parar, "Parar")):
        assert boton.get_tooltip_text() == dice

    # Emparejar está a mano: en la fila del móvil y debajo del QR de sincronizar, que sin emparejar no sirve
    globals()["pedir_qr"] = lambda *_: (None, "de prueba")
    estado(movil="nunca")
    assert v.movil.boton.get_visible()
    v.movil.boton.emit("clicked")
    assert list(abiertas) == ["pair"], abiertas
    abiertas["pair"].close()
    abrir_qr(app, "sync", v)
    boton_con(abiertas["sync"], "Emparejar móvil").emit("clicked")
    pasa(0.2)
    assert list(abiertas) == ["pair"], abiertas
    assert boton_con(abiertas["pair"], "Emparejar móvil") is None
    abiertas["pair"].close()
    estado()
    assert not v.movil.boton.get_visible()

    # Cabe en una ventana estrecha
    assert v.measure(Gtk.Orientation.HORIZONTAL, -1)[0] <= 340, v.measure(Gtk.Orientation.HORIZONTAL, -1)

    # Abrir y cerrar la ventana no pide nada
    pedidas.clear()
    v.close()
    pasa(0.3)
    assert pedidas == [], pedidas
    print("TODO BIEN", flush=True)


def al_activar(app):
    def todo():
        try:
            comprobar(app)
            os._exit(0)
        except BaseException:
            traceback.print_exc()
            os._exit(1)
    app.hold()
    GLib.idle_add(todo)


bus = Gio.bus_get_sync(Gio.BusType.SESSION)
bus.register_object(RUTA, Gio.DBusNodeInfo.new_for_xml(XML).interfaces[0], atender, None, None)
Gio.bus_own_name_on_connection(bus, NOMBRE, 0, None, None)
app = Adw.Application(application_id=ID_VENTANA)
app.connect("activate", al_activar)
app.run([])
