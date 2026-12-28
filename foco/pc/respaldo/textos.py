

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


def cabecera(e):
    """Fase, tiempo y explicación."""
    if e["estado"] == "stopped":
        return "Parado", "", "Empieza un foco en Focus Timer o en el móvil."
    fase = FASES.get(e["modo"], e["modo"])
    pausa = " en pausa" if e["estado"] == "paused" else ""
    if e["duracion_ms"] >= SIN_LIMITE:
        return fase + " sin límite" + pausa, reloj(e["transcurrido_ms"]), "transcurrido"
    # Hacia arriba, como cualquier cuenta atrás: 25:00 al empezar
    quedan = max(e["duracion_ms"] - e["transcurrido_ms"], 0)
    return fase + pausa, reloj(quedan + 999), "restante"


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
                "Conéctalo a la wifi del móvil o usa el QR de sincronización.", "")
    if e["movil"] == "conectado":
        return "phone-symbolic", "Móvil conectado", "Los dos temporizadores van a la vez.", ""
    if e["movil"] == "no_contesta":
        return ("dialog-warning-symbolic", "El móvil no contesta",
                "Comprueba que está en la misma wifi, o usa el QR de sincronización.", "")
    if e["movil"] == "ausente":
        return ("phone-symbolic", "Móvil en reposo o sin conexión",
                f"Última respuesta, {hace(e['movil_hace_s'])}. Se pondrá al día al encender su pantalla.", "")
    return ("phone-symbolic", "Sin noticias del móvil",
            "Abre Foco en el móvil. Si es la primera vez, pulsa «Emparejar móvil».", "")


def fila_focus_timer(e, instalado):
    if e["focus_timer"]:
        return "alarm-symbolic", "Focus Timer está abierto", "Es el temporizador de este ordenador.", ""
    if instalado:
        return "alarm-symbolic", "Focus Timer está cerrado", "Ábrelo para usar el temporizador aquí.", "Abrir"
    return ("dialog-warning-symbolic", "Focus Timer no está instalado",
            "Es el temporizador de este ordenador. Se instala gratis desde Flathub: pulsa «Install» en su página.", "Ver página")
