# Va detrás del programa de la ventana: lo lanza instalar_test.go, con un flatpak de mentira.
import shutil
import time
import traceback

CASA = os.environ["XDG_DATA_HOME"]
ORDENES = os.environ["FALSO_ORDENES"]
SERVICIO = os.environ["XDG_RUNTIME_DIR"] + "/dbus-1/services/" + FOCUS_TIMER + ".service"
EXPORTADO = "/exports/share/applications/" + FOCUS_TIMER + ".desktop"
FICHA = "[Desktop Entry]\nType=Application\nName=Focus Timer\nExec=/bin/true\n"


def pasa(segundos):
    fin = time.time() + segundos
    while time.time() < fin:
        GLib.MainContext.default().iteration(False)
        time.sleep(0.002)


def espera(que, plazo=8):
    fin = time.time() + plazo
    while not que() and time.time() < fin:
        pasa(0.02)
    assert que()


def ordenes():
    try:
        with open(ORDENES, encoding="utf-8") as fichero:
            return fichero.read().splitlines()
    except FileNotFoundError:
        return []


def poner_ficha(ruta):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, "w", encoding="utf-8") as fichero:
        fichero.write(FICHA)


def abrir(app):
    v = Principal(app)
    v.present()
    v.primeros_pasos()
    return v


def comprobar(app):
    # Instalado de cualquier forma, no sale: va derecho a la guía
    for ruta in (CASA + "/flatpak" + EXPORTADO, os.environ["FLATPAK_SYSTEM_DIR"] + EXPORTADO,
                 CASA + "/applications/" + FOCUS_TIMER + ".desktop"):
        poner_ficha(ruta)
        espera(lambda: lanzador_focus_timer() is not None)
        v = abrir(app)
        assert v.instalar is None and v.guia, ruta
        v.close()
        os.remove(ruta)
        espera(lambda: lanzador_focus_timer() is None)

    # Falta: el tomate y el botón, y nada se instala sin pulsarlo
    v = abrir(app)
    i = v.instalar
    assert i and v.guia is None and v.capas.get_visible_child() is i
    assert i.personaje.get_visible() and i.boton.get_label() == "Instalar Focus Timer" and i.boton.get_visible()
    assert not i.barra.get_visible() and not i.orden.get_visible()
    assert v.measure(Gtk.Orientation.HORIZONTAL, -1)[0] <= 340
    pasa(1.2)
    assert ordenes() == [], ordenes()
    assert not v.atajo_espacio.get_action().activate(0, v, None)

    # Sin flatpak se dice cómo ponerlo
    camino = os.environ["PATH"]
    os.environ["PATH"] = "/no/hay"
    i.boton.emit("clicked")
    assert i.titulo.get_label() == "Falta Flatpak" and i.boton.get_label() == "Reintentar"
    assert i.orden.get_visible() and i.orden.get_label() == "sudo apt install flatpak"
    os.environ["PATH"] = camino

    # Cada fallo, con su explicación y Reintentar
    for modo, titulo in (("sin-internet", "No hay conexión con Flathub"), ("sin-sitio", "No queda sitio en el disco"),
                         ("falla", "No se ha podido instalar")):
        os.environ["FALSO"] = modo
        i.boton.emit("clicked")
        assert i.barra.get_visible() and not i.boton.get_visible() and not i.orden.get_visible()
        espera(lambda: i.boton.get_visible())
        assert i.titulo.get_label() == titulo and i.boton.get_label() == "Reintentar", (modo, i.titulo.get_label())
        assert not i.barra.get_visible() and v.instalar is i
        assert v.measure(Gtk.Orientation.HORIZONTAL, -1)[0] <= 340
    assert "No remote refs found" in i.nota.get_label(), i.nota.get_label()

    # Cancelar para la descarga y deja volver a empezar
    def vivo():
        try:
            with open(ORDENES + ".pid", encoding="utf-8") as fichero:
                pid = fichero.read().strip()
            with open(f"/proc/{pid}/stat", encoding="utf-8") as fichero:
                return fichero.read().split()[2] != "Z"
        except OSError:
            return False
    os.environ["FALSO"] = "lento"
    i.boton.emit("clicked")
    espera(vivo)
    assert i.salir.get_label() == "Cancelar"
    i.salir.emit("clicked")
    espera(lambda: not vivo())
    pasa(0.2)
    assert v.instalar is i and i.boton.get_label() == "Instalar Focus Timer" and i.salir.get_label() == "Ahora no"

    # Cerrar la ventana también la para: nada sigue instalándose sin que se vea
    i.boton.emit("clicked")
    pasa(0.1)
    espera(vivo)
    v.close()
    espera(lambda: not vivo())

    # «Ahora no» sigue con la guía, y la próxima vez vuelve a preguntar
    v = abrir(app)
    v.instalar.salir.emit("clicked")
    assert v.instalar is None and v.guia
    v.close()

    # Bien: se ve avanzar y, al acabar, sigue la guía en la misma ventana
    os.remove(ORDENES)
    os.environ["FALSO"] = "bien"
    v = abrir(app)
    i = v.instalar
    i.boton.emit("clicked")
    vistos = []

    def acabado():
        if v.instalar:
            vistos.append((i.barra.get_fraction(), i.nota.get_label()))
        return v.instalar is None
    espera(acabado)
    partes = [x for x, _ in vistos]
    assert any(0.1 < x < 0.5 for x in partes) and any(0.5 < x < 1 for x in partes), vistos
    assert any("1 de 2" in nota for _, nota in vistos), vistos
    assert v.guia and v.capas.get_visible_child() is v.guia
    # Solo para el usuario, añadiendo Flathub si falta
    assert ordenes() == [
        "C remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo",
        "C install --user -y flathub io.github.focustimerhq.FocusTimer"], ordenes()
    # La sesión empezó sin flatpak: aun así D-Bus tiene que poder arrancarlo
    assert os.path.realpath(SERVICIO).startswith(os.path.realpath(CASA)), SERVICIO
    v.close()

    # Ya instalado, no vuelve a salir
    v = abrir(app)
    assert v.instalar is None and v.guia
    v.close()

    # Se instala por otro lado con la pantalla abierta: la quita sola
    shutil.rmtree(CASA + "/flatpak")
    espera(lambda: lanzador_focus_timer() is None)
    v = abrir(app)
    assert v.instalar
    poner_ficha(CASA + "/flatpak" + EXPORTADO)
    espera(lambda: v.instalar is None)
    assert v.guia
    v.close()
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


app = Adw.Application(application_id=ID_VENTANA)
app.connect("activate", al_activar)
app.run([])
