

# --- La ventana principal ---

import os

FOCUS_TIMER = "io.github.focustimerhq.FocusTimer"
CODIGO_FUENTE = "https://github.com/Cristark02/Antivagos"
ICONOS = {"empezar": "media-playback-start-symbolic", "seguir": "media-playback-start-symbolic",
          "pausar": "media-playback-pause-symbolic"}
FLATHUB = "https://dl.flathub.org/repo/flathub.flatpakrepo"
CADA_SALUDO = 10  # segundos: así se sabe si el móvil sigue ahí


ESTILO = """
.esfera-hora { font-size: 44pt; font-weight: 400; }
.mando { min-width: 56px; min-height: 56px; padding: 0; -gtk-icon-size: 24px; }
.mando-principal { min-width: 76px; min-height: 76px; color: @accent_fg_color; background: @accent_bg_color; }
.anillo { color: @coral; }
switch:checked > slider { background: @accent_fg_color; }
"""


class Estilo(Gtk.CssProvider):
    """Los colores de Antivagos en los nombres de libadwaita: todo lo demás es de GNOME."""

    def __init__(self):
        super().__init__()
        temas = Adw.StyleManager.get_default()
        temas.connect("notify::dark", self.poner)
        self.poner(temas)

    def poner(self, temas, *_):
        colores = {**ACENTO[temas.get_dark()], "coral": MARCA["coral"]}
        css = "".join(f"@define-color {nombre} {color};\n" for nombre, color in colores.items()) + ESTILO
        if hasattr(self, "load_from_string"):  # GTK 4.12
            self.load_from_string(css)
            return
        try:
            self.load_from_data(css, -1)
        except TypeError:  # antes de GTK 4.10
            self.load_from_data(css.encode())


def personaje(lienzo, cara, x, y, lado, alfa=1.0):
    """Una de las caras de foco/marca, con su esquina en (x, y)."""
    lienzo.save()
    lienzo.translate(x, y)
    lienzo.scale(lado / 100, lado / 100)
    lienzo.push_group()
    lienzo.set_line_cap(1)
    lienzo.set_line_join(1)
    pasos = {"M": lienzo.move_to, "L": lienzo.line_to, "C": lienzo.curve_to, "Z": lienzo.close_path}
    for ordenes, relleno, borde, grosor in CARAS[cara]:
        lienzo.new_path()
        for orden, *puntos in ordenes:
            pasos[orden](*puntos)
        for color, pintar in ((relleno, lienzo.fill_preserve), (borde, lienzo.stroke_preserve)):
            if color:
                lienzo.set_source_rgb(*(int(color[n:n + 2], 16) / 255 for n in (1, 3, 5)))
                lienzo.set_line_width(grosor)
                pintar()
    lienzo.pop_group_to_source()
    lienzo.paint_with_alpha(alfa)
    lienzo.restore()


def sin_emparejar(al_pulsar):
    """Va debajo del QR de sincronizar: sin emparejar, el móvil no puede usarlo."""
    caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12)
    caja.append(Gtk.Label(label="¿El móvil no está emparejado? Usa antes este otro QR:", wrap=True,
                          justify=Gtk.Justification.CENTER, max_width_chars=40, css_classes=["dim-label"]))
    boton = Gtk.Button(label="Emparejar móvil", halign=Gtk.Align.CENTER)
    boton.connect("clicked", al_pulsar)
    caja.append(boton)
    return caja


class Dibujo(Gtk.DrawingArea):
    """Trazos gruesos con el color del texto, como en Focus Timer: tenue el recorrido y encima lo que lleva."""
    GRUESO = 6

    def __init__(self, ancho, alto, **como):
        super().__init__(content_width=ancho, content_height=alto, halign=Gtk.Align.CENTER, **como)
        self.set_draw_func(self.dibujar)

    def dibujar(self, _, lienzo, ancho, alto):
        lienzo.set_line_width(self.GRUESO)
        lienzo.set_line_cap(1)  # redondeada
        color = self.get_style_context().get_color()
        for tenue in (True, False):
            lienzo.set_source_rgba(color.red, color.green, color.blue, 0.14 if tenue else color.alpha)
            self.trazos(lienzo, ancho, alto, tenue)


class Anillo(Dibujo):
    valor = 0.0

    def poner(self, valor):
        self.valor = valor
        self.queue_draw()

    def trazos(self, lienzo, ancho, alto, entero):
        valor = 1.0 if entero else self.valor
        if valor > 0:
            arriba = -math.pi / 2
            lienzo.arc(ancho / 2, alto / 2, (min(ancho, alto) - self.GRUESO) / 2, arriba, arriba + 2 * math.pi * valor)
            lienzo.stroke()


