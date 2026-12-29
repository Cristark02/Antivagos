

# --- Textos: qué se cuenta de cada estado. Sin GTK, para poder probarlos ---

import re

SIN_LIMITE = 24 * 60 * 60 * 1000  # así llega el foco infinito
FASES = {"focus": "Foco", "short_break": "Descanso corto", "long_break": "Descanso largo"}
SERVICIOS = {"instagram": "Instagram", "tiktok": "TikTok", "x": "X (Twitter)", "facebook": "Facebook",
             "reddit": "Reddit", "discord": "Discord", "youtube": "YouTube"}


def en_foco(e):
    return e["modo"] == "focus" and e["estado"] != "stopped"


def reloj(ms):
    minutos, segundos = divmod(ms // 1000, 60)
    horas, minutos = divmod(minutos, 60)
    return f"{horas}:{minutos:02}:{segundos:02}" if horas else f"{minutos:02}:{segundos:02}"


def hace(segundos):
    if segundos < 60:
        return "hace menos de un minuto"
    if segundos < 3600:
        return f"hace {segundos // 60} min"
    return f"hace {segundos // 3600} h"


def acabada(e):
    """La fase ha llegado al final y Focus Timer espera a que se confirme la siguiente."""
    return e["estado"] == "paused" and e["transcurrido_ms"] >= e["duracion_ms"]


def cabecera(e, instalado=True):
    """Fase, tiempo y explicación."""
    if e["estado"] == "stopped":
        if not instalado:
            return "Parado", "", "Falta Focus Timer, que es quien lleva la cuenta en este ordenador."
        return "Parado", "", "Empieza un foco aquí o en el móvil."
    fase = FASES.get(e["modo"], e["modo"])
    if acabada(e):
        return fase + " acabado", "", "Sigue cuando quieras."
    pausa = "" if e["estado"] != "paused" else " en pausa" if e["transcurrido_ms"] else " por empezar"
    if e["duracion_ms"] >= SIN_LIMITE:
        return fase + " sin límite" + pausa, reloj(e["transcurrido_ms"]), "transcurrido"
    # Hacia arriba, como cualquier cuenta atrás: 25:00 al empezar
    quedan = max(e["duracion_ms"] - e["transcurrido_ms"], 0)
    return fase + pausa, reloj(quedan + 999), "restante"


def ciclo(e):
    return f"Ciclo {e['ciclo']} de {e['ciclos']}" if e.get("ciclos") else ""


def esfera(e):
    """La hora de dentro del anillo, cuánto queda lleno (de 0 a 1) y cuánto lleva cada etapa."""
    if e["estado"] == "stopped":
        dura, total, hechas = e.get("proxima_ms", 0), e.get("etapas", 0), e.get("hechas", 0)
        # Si Focus Timer no se ha abierto nunca, no se sabe cuánto durará
        return reloj(dura) if dura else "--:--", 1.0 if dura else 0.0, [float(n < hechas) for n in range(total)]
    if e["duracion_ms"] >= SIN_LIMITE:
        queda, lleva = 1.0, 0.0
    else:
        lleva = min(e["transcurrido_ms"] / max(e["duracion_ms"], 1), 1.0)
        queda = 1 - lleva
    if e["modo"] != "focus":
        lleva = 1.0  # en el descanso, el foco de esta etapa ya está hecho
    n = e.get("ciclo", 0)
    etapas = [1.0 if i < n else lleva if i == n else 0.0 for i in range(1, e.get("ciclos", 0) + 1)]
    return cabecera(e)[1] or "00:00", queda, etapas


def botones(e, instalado):
    """La acción del botón principal, su texto, y cuáles se pueden pulsar. Las mismas que Acciones, en ordenes.go."""
    if e["estado"] == "stopped":
        accion, texto, tocan = "empezar", "Empezar", ("empezar",)
    elif e["estado"] == "running":
        accion, texto, tocan = "pausar", "Pausar", ("pausar", "saltar", "parar")
    else:
        accion, texto, tocan = "seguir", "Seguir", ("seguir", "saltar", "parar")
        if acabada(e):
            texto = "Empezar descanso" if e["modo"] == "focus" else "Empezar foco"
        elif not e["transcurrido_ms"]:
            texto = "Empezar"
    return accion, texto, tocan if instalado else ()


# Cada fila: icono, título, explicación y botón, si hace falta hacer algo.

def fila_bloqueo(e):
    if e["bloqueo"] == "fallo":
        return "dialog-warning-symbolic", "El bloqueo no funciona", e["bloqueo_motivo"], "Reiniciar"
    if e["bloqueo"] == "por_activar":
        return ("dialog-warning-symbolic", "Falta activar el bloqueo",
                "Pide la contraseña solo esta vez. Bloquea para un único usuario del ordenador: el último que lo activa.", "Activar")
    if e["bloqueo"] == "si":
        return "changes-prevent-symbolic", "Redes bloqueadas", "Hasta que acabe el foco, también en pausa.", ""
    return "changes-allow-symbolic", "Sin bloqueo", "Se activa solo al empezar un foco.", ""


def fila_movil(e):
    if not e["red"]:
        return ("network-offline-symbolic", "El ordenador no tiene red",
                "Conéctalo a la wifi del móvil o usa el QR de sincronización.", "Emparejar")
    if e["movil"] == "conectado":
        return "phone-symbolic", "Móvil conectado", "Los dos temporizadores van a la vez.", ""
    if e["movil"] == "no_contesta":
        return ("dialog-warning-symbolic", "El móvil no contesta",
                "Comprueba que está en la misma wifi, o usa el QR de sincronización.", "Emparejar")
    if e["movil"] == "ausente":
        return ("phone-symbolic", "Móvil en reposo o sin conexión",
                f"Última respuesta, {hace(e['movil_hace_s'])}. Se pondrá al día al encender su pantalla.", "Emparejar")
    return ("phone-symbolic", "Sin noticias del móvil",
            "Abre Antivagos en el móvil. Si no está emparejado, pulsa «Emparejar».", "Emparejar")


def fila_focus_timer(e, instalado):
    if e["focus_timer"]:
        return "alarm-symbolic", "Focus Timer está abierto", "Es quien lleva la cuenta en este ordenador.", ""
    if instalado:
        return "alarm-symbolic", "Focus Timer está cerrado", "Se pone en marcha solo al empezar un foco desde aquí.", "Abrir"
    return ("dialog-warning-symbolic", "Focus Timer no está instalado",
            "Es el temporizador de este ordenador. Se instala gratis desde Flathub: pulsa «Install» en su página.", "Ver página")


# --- Instalar Focus Timer, si falta. flatpak se ejecuta en inglés para poder leerlo ---

INSTALAR = {  # título, texto, nota y botón
    "falta": ("Falta Focus Timer",
              "Es el temporizador que lleva la cuenta en este ordenador. Se instala gratis desde Flathub, "
              "solo para tu usuario y sin contraseña.",
              "Si es lo primero que instalas de Flathub, puede bajar varios cientos de MB.", "Instalar Focus Timer"),
    "instalando": ("Instalando Focus Timer", "Deja esta ventana abierta hasta que acabe.", "Buscándolo en Flathub…", ""),
    "sin_flatpak": ("Falta Flatpak",
                    "Es lo que instala aplicaciones de Flathub. Búscalo como «flatpak» en tu centro de software "
                    "o copia esta orden en un terminal. Después, pulsa «Reintentar».", "", "Reintentar"),
    "sin_internet": ("No hay conexión con Flathub",
                     "Comprueba que el ordenador tiene internet y pulsa «Reintentar».", "", "Reintentar"),
    "sin_sitio": ("No queda sitio en el disco", "Libera espacio y pulsa «Reintentar».", "", "Reintentar"),
    "fallo": ("No se ha podido instalar", "Pulsa «Reintentar». Si sigue fallando, instálalo desde flathub.org.", "", "Reintentar"),
}


def avance(linea):
    """Qué parte va, de cuántas y su tanto por ciento, si la línea de flatpak lo dice."""
    hay = re.match(r"(?:Installing|Updating)(?: (\d+)/(\d+))?…(?:.*?(\d+)%)?", linea.replace("?", "…", 1))
    return hay and (int(hay[1] or 1), int(hay[2] or 1), int(hay[3] or 0))


def fallo_instalar(salida):
    """Cuál de las explicaciones de INSTALAR toca. Los números son los errores de red de curl."""
    if re.search(r"\[(5|6|7|28|35|52|55|56)\]|resolv|Could not connect|Network is unreachable|timed out", salida, re.I):
        return "sin_internet"
    if re.search(r"disk space|min-free-space|No space left", salida, re.I):
        return "sin_sitio"
    return "fallo"


# --- La guía rápida: los mismos textos y dibujos que en el móvil (foco/vectors/guia.json) ---

def cara(e):
    """La del personaje: vigila en el foco, sospecha si lo pausas y fuera de él te deja en paz."""
    if not en_foco(e):
        return "descanso"
    return "pausa" if e["estado"] == "paused" else "foco"


GUIA = {
    "que_hace": ("Un foco para los dos", "Empiezas en un equipo y las redes sociales se bloquean en los dos. El tomate vigila."),
    "emparejar": ("Empareja una sola vez",
                  "El móvil y el ordenador se unen por la wifi o con un QR, y ya no hay que repetirlo."),
    "emparejado": ("Ya están emparejados", "El móvil y el ordenador ya se conocen: no tienes que hacer nada más."),
    "empezar": ("Empieza un foco", "Pulsa el botón de empezar en cualquiera de los dos y el otro lo sigue. Se acabaron las excusas."),
    "bloquear": ("Qué se bloquea y cómo parar",
                 "Las redes que elijas, en webs y en apps, hasta que acabe el foco o lo pares: en pausa siguen bloqueadas."),
}


def guia(e):
    """Las cuatro pantallas: título, texto, nota y botón. El estado puede no saberse aún (None)."""
    e = e or {}
    if e.get("movil") in ("conectado", "ausente"):  # solo se le oye si tiene el mismo código
        pareja = (*GUIA["emparejado"], "", "")
    else:
        pareja = (*GUIA["emparejar"], "Si ya lo hiciste, no hace falta otra vez: abre Antivagos en el móvil y aparecerá aquí.",
                  "Emparejar móvil")
    activar = e.get("bloqueo") == "por_activar"
    return [(*GUIA["que_hace"], "", ""), pareja, (*GUIA["empezar"], "", ""),
            (*GUIA["bloquear"], "En este ordenador falta activarlo. Pide la contraseña solo esta vez." if activar else "",
             "Activar" if activar else "")]


def tramo(t, desde, hasta):
    """De 0 a 1 entre dos momentos, con arranque y frenada suaves."""
    x = min(max((t - desde) / (hasta - desde), 0.0), 1.0)
    return x * x * (3 - 2 * x)


def escena(hoja, t):
    """Lo que se dibuja en el momento t (de 0 a 1) sobre 320 x 180: tipo, cuatro medidas, color y opacidad.

    Igual que Guia.kt en el móvil: se cambian a la vez."""
    trazos = []

    def pon(tipo, a, b, c, d, color="tinta", alfa=1.0):
        if alfa > 0:
            trazos.append((tipo, a, b, c, d, color, alfa))

    def candado(x, y, alfa):
        pon("caja", x - 7, y - 16, 14, 18, "acento", alfa)
        pon("placa", x - 12, y - 4, 24, 18, "acento", alfa)

    def anillo(x, y, radio, valor):
        pon("arco", x, y, radio, 1, "tinta", 0.15)
        if valor > 0:
            pon("arco", x, y, radio, valor, "acento")

    pon("caja", 30, 40, 130, 84)  # el ordenador
    pon("linea", 95, 124, 95, 142)
    pon("linea", 70, 142, 120, 142)
    pon("caja", 222, 38, 60, 106)  # el móvil
    if hoja == "que_hace":
        anillo(95, 82, 28, tramo(t, 0.05, 0.35))
        viaje = tramo(t, 0.35, 0.55)
        if 0 < viaje < 1:
            pon("punto", 128 + 94 * viaje, 82 + 9 * viaje, 5, 0, "acento")
        anillo(252, 91, 22, tramo(t, 0.55, 0.8))
        candado(95, 83, tramo(t, 0.8, 1))
        candado(252, 92, tramo(t, 0.8, 1))
    elif hoja == "emparejar":
        for n in range(5):
            pon("punto", 169 + 11 * n, 91, 2.5, 0, "tinta", tramo(t, 0.1 + 0.1 * n, 0.2 + 0.1 * n))
        sale = tramo(t, 0.65, 0.9)
        pon("logo", 191, 91, 24 + 16 * sale, 0, "marca", sale)
    elif hoja == "empezar":
        valor = 0.75 * tramo(t, 0.4, 1)
        for x, y, radio, desde in ((252, 91, 22, 0.35), (95, 82, 28, 0.55)):
            anillo(x, y, radio, valor)
            pon("flecha", x, y, 18, 0, "acento", 0.3 + 0.7 * tramo(t, desde, desde + 0.1))
        dedo = tramo(t, 0, 0.3)
        pon("punto", 300 - 44 * dedo, 160 - 63 * dedo, 9, 0, "tinta", 0.5 * (1 - tramo(t, 0.4, 0.55)))
    elif hoja == "bloquear":
        cierra = tramo(t, 0.25, 0.6)
        tenue = 0.5 - 0.35 * cierra
        pon("linea", 30, 58, 160, 58)  # una web
        pon("placa", 44, 70, 44, 40, "tinta", tenue)
        pon("linea", 102, 76, 146, 76, "tinta", tenue)
        pon("linea", 102, 90, 146, 90, "tinta", tenue)
        for x in (232, 256):  # apps
            for y in (60, 84, 108):
                pon("placa", x, y, 16, 16, "tinta", tenue)
        candado(95, 92, cierra)
        candado(252, 92, cierra)
        para = tramo(t, 0.7, 0.95)  # el botón de parar
        pon("arco", 191, 91, 16, 1, "tinta", para)
        pon("placa", 185, 85, 12, 12, "tinta", para)
    return trazos
