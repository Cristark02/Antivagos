# Va detrás de ventana.py, textos.py y principal.py: lo lanza ventana_test.go.
import time
import traceback


def pasa(segundos):
    fin = time.time() + segundos
    while time.time() < fin:
        GLib.MainContext.default().iteration(False)
        time.sleep(0.002)


def espera(que, plazo=5):
    fin = time.time() + plazo
    while not que() and time.time() < fin:
        pasa(0.02)
    assert que()


def comprobar(app):
    ajustes_gtk = Gtk.Settings.get_default()
    ajustes_gtk.props.gtk_enable_animations = True
    v = Principal(app)
    ordenes = []
    v.ordenar = ordenes.append
    v.present()
    assert v.guia is None  # la pide quien abre la app, no la ventana

    # La primera vez sale sola, animando solo la pantalla que se ve
    v.guia_si_toca()
    g = v.guia
    assert g and v.capas.get_visible_child() is g
    dibujos = [h.dibujo for h in g.hojas]
    assert len(dibujos) == 4
    espera(lambda: dibujos[0].t > 0)
    assert [bool(d.reloj) for d in dibujos] == [True, False, False, False]

    # El espacio no empieza un foco por detrás
    assert not v.atajo_espacio.get_action().activate(0, v, None)
    assert ordenes == [], ordenes

    # Al pasar de pantalla, la anterior se detiene
    g.siguiente.emit("clicked")
    espera(lambda: dibujos[1].reloj)
    assert not dibujos[0].reloj
    quieto = dibujos[0].t
    pasa(0.2)
    assert dibujos[0].t == quieto

    # Emparejado o no, según lo que se sepa
    g.poner({"movil": "nunca", "bloqueo": "no"})
    assert g.hojas[1].titulo.get_label() == GUIA["emparejar"][0] and g.hojas[1].boton.get_visible()
    g.poner({"movil": "conectado", "bloqueo": "no"})
    assert g.hojas[1].titulo.get_label() == GUIA["emparejado"][0] and not g.hojas[1].boton.get_visible()

    # Atrás, y cerrar a medias: la próxima vez vuelve a salir
    g.atras.emit("clicked")
    espera(lambda: dibujos[0].reloj)
    v.close()
    pasa(0.2)
    assert not any(d.reloj for d in dibujos)
    v = Principal(app)
    v.present()
    v.guia_si_toca()
    assert v.guia

    # Se salta, y ya no vuelve a salir sola
    dibujos = [h.dibujo for h in v.guia.hojas]
    v.guia.saltar.emit("clicked")
    pasa(0.3)
    assert v.guia is None and v.capas.get_visible_child_name() == "ventana"
    assert not any(d.reloj for d in dibujos)
    v.guia_si_toca()
    assert v.guia is None

    # Se repite desde Ajustes. Con las animaciones reducidas, la imagen final y quieta
    ajustes_gtk.props.gtk_enable_animations = False
    v.repetir_guia.boton.emit("clicked")
    g = v.guia
    dibujos = [h.dibujo for h in g.hojas]
    for n in range(4):
        pasa(0.3)
        espera(lambda: g.n == n)
        assert [d.t for d in dibujos] == [1.0] * 4 and not any(d.reloj for d in dibujos), n
        assert g.siguiente.get_label() == ("Listo" if n == 3 else "Siguiente")
        assert g.saltar.get_visible() == (n < 3) and g.atras.get_sensitive() == (n > 0)
        assert v.measure(Gtk.Orientation.HORIZONTAL, -1)[0] <= 340
        g.siguiente.emit("clicked")
    assert v.guia is None
    v.close()
    print("TODO BIEN", flush=True)


def al_activar(app):
    import os

    def todo():
        try:
            comprobar(app)
            os._exit(0)
        except BaseException:
            traceback.print_exc()
            os._exit(1)
    app.hold()
    GLib.idle_add(todo)


app = Adw.Application(application_id=ID_VENTANA)
app.connect("activate", al_activar)
app.run([])