class Personaje(Gtk.Stack):
    """El tomate, con la cara de cada momento. Es decoración: la fase va escrita al lado.

    El fundido lo quita GTK si las animaciones están reducidas.
    """

    def __init__(self, lado):
        super().__init__(transition_type=Gtk.StackTransitionType.CROSSFADE, transition_duration=400,
                         halign=Gtk.Align.CENTER, accessible_role=Gtk.AccessibleRole.PRESENTATION)
        for nombre in CARAS:
            dibujo = Gtk.DrawingArea(content_width=lado, content_height=lado,
                                     accessible_role=Gtk.AccessibleRole.PRESENTATION)
            dibujo.set_draw_func(lambda _, lienzo, ancho, alto, cual: personaje(lienzo, cual, 0, 0, min(ancho, alto)), nombre)
            self.add_named(dibujo, nombre)


class Etapas(Dibujo):
    """Una raya por foco del ciclo."""
    valores = ()
    HUECO = 8

    def poner(self, valores, texto):
        self.valores = valores
        self.set_tooltip_text(texto or None)
        self.set_visible(bool(valores))
        self.queue_draw()

    def trazos(self, lienzo, ancho, alto, entero):
        cada = (ancho + self.HUECO) / max(len(self.valores), 1)
        largo = max(cada - self.HUECO - self.GRUESO, 0)  # sin las puntas
        for n, valor in enumerate(self.valores):
            if entero or valor > 0:
                x = n * cada + self.GRUESO / 2
                lienzo.move_to(x, alto / 2)
                lienzo.line_to(x + largo * (1.0 if entero else valor), alto / 2)
                lienzo.stroke()


class Animacion(Gtk.DrawingArea):
    """El dibujo de una pantalla de la guía. Se anima una vez y se queda en la imagen final."""
    DURA = 3.5  # segundos

    def __init__(self, hoja):
        super().__init__(content_width=240, content_height=200, accessible_role=Gtk.AccessibleRole.PRESENTATION)
        self.hoja = hoja
        self.reloj = 0
        self.t = 0.0 if self.se_anima() else 1.0
        self.set_draw_func(self.dibujar)
        self.connect("unmap", lambda _: self.parar())

    def se_anima(self):
        return self.get_settings().props.gtk_enable_animations

    def empezar(self):
        self.parar()
        self.t = 0.0 if self.se_anima() else 1.0
        self.queue_draw()
        if self.t == 0:
            self.desde = GLib.get_monotonic_time()
            self.reloj = self.add_tick_callback(self.avanzar)

    def parar(self):
        if self.reloj:
            self.remove_tick_callback(self.reloj)
        self.reloj = 0

    def avanzar(self, *_):
        self.t = min((GLib.get_monotonic_time() - self.desde) / 1e6 / self.DURA, 1.0)
        self.queue_draw()
        if self.t == 1:
            self.reloj = 0
        return self.t < 1

    def dibujar(self, _, lienzo, ancho, alto):
        escala = min(ancho / 320, alto / 180)
        lienzo.translate((ancho - 320 * escala) / 2, (alto - 180 * escala) / 2)
        lienzo.scale(escala, escala)
        lienzo.set_line_cap(1)
        lienzo.set_line_join(1)
        estilo_ = self.get_style_context()
        hay, acento = estilo_.lookup_color("accent_color")
        colores = {"tinta": estilo_.get_color(), "acento": acento if hay else estilo_.get_color()}
        for tipo, a, b, c, d, color, alfa in escena(self.hoja, self.t):
            if tipo == "logo":
                personaje(lienzo, "foco", a - c / 2, b - c / 2, c, alfa)
                continue
            color = colores[color]
            lienzo.set_source_rgba(color.red, color.green, color.blue, color.alpha * alfa)
            lienzo.set_line_width(4)
            lienzo.new_path()
            if tipo in ("caja", "placa"):
                self.redondeada(lienzo, a, b, c, d, min(8, c / 2, d / 2) if tipo == "caja" else 4)
            elif tipo == "linea":
                lienzo.move_to(a, b)
                lienzo.line_to(c, d)
            elif tipo == "arco":
                lienzo.arc(a, b, c, -math.pi / 2, -math.pi / 2 + 2 * math.pi * d)
            elif tipo == "punto":
                lienzo.arc(a, b, c, 0, 2 * math.pi)
            elif tipo == "flecha":
                lienzo.move_to(a - c * 0.3, b - c / 2)
                lienzo.line_to(a + c * 0.55, b)
                lienzo.line_to(a - c * 0.3, b + c / 2)
                lienzo.close_path()
            lienzo.stroke() if tipo in ("caja", "linea", "arco") else lienzo.fill()

    @staticmethod
    def redondeada(lienzo, x, y, ancho, alto, radio):
        for n, (cx, cy) in enumerate(((x + ancho - radio, y + radio), (x + ancho - radio, y + alto - radio),
                                      (x + radio, y + alto - radio), (x + radio, y + radio))):
            lienzo.arc(cx, cy, radio, (n - 1) * math.pi / 2, n * math.pi / 2)
        lienzo.close_path()


