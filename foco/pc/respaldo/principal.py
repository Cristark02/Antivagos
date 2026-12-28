

# --- La ventana principal ---

FOCUS_TIMER = "io.github.focustimerhq.FocusTimer"
CODIGO_FUENTE = "https://github.com/Cristark02/Tomato"
CADA_SALUDO = 10  # segundos: así se sabe si el móvil sigue ahí


class Fila(Adw.ActionRow):
    """Una línea del estado, con un botón si hay algo que hacer."""

    def __init__(self, al_pulsar):
        super().__init__(subtitle_lines=0, title_lines=0)
        self.icono = Gtk.Image()
        self.boton = Gtk.Button(valign=Gtk.Align.CENTER)
        self.boton.connect("clicked", lambda _: al_pulsar())
        self.add_prefix(self.icono)
        self.add_suffix(self.boton)

    def poner(self, icono, titulo, texto, boton):
        self.icono.set_from_icon_name(icono)
        self.set_title(GLib.markup_escape_text(titulo))
        self.set_subtitle(GLib.markup_escape_text(texto))
        self.boton.set_label(boton)
        self.boton.set_visible(bool(boton))


class Principal(Adw.ApplicationWindow):
    def __init__(self, app):
        super().__init__(application=app, title="Foco", default_width=440, default_height=780)
        self.set_size_request(340, 360)
        self.bus = Gio.bus_get_sync(Gio.BusType.SESSION)
        self.version = ""
        self.por_activar = False
        self.interruptores = {}
        self.cambiando = False  # lo cambia el programa, no el usuario
        self.vueltas = 0

        menu = Gio.Menu()
        menu.append("Acerca de Foco", "win.acerca")
        accion = Gio.SimpleAction(name="acerca")
        accion.connect("activate", lambda *_: self.acerca())
        self.add_action(accion)
        barra = Adw.HeaderBar()
        barra.pack_end(Gtk.MenuButton(icon_name="open-menu-symbolic", menu_model=menu, tooltip_text="Menú principal", primary=True))

        self.pila = Gtk.Stack(vexpand=True)
        self.pila.add_named(self.contenido(), "todo")
        self.pila.add_named(self.sin_foco(), "parado")
        self.avisos = Adw.ToastOverlay(child=self.pila)
        caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
        caja.append(barra)
        caja.append(self.avisos)
        self.set_content(caja)

        self.renovar()
        reloj_ventana = GLib.timeout_add(1000, self.renovar)
        self.connect("close-request", lambda _: GLib.source_remove(reloj_ventana) and False)

    # --- Cómo es ---

    def contenido(self):
        self.fase = Gtk.Label(css_classes=["title-2"], wrap=True, justify=Gtk.Justification.CENTER)
        self.tiempo = Gtk.Label(css_classes=["title-1", "numeric"])
        self.tiempo.set_attributes(Pango.AttrList.from_string("0 -1 scale 2.2"))
        self.nota = Gtk.Label(css_classes=["dim-label"], wrap=True, justify=Gtk.Justification.CENTER)
        arriba = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6)
        for etiqueta in (self.fase, self.tiempo, self.nota):
            arriba.append(etiqueta)

        self.bloqueo = Fila(self.arreglar_bloqueo)
        self.movil = Fila(lambda: None)
        self.focus_timer = Fila(self.abrir_focus_timer)
        estado = Adw.PreferencesGroup()
        for fila in (self.bloqueo, self.movil, self.focus_timer):
            estado.add(fila)

        def boton_qr(texto, tipo, **como):
            boton = Gtk.Button(label=texto, halign=Gtk.Align.CENTER, **como)
            boton.connect("clicked", lambda _: abrir_qr(self.get_application(), tipo, self))
            return boton

        self.servicios = Adw.PreferencesGroup(title="Qué se bloquea en este ordenador")
        self.avisar = Gtk.Switch(valign=Gtk.Align.CENTER)
        self.avisar.connect("state-set", self.al_cambiar, "Avisar", ())
        fila = Adw.ActionRow(title="Avisar si el móvil no contesta", subtitle="El aviso ofrece el QR de sincronización.",
                             subtitle_lines=0, title_lines=0, activatable_widget=self.avisar)
        fila.add_suffix(self.avisar)
        otros = Adw.PreferencesGroup(title="Avisos")
        otros.add(fila)

        todo = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=24,
                       margin_top=24, margin_bottom=24, margin_start=12, margin_end=12)
        for parte in (arriba, estado, boton_qr("Emparejar móvil", "pair", css_classes=["pill"]), self.servicios, otros):
            todo.append(parte)
        fuera = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
        fuera.append(Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER, vexpand=True,
                                        child=Adw.Clamp(maximum_size=520, child=todo)))
        fuera.append(Gtk.Separator())
        # Fuera de lo que se desliza: a la vista siempre
        fuera.append(boton_qr("Mostrar QR de sincronización", "sync", css_classes=["pill", "suggested-action"],
                              margin_top=12, margin_bottom=12))
        return fuera

    def sin_foco(self):
        boton = Gtk.Button(label="Arrancar Foco", halign=Gtk.Align.CENTER, css_classes=["pill", "suggested-action"])
        boton.connect("clicked", lambda _: self.reiniciar("--user", "foco.service"))
        return Adw.StatusPage(icon_name=NOMBRE, title="Foco no está en marcha", child=boton,
                              description="Sin él no hay sincronización ni bloqueo. Si no arranca, vuelve a instalarlo.")

    def acerca(self):
        ventana = Adw.AboutWindow(
            transient_for=self, application_name="Foco", application_icon=NOMBRE, version=self.version,
            website=CODIGO_FUENTE, issue_url=CODIGO_FUENTE + "/issues",
            license_type=Gtk.License.GPL_3_0_ONLY,
            comments="Un pomodoro que va al paso de tu móvil y aparta las redes sociales mientras te concentras.\n\n"
                     "Lo que Foco añade se ha generado con Claude Code, un agente de IA. Se ofrece sin garantía.\n\n"
                     "No está afiliado a los proyectos en los que se apoya ni avalado por ellos.")
        ventana.add_credit_section("Se apoya en", [
            "Tomato, de nsh07 https://github.com/nsh07/Tomato",
            "Focus Timer, de Kamil Prusko https://github.com/focustimerhq/FocusTimer",
            "godbus, de Georg Reinke https://github.com/godbus/dbus",
            "rsc.io/qr, de Russ Cox https://github.com/rsc/qr"])
        ventana.present()

    # --- Qué cuenta ---

    def llamar(self, metodo, args, al_acabar):
        """Llama a foco sin parar la ventana. al_acabar recibe la respuesta o None, y el fallo."""
        def respondido(bus, resultado):
            try:
                al_acabar(bus.call_finish(resultado).unpack(), None)
            except GLib.Error as error:
                al_acabar(None, error)
        self.bus.call(NOMBRE, RUTA, NOMBRE, metodo, args, None, Gio.DBusCallFlags.NO_AUTO_START, 6000, None, respondido)

    def renovar(self):
        if self.vueltas % CADA_SALUDO == 0:
            self.llamar("Buscar", None, lambda *_: None)
        self.vueltas += 1
        self.llamar("Estado", None, self.con_estado)
        return GLib.SOURCE_CONTINUE

    def con_estado(self, respuesta, error):
        if error:
            # Si solo tarda, se queda lo último
            if not error.matches(Gio.io_error_quark(), Gio.IOErrorEnum.TIMED_OUT):
                self.pila.set_visible_child_name("parado")
            return
        e = respuesta[0]
        self.version = e["version"]
        for etiqueta, texto in zip((self.fase, self.tiempo, self.nota), cabecera(e)):
            etiqueta.set_label(texto)
            etiqueta.set_visible(bool(texto))
        self.por_activar = e["bloqueo"] == "por_activar"
        self.bloqueo.poner(*fila_bloqueo(e))
        self.movil.poner(*fila_movil(e))
        self.focus_timer.poner(*fila_focus_timer(e, lanzador_focus_timer() is not None))
        self.poner_servicios(e)
        self.poner(self.avisar, e["avisar"])
        self.pila.set_visible_child_name("todo")

    def poner_servicios(self, e):
        foco = en_foco(e)
        self.servicios.set_description("Activa antes el bloqueo, arriba." if self.por_activar else
                                       "Durante un foco puedes añadir, pero no quitar." if foco else None)
        for id_servicio, activo in e["servicios"]:
            if id_servicio not in self.interruptores:
                interruptor = Gtk.Switch(valign=Gtk.Align.CENTER)
                interruptor.connect("state-set", self.al_cambiar, "Elegir", (id_servicio,))
                fila = Adw.ActionRow(title=GLib.markup_escape_text(SERVICIOS.get(id_servicio, id_servicio)),
                                     activatable_widget=interruptor)
                if id_servicio == "discord":
                    fila.set_subtitle("También cierra la aplicación.")
                fila.add_suffix(interruptor)
                self.servicios.add(fila)
                self.interruptores[id_servicio] = interruptor
            self.poner(self.interruptores[id_servicio], activo)
            self.interruptores[id_servicio].set_sensitive(not self.por_activar and not (foco and activo))

    # --- Qué cambia ---

    def poner(self, interruptor, activo):
        self.cambiando = True
        interruptor.set_active(activo)
        interruptor.set_state(activo)
        self.cambiando = False

    def al_cambiar(self, interruptor, quiere, metodo, antes):
        if self.cambiando:
            return False

        def hecho(_, error):
            if error:
                self.decir("No se ha podido cambiar: " + motivo(error))
            self.llamar("Estado", None, self.con_estado)  # queda como esté de verdad
        self.llamar(metodo, GLib.Variant("(" + "s" * len(antes) + "b)", (*antes, quiere)), hecho)
        return True

    def decir(self, texto):
        self.avisos.add_toast(Adw.Toast(title=GLib.markup_escape_text(texto)))

    def arreglar_bloqueo(self):
        """En los dos casos GNOME pide la contraseña en su propia ventana."""
        if self.por_activar:
            self.ejecutar("pkexec", "/usr/bin/foco", "activar")
        else:
            self.reiniciar("foco-helper.service")

    def reiniciar(self, *servicio):
        self.ejecutar("systemctl", "restart", *servicio)

    def ejecutar(self, *orden):
        def hecho(proceso, resultado):
            _, _, fallo = proceso.communicate_utf8_finish(resultado)
            cancelado = orden[0] == "pkexec" and proceso.get_if_exited() and proceso.get_exit_status() == 126
            if not proceso.get_successful() and not cancelado:
                self.decir("No se ha podido arrancar: " + (fallo or "").strip())
            self.renovar()
        try:
            Gio.Subprocess.new(orden, Gio.SubprocessFlags.STDERR_PIPE).communicate_utf8_async(None, None, hecho)
        except GLib.Error as error:
            self.decir(error.message)

    def abrir_focus_timer(self):
        lanzador = lanzador_focus_timer()
        if lanzador is None:
            Gtk.show_uri(self, "https://flathub.org/apps/" + FOCUS_TIMER, Gdk.CURRENT_TIME)
            return
        try:
            lanzador.launch([], self.get_display().get_app_launch_context())
        except GLib.Error as error:
            self.decir(error.message)


def lanzador_focus_timer():
    try:
        return Gio.DesktopAppInfo.new(FOCUS_TIMER + ".desktop")
    except TypeError:  # así dice PyGObject que no existe
        return None


def al_ejecutar(app, orden):
    """Cada «foco ventana», «foco qr» o «foco emparejar», aunque ya haya una ventana."""
    tipo = orden.get_arguments()[1:]
    if tipo and tipo[0] in TEXTOS:
        abrir_qr(app, tipo[0])
        return 0
    principal = next((w for w in app.get_windows() if isinstance(w, Principal)), None) or Principal(app)
    principal.present()
    return 0


def main():
    GLib.set_prgname(ID_VENTANA)  # en X11 la une a su lanzador
    GLib.set_application_name("Foco")
    app = Adw.Application(application_id=ID_VENTANA, flags=Gio.ApplicationFlags.HANDLES_COMMAND_LINE)
    app.connect("command-line", al_ejecutar)
    return app.run(sys.argv)


if __name__ == "__main__":
    sys.exit(main())
