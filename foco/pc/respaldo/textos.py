

# --- Textos: qué se cuenta de cada estado. Sin GTK, para poder probarlos ---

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
            "Abre Foco en el móvil. Si no está emparejado, pulsa «Emparejar».", "Emparejar")


def fila_focus_timer(e, instalado):
    if e["focus_timer"]:
        return "alarm-symbolic", "Focus Timer está abierto", "Es quien lleva la cuenta en este ordenador.", ""
    if instalado:
        return "alarm-symbolic", "Focus Timer está cerrado", "Se pone en marcha solo al empezar un foco desde aquí.", "Abrir"
    return ("dialog-warning-symbolic", "Focus Timer no está instalado",
            "Es el temporizador de este ordenador. Se instala gratis desde Flathub: pulsa «Install» en su página.", "Ver página")