class Hoja(Gtk.ScrolledWindow):
    """Una pantalla de la guía: dibujo, título, frase y, si hay algo que hacer, un botón."""

    def __init__(self, id_hoja, al_pulsar):
        super().__init__(hscrollbar_policy=Gtk.PolicyType.NEVER, hexpand=True, vexpand=True)
        centrado = {"wrap": True, "justify": Gtk.Justification.CENTER}
        self.dibujo = Animacion(id_hoja)
        self.titulo = Gtk.Label(css_classes=["title-1"], **centrado)
        self.texto = Gtk.Label(max_width_chars=36, **centrado)
        self.nota = Gtk.Label(css_classes=["dim-label"], max_width_chars=40, **centrado)
        self.boton = Gtk.Button(halign=Gtk.Align.CENTER, css_classes=["pill"])
        self.boton.connect("clicked", lambda _: al_pulsar())
        caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=18, margin_start=24, margin_end=24,
                       margin_top=12, margin_bottom=12, valign=Gtk.Align.CENTER)
        for parte in (self.dibujo, self.titulo, self.texto, self.nota, self.boton):
            caja.append(parte)
        self.set_child(Adw.Clamp(maximum_size=480, child=caja))

    def poner(self, titulo, texto, nota, boton):
        self.titulo.set_label(titulo)
        self.texto.set_label(texto)
        self.nota.set_label(nota)
        self.nota.set_visible(bool(nota))
        self.boton.set_label(boton)
        self.boton.set_visible(bool(boton))


class Guia(Gtk.Box):
    """La guía rápida, encima de la ventana mientras dura."""

    def __init__(self, emparejar, activar, al_acabar):
        super().__init__(orientation=Gtk.Orientation.VERTICAL)
        self.al_acabar = al_acabar
        self.n = 0
        nada = lambda: None
        self.hojas = [Hoja("que_hace", nada), Hoja("emparejar", emparejar), Hoja("empezar", nada), Hoja("bloquear", activar)]
        # Una pila y no un Adw.Carousel: con las animaciones reducidas, a veces no cambiaba de pantalla
        self.pila = Gtk.Stack(vexpand=True, transition_type=Gtk.StackTransitionType.SLIDE_LEFT_RIGHT)
        for hoja in self.hojas:
            self.pila.add_child(hoja)
        self.cuenta = Gtk.Label(css_classes=["dim-label", "numeric"])

        self.saltar = Gtk.Button(label="Saltar")
        self.saltar.connect("clicked", lambda _: al_acabar())
        barra = Adw.HeaderBar(title_widget=Adw.WindowTitle(title="Guía rápida"))
        barra.pack_start(self.saltar)
        self.atras = Gtk.Button(label="Atrás")
        self.atras.connect("clicked", lambda _: self.ir(self.n - 1))
        self.siguiente = Gtk.Button(css_classes=["suggested-action"])
        self.siguiente.connect("clicked", lambda _: self.ir(self.n + 1))
        pie = Gtk.CenterBox(start_widget=self.atras, center_widget=self.cuenta,
                            end_widget=self.siguiente, margin_start=12, margin_end=12, margin_top=12, margin_bottom=12)
        for parte in (barra, self.pila, pie):
            self.append(parte)
        self.poner(None)
        self.botones()
        self.connect("map", lambda _: self.en(self.n))

    def ir(self, n):
        if n == len(self.hojas):
            self.al_acabar()
        elif n >= 0:
            self.en(n)

    def en(self, n):
        """Pasa a esa pantalla: solo se mueve su dibujo."""
        self.n = n
        self.pila.set_visible_child(self.hojas[n])
        for hoja in self.hojas:
            hoja.dibujo.parar()
        self.hojas[n].dibujo.empezar()
        self.botones()

    def botones(self):
        ultima = self.n == len(self.hojas) - 1
        self.cuenta.set_label(f"{self.n + 1} de {len(self.hojas)}")
        self.siguiente.set_label("Listo" if ultima else "Siguiente")
        self.saltar.set_visible(not ultima)
        self.atras.set_sensitive(self.n > 0)

    def poner(self, e):
        for hoja, textos in zip(self.hojas, guia(e)):
            hoja.poner(*textos)


class Instalar(Gtk.Box):
    """Sale si falta Focus Timer. No instala nada hasta que se pulsa, ni sigue si se cierra la ventana."""

    def __init__(self, al_acabar):
        super().__init__(orientation=Gtk.Orientation.VERTICAL)
        self.al_acabar = al_acabar
        self.proceso = None
        self.pulso = 0
        centrado = {"wrap": True, "justify": Gtk.Justification.CENTER}
        self.personaje = Personaje(120)
        self.personaje.set_visible_child_name("descanso")
        self.titulo = Gtk.Label(css_classes=["title-1"], **centrado)
        self.texto = Gtk.Label(max_width_chars=36, **centrado)
        self.orden = Gtk.Label(label="sudo apt install flatpak", selectable=True, css_classes=["monospace"], **centrado)
        self.barra = Gtk.ProgressBar()
        self.barra.update_property([Gtk.AccessibleProperty.LABEL], ["Instalación de Focus Timer"])
        self.nota = Gtk.Label(css_classes=["dim-label"], max_width_chars=40, wrap_mode=Pango.WrapMode.WORD_CHAR, **centrado)
        self.boton = Gtk.Button(halign=Gtk.Align.CENTER, css_classes=["pill", "suggested-action"])
        self.boton.connect("clicked", lambda _: self.empezar())
        self.salir = Gtk.Button()
        self.salir.connect("clicked", lambda _: self.cancelar() if self.proceso else al_acabar())
        cabecera_ = Adw.HeaderBar(title_widget=Adw.WindowTitle(title="Antivagos"))
        cabecera_.pack_start(self.salir)
        caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=18, margin_start=24, margin_end=24,
                       margin_top=12, margin_bottom=12, valign=Gtk.Align.CENTER)
        for parte in (self.personaje, self.titulo, self.texto, self.orden, self.barra, self.nota, self.boton):
            caja.append(parte)
        self.append(cabecera_)
        self.append(Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER, vexpand=True,
                                       child=Adw.Clamp(maximum_size=480, child=caja)))
        self.poner("falta")

    def poner(self, como, detalle=""):
        titulo, texto, nota, boton = INSTALAR[como]
        self.titulo.set_label(titulo)
        self.texto.set_label(texto)
        self.nota.set_label(detalle or nota)
        self.nota.set_visible(bool(detalle or nota))
        self.orden.set_visible(como == "sin_flatpak")
        self.boton.set_label(boton)
        self.boton.set_visible(bool(boton))
        instalando = como == "instalando"
        self.salir.set_label("Cancelar" if instalando else "Ahora no")
        self.barra.set_visible(instalando)
        self.barra.set_fraction(0)
        self.quieta()
        if instalando:  # hasta que se sepa cuánto falta
            self.pulso = GLib.timeout_add(100, lambda: self.barra.pulse() or GLib.SOURCE_CONTINUE)
        elif self.get_mapped():
            self.boton.grab_focus()

    def quieta(self):
        if self.pulso:
            GLib.source_remove(self.pulso)
        self.pulso = 0

    def empezar(self):
        if not GLib.find_program_in_path("flatpak"):
            self.poner("sin_flatpak")
            return
        self.poner("instalando")
        # Si ya tiene Flathub, no lo cambia
        self.ejecutar(("remote-add", "--user", "--if-not-exists", "flathub", FLATHUB), lambda:
                      self.ejecutar(("install", "--user", "-y", "flathub", FOCUS_TIMER), self.instalado))

    def ejecutar(self, orden, despues):
        lanzador = Gio.SubprocessLauncher(flags=Gio.SubprocessFlags.STDOUT_PIPE | Gio.SubprocessFlags.STDERR_MERGE)
        lanzador.setenv("LC_ALL", "C", True)
        try:
            proceso = self.proceso = lanzador.spawnv(("flatpak", *orden))
        except GLib.Error as error:
            self.proceso = None
            self.poner("fallo", error.message)
            return
        salida = Gio.DataInputStream(base_stream=proceso.get_stdout_pipe())
        dicho = []

        def leida(_, resultado):
            try:
                linea = salida.read_line_finish_utf8(resultado)[0]  # read_line_finish no distingue el final
            except GLib.Error:
                linea = ""  # no era UTF-8
            if linea is None:
                proceso.wait_async(None, acabado)
                return
            linea = linea.strip()
            if linea:
                dicho.append(linea)
            if self.proceso is proceso:
                self.avanzar(avance(linea))
            salida.read_line_async(GLib.PRIORITY_DEFAULT, None, leida)

        def acabado(_, resultado):
            proceso.wait_finish(resultado)
            if self.proceso is not proceso:  # se ha cancelado
                return
            self.proceso = None
            if proceso.get_successful():
                despues()
                return
            fallos = [linea for linea in dicho if linea.startswith("error:")] or dicho[-1:]
            como = fallo_instalar("\n".join(fallos))
            self.poner(como, fallos[-1] if fallos and como == "fallo" else "")
        salida.read_line_async(GLib.PRIORITY_DEFAULT, None, leida)

    def avanzar(self, lleva):
        if not lleva:
            return
        self.quieta()
        parte, partes, pct = lleva
        self.barra.set_fraction(min((parte - 1 + pct / 100) / partes, 1))
        self.nota.set_label(f"Parte {parte} de {partes}: {pct} %")

    def instalado(self):
        if lanzador_focus_timer() is None:
            self.poner("fallo", "Flatpak ha acabado, pero Focus Timer no aparece.")
            return
        activable_en_esta_sesion()
        self.quieta()
        self.al_acabar()

    def cancelar(self):
        self.parar()
        self.poner("falta")

    def parar(self):
        proceso, self.proceso = self.proceso, None
        self.quieta()
        if proceso:
            proceso.send_signal(15)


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
        super().__init__(application=app, title="Antivagos", default_width=440, default_height=780)
        self.set_size_request(340, 360)
        Gtk.StyleContext.add_provider_for_display(self.get_display(), Estilo(), Gtk.STYLE_PROVIDER_PRIORITY_APPLICATION)
        self.bus = Gio.bus_get_sync(Gio.BusType.SESSION)
        self.version = ""
        self.por_activar = False
        self.interruptores = {}
        self.cambiando = False  # lo cambia el programa, no el usuario
        self.vueltas = 0
        self.accion = "empezar"  # la del botón principal
        self.pidiendo = False
        self.guia = None  # mientras se ve
        self.instalar = None  # igual
        self.ultimo = None  # el último estado

        menu = Gio.Menu()
        menu.append("Acerca de Antivagos", "win.acerca")
        accion = Gio.SimpleAction(name="acerca")
        accion.connect("activate", lambda *_: self.acerca())
        self.add_action(accion)
        self.paginas = Adw.ViewStack(vexpand=True)
        self.paginas.add_titled(self.temporizador(), "temporizador", "Temporizador").set_icon_name("alarm-symbolic")
        self.paginas.add_titled(self.ajustes(), "ajustes", "Ajustes").set_icon_name("emblem-system-symbolic")
        # En su fila: en la barra del título no caben en una ventana estrecha
        self.pestanas = Adw.ViewSwitcher(stack=self.paginas, policy=Adw.ViewSwitcherPolicy.WIDE, halign=Gtk.Align.CENTER, margin_top=6)
        barra = Adw.HeaderBar()
        barra.pack_end(Gtk.MenuButton(icon_name="open-menu-symbolic", menu_model=menu, tooltip_text="Menú principal", primary=True))

        self.pila = Gtk.Stack(vexpand=True)
        self.pila.add_named(self.contenido(), "todo")
        self.pila.add_named(self.sin_foco(), "parado")
        caja = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
        caja.append(barra)
        caja.append(self.pila)
        self.capas = Gtk.Stack(transition_type=Gtk.StackTransitionType.CROSSFADE)
        self.capas.add_named(caja, "ventana")
        self.avisos = Adw.ToastOverlay(child=self.capas)
        self.set_content(self.avisos)

        # Quien tenga el foco del teclado usa antes el espacio: aquí llega si no le sirve
        self.atajo_espacio = Gtk.Shortcut.new(Gtk.ShortcutTrigger.parse_string("space"), Gtk.CallbackAction.new(self.espacio))
        atajos = Gtk.ShortcutController()
        atajos.add_shortcut(self.atajo_espacio)
        self.add_controller(atajos)
        self.set_focus(self.principal)

        self.renovar()
        reloj_ventana = GLib.timeout_add(1000, self.renovar)
        self.connect("close-request", lambda _: GLib.source_remove(reloj_ventana) and False)
        self.connect("close-request", lambda _: self.instalar and self.instalar.parar())

    # --- Cómo es ---

    def contenido(self):
        fuera = Gtk.Box(orientation=Gtk.Orientation.VERTICAL)
        fuera.append(self.pestanas)
        fuera.append(self.paginas)
        fuera.append(Gtk.Separator())
        # Fuera de las pestañas: a la vista siempre
        fuera.append(self.boton_qr("Mostrar QR de sincronización", "sync", margin_top=12, margin_bottom=12))
        return fuera

    def boton_qr(self, texto, tipo, **como):
        boton = Gtk.Button(label=texto, halign=Gtk.Align.CENTER, css_classes=["pill"], **como)
        boton.connect("clicked", lambda _: abrir_qr(self.get_application(), tipo, self))
        return boton

    def pagina(self, *partes):
        todo = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=24,
                       margin_top=24, margin_bottom=24, margin_start=12, margin_end=12)
        for parte in partes:
            todo.append(parte)
        return Gtk.ScrolledWindow(hscrollbar_policy=Gtk.PolicyType.NEVER, child=Adw.Clamp(maximum_size=520, child=todo))

    def temporizador(self):
        self.fase = Gtk.Label(css_classes=["title-2"], wrap=True, natural_wrap_mode=Gtk.NaturalWrapMode.NONE, justify=Gtk.Justification.CENTER)
        self.tiempo = Gtk.Label(css_classes=["numeric", "esfera-hora"])
        self.nota = Gtk.Label(css_classes=["dim-label"], wrap=True, justify=Gtk.Justification.CENTER)
        self.ciclo = Etapas(150, 14)
        self.anillo = Anillo(270, 270, css_classes=["anillo"])
        dentro = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6, halign=Gtk.Align.CENTER, valign=Gtk.Align.CENTER)
        dentro.append(self.tiempo)
        dentro.append(self.ciclo)
        esfera_ = Gtk.Overlay(child=self.anillo, halign=Gtk.Align.CENTER)
        esfera_.add_overlay(dentro)
        titulo = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6)
        self.personaje = Personaje(52)
        quien = Gtk.Box(spacing=12, halign=Gtk.Align.CENTER)  # al lado: encima, el estado no cabría en la ventana
        quien.append(self.personaje)
        quien.append(self.fase)
        titulo.append(quien)
        titulo.append(self.nota)

        def boton(icono, texto, accion, *clases):
            b = Gtk.Button(icon_name=icono, tooltip_text=texto, halign=Gtk.Align.CENTER, valign=Gtk.Align.CENTER,
                           css_classes=["circular", "mando", *clases])
            b.connect("clicked", lambda _: self.ordenar(accion or self.accion))
            return b
        self.principal = boton(ICONOS["empezar"], "Empezar", None, "mando-principal")
        self.saltar = boton("media-skip-forward-symbolic", "Saltar", "saltar", "flat")
        self.parar = boton("media-playback-stop-symbolic", "Parar", "parar", "flat")
        mandos = Gtk.Box(spacing=30, halign=Gtk.Align.CENTER)
        for b in (self.parar, self.principal, self.saltar):
            mandos.append(b)

        self.bloqueo = Fila(self.arreglar_bloqueo)
        self.movil = Fila(lambda: abrir_qr(self.get_application(), "pair", self))
        self.falta = Fila(self.abrir_focus_timer)  # solo si no está instalado
        estado = Adw.PreferencesGroup()
        for fila in (self.falta, self.bloqueo, self.movil):
            estado.add(fila)
        return self.pagina(titulo, esfera_, mandos, estado)

    def ajustes(self):
        self.servicios = Adw.PreferencesGroup(title="Qué se bloquea en este ordenador")

        self.focus_timer = Fila(self.abrir_focus_timer)
        self.duraciones = Fila(self.ajustes_focus_timer)
        self.duraciones.poner("document-edit-symbolic", "Duración del foco y los descansos",
                              "Se cambia en los ajustes de Focus Timer.", "Cambiar")
        reloj_pc = Adw.PreferencesGroup(title="Temporizador")
        reloj_pc.add(self.duraciones)
        reloj_pc.add(self.focus_timer)

        self.avisar = Gtk.Switch(valign=Gtk.Align.CENTER)
        self.avisar.connect("state-set", self.al_cambiar, "Avisar", ())
        fila = Adw.ActionRow(title="Avisar si el móvil no contesta", subtitle="El aviso ofrece el QR de sincronización.",
                             subtitle_lines=0, title_lines=0, activatable_widget=self.avisar)
        fila.add_suffix(self.avisar)
        movil = Adw.PreferencesGroup(title="Móvil")
        movil.add(fila)
        self.repetir_guia = Fila(self.ver_guia)
        self.repetir_guia.poner("help-about-symbolic", "Guía rápida", "Qué hace Antivagos, en cuatro pantallas.", "Ver")
        ayuda = Adw.PreferencesGroup(title="Ayuda")
        ayuda.add(self.repetir_guia)
        return self.pagina(self.servicios, reloj_pc, movil, ayuda, self.boton_qr("Emparejar móvil", "pair"))

    def sin_foco(self):
        boton = Gtk.Button(label="Arrancar Antivagos", halign=Gtk.Align.CENTER, css_classes=["pill", "suggested-action"])
        boton.connect("clicked", lambda _: self.reiniciar("--user", "foco.service"))
        return Adw.StatusPage(icon_name=NOMBRE, title="Antivagos no está en marcha", child=boton,
                              description="Sin él no hay sincronización ni bloqueo. Si no arranca, vuelve a instalarlo.")

    # --- Lo primero: Focus Timer, si falta, y la guía rápida ---

    def primeros_pasos(self):
        if self.instalar:
            return
        if lanzador_focus_timer() is not None:
            self.guia_si_toca()
            return
        self.instalar = Instalar(self.cerrar_instalar)
        self.capas.add_named(self.instalar, "instalar")
        self.capas.set_visible_child(self.instalar)
        self.instalar.boton.grab_focus()

    def cerrar_instalar(self):
        """Al acabar o con «Ahora no»: entonces vuelve a salir la próxima vez."""
        pantalla, self.instalar = self.instalar, None
        self.capas.set_visible_child_name("ventana")
        self.principal.grab_focus()
        self.guia_si_toca()
        self.capas.remove(pantalla)
        self.renovar()

    def guia_si_toca(self):
        if not os.path.exists(guia_vista()):
            self.ver_guia()

    def ver_guia(self):
        if self.guia:
            return
        self.guia = Guia(lambda: abrir_qr(self.get_application(), "pair", self), self.arreglar_bloqueo, self.cerrar_guia)
        self.guia.poner(self.ultimo)
        self.capas.add_named(self.guia, "guia")
        self.capas.set_visible_child(self.guia)
        self.guia.siguiente.grab_focus()

    def cerrar_guia(self):
        """Al saltarla o acabarla. Si se cierra la ventana a medias, vuelve a salir."""
        try:
            os.makedirs(os.path.dirname(guia_vista()), 0o700, exist_ok=True)
            open(guia_vista(), "w").close()
        except OSError as error:
            self.decir("La guía volverá a salir: " + error.strerror)
        self.capas.set_visible_child_name("ventana")
        self.capas.remove(self.guia)
        self.guia = None
        self.principal.grab_focus()

    def acerca(self):
        ventana = Adw.AboutWindow(
            transient_for=self, application_name="Antivagos", application_icon=NOMBRE, version=self.version,
            website=CODIGO_FUENTE, issue_url=CODIGO_FUENTE + "/issues",
            license_type=Gtk.License.GPL_3_0_ONLY,
            comments="Un pomodoro que va al paso de tu móvil y aparta las redes sociales mientras te concentras.\n\n"
                     "Lo que Antivagos añade se ha generado con Claude Code, un agente de IA. Se ofrece sin garantía.\n\n"
                     "No está afiliado a los proyectos en los que se apoya ni avalado por ellos.")
        ventana.add_credit_section("Se apoya en", [
            "Tomato, de nsh07 https://github.com/nsh07/Tomato",
            "Focus Timer, de Kamil Prusko https://github.com/focustimerhq/FocusTimer",
            "godbus, de Georg Reinke https://github.com/godbus/dbus",
            "rsc.io/qr, de Russ Cox https://github.com/rsc/qr"])
        ventana.present()

    # --- Qué cuenta ---

    def llamar(self, metodo, args, al_acabar, plazo=6000):
        """Llama a foco sin parar la ventana. al_acabar recibe la respuesta o None, y el fallo."""
        def respondido(bus, resultado):
            try:
                al_acabar(bus.call_finish(resultado).unpack(), None)
            except GLib.Error as error:
                al_acabar(None, error)
        self.bus.call(NOMBRE, RUTA, NOMBRE, metodo, args, None, Gio.DBusCallFlags.NO_AUTO_START, plazo, None, respondido)

    def renovar(self):
        if self.vueltas % CADA_SALUDO == 0:
            self.llamar("Buscar", None, lambda *_: None)
        self.vueltas += 1
        if self.instalar and not self.instalar.proceso and lanzador_focus_timer() is not None:
            self.cerrar_instalar()  # lo han instalado por otro lado
            return GLib.SOURCE_CONTINUE
        self.llamar("Estado", None, self.con_estado)
        return GLib.SOURCE_CONTINUE

    def con_estado(self, respuesta, error):
        if error:
            # Si solo tarda, se queda lo último
            if not error.matches(Gio.io_error_quark(), Gio.IOErrorEnum.TIMED_OUT):
                self.pila.set_visible_child_name("parado")
            return
        e = self.ultimo = respuesta[0]
        if self.instalar and not self.instalar.proceso and e["focus_timer"]:
            self.cerrar_instalar()  # está abierto, venga de donde venga
        if self.guia:
            self.guia.poner(e)
        self.version = e["version"]
        instalado = e["focus_timer"] or lanzador_focus_timer() is not None
        fase, _, nota = cabecera(e, instalado)
        hora, queda, etapas = esfera(e)
        if self.pidiendo and not e["focus_timer"]:
            nota = "Poniendo en marcha Focus Timer…"
        self.fase.set_label(fase)
        self.personaje.set_visible_child_name(cara(e))
        self.tiempo.set_label(hora)
        self.nota.set_label("" if nota == "restante" else nota)  # el anillo ya lo dice; vacía, guarda el sitio
        self.anillo.poner(queda)
        self.ciclo.poner(etapas, ciclo(e))
        self.por_activar = e["bloqueo"] == "por_activar"
        self.bloqueo.poner(*fila_bloqueo(e))
        self.movil.poner(*fila_movil(e))
        self.poner_botones(*botones(e, instalado))
        self.focus_timer.poner(*fila_focus_timer(e, instalado))
        self.falta.poner(*fila_focus_timer(e, instalado))
        self.falta.set_visible(not instalado)
        self.duraciones.set_sensitive(instalado)
        self.poner_servicios(e)
        self.poner(self.avisar, e["avisar"])
        self.pila.set_visible_child_name("todo")

    def poner_botones(self, accion, texto, tocan):
        self.accion = accion
        self.principal.set_icon_name(ICONOS[accion])
        self.principal.set_tooltip_text(texto)
        # Un botón que se apaga suelta el foco del teclado: que pase al principal
        perdido = self.get_focus() in (self.saltar, self.parar) and "saltar" not in tocan
        self.principal.set_sensitive(accion in tocan)
        self.saltar.set_sensitive("saltar" in tocan)
        self.parar.set_sensitive("parar" in tocan)
        if perdido:
            self.principal.grab_focus()

    def poner_servicios(self, e):
        foco = en_foco(e)
        self.servicios.set_description("Activa antes el bloqueo, en Temporizador." if self.por_activar else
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

    def ordenar(self, accion):
        """Lo hace foco en Focus Timer. Si está cerrado, tarda lo que tarde en arrancar."""
        if self.pidiendo:
            return

        def hecho(_, error):
            self.pidiendo = False
            if error:
                self.decir("No se ha podido: " + motivo(error))
            self.llamar("Estado", None, self.con_estado)
            GLib.timeout_add(200, lambda: self.llamar("Estado", None, self.con_estado))  # el cambio puede llegar algo después
        self.pidiendo = True
        self.llamar("Temporizador", GLib.Variant("(s)", (accion,)), hecho, 35000)

    def espacio(self, *_):
        if self.instalar or self.guia or self.paginas.get_visible_child_name() != "temporizador" or not self.principal.is_sensitive():
            return False
        self.ordenar(self.accion)
        return True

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


    def ajustes_focus_timer(self):
        """Solo sus ajustes, sin su ventana. Lo arranca si está cerrado."""
        def hecho(bus, resultado):
            try:
                bus.call_finish(resultado)
            except GLib.Error:
                self.decir("No se han podido abrir los ajustes de Focus Timer.")
        # La ficha deja que sus ajustes salgan delante
        ficha = self.get_display().get_app_launch_context().get_startup_notify_id(lanzador_focus_timer(), [])
        datos = {"activation-token": GLib.Variant("s", ficha), "desktop-startup-id": GLib.Variant("s", ficha)} if ficha else {}
        self.bus.call(FOCUS_TIMER, "/" + FOCUS_TIMER.replace(".", "/"), "org.freedesktop.Application", "ActivateAction",
                      GLib.Variant("(sava{sv})", ("preferences", [], datos)), None, Gio.DBusCallFlags.NONE, 20000, None, hecho)


def guia_vista():
    return GLib.get_user_config_dir() + "/foco/guia-vista"


def lanzador_focus_timer():
    """Su ficha, o None si no está instalado, sea para el usuario, para todos o sin flatpak."""
    # Si la sesión empezó sin flatpak, sus carpetas no están entre las de la sesión
    for abrir, cual in ((Gio.DesktopAppInfo.new, FOCUS_TIMER + ".desktop"),
                        *((Gio.DesktopAppInfo.new_from_filename, f"{carpeta}/applications/{FOCUS_TIMER}.desktop")
                          for carpeta in exportado_por_flatpak())):
        try:
            return abrir(cual)
        except TypeError:  # así dice PyGObject que no existe
            pass
    return None


def exportado_por_flatpak():
    return [carpeta + "/exports/share" for carpeta in (
        os.environ.get("FLATPAK_USER_DIR") or GLib.get_user_data_dir() + "/flatpak",
        os.environ.get("FLATPAK_SYSTEM_DIR") or "/var/lib/flatpak")]


def activable_en_esta_sesion():
    """Deja que D-Bus arranque Focus Timer aunque la sesión empezara sin flatpak. Dura lo que la sesión."""
    bus = Gio.bus_get_sync(Gio.BusType.SESSION)

    def pedir(metodo):
        return bus.call_sync("org.freedesktop.DBus", "/org/freedesktop/DBus", "org.freedesktop.DBus", metodo,
                             None, None, Gio.DBusCallFlags.NONE, 3000, None)
    servicio = f"/dbus-1/services/{FOCUS_TIMER}.service"
    try:
        pedir("ReloadConfig")
        if FOCUS_TIMER in pedir("ListActivatableNames").unpack()[0]:
            return
        aqui = GLib.get_user_runtime_dir() + servicio
        os.makedirs(os.path.dirname(aqui), 0o700, exist_ok=True)
        os.symlink(exportado_por_flatpak()[0] + servicio, aqui)
        pedir("ReloadConfig")
    except (GLib.Error, OSError) as error:
        print("Focus Timer no se podrá arrancar hasta volver a entrar en la sesión:", error, file=sys.stderr)


def al_ejecutar(app, orden):
    """Cada «foco ventana», «foco qr» o «foco emparejar», aunque ya haya una ventana."""
    tipo = orden.get_arguments()[1:]
    if tipo and tipo[0] in TEXTOS:
        abrir_qr(app, tipo[0])
        return 0
    principal = next((w for w in app.get_windows() if isinstance(w, Principal)), None) or Principal(app)
    principal.present()
    principal.primeros_pasos()
    return 0


def main():
    GLib.set_prgname(ID_VENTANA)  # en X11 la une a su lanzador
    GLib.set_application_name("Antivagos")
    app = Adw.Application(application_id=ID_VENTANA, flags=Gio.ApplicationFlags.HANDLES_COMMAND_LINE)
    app.connect("command-line", al_ejecutar)
    return app.run(sys.argv)


if __name__ == "__main__":
    sys.exit(main())
