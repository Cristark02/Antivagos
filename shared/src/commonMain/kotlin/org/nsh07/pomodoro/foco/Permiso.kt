package org.nsh07.pomodoro.foco

/**
 * Los permisos que Foco explica antes de pedirlos. Los textos son los de foco/docs/permisos.md, y
 * un test lo comprueba.
 */
enum class Permiso(val titulo: String, val texto: String, val siNo: String) {
    VPN(
        "Para bloquear Instagram y TikTok, Foco usa una VPN local",
        "Android te avisará de que una VPN puede supervisar tu tráfico. Foco solo mira el nombre " +
                "de las webs y servicios que se abren (por ejemplo, tiktok.com) para decidir si " +
                "los bloquea. No ve tus mensajes ni contraseñas, no guarda nada y se apaga al " +
                "acabar el foco. Mientras esté activa verás una llave en la barra de estado.",
        "Temporizador sin bloqueo",
    ),
    RED_LOCAL(
        "Para hablar con tu ordenador",
        "Android lo llama «dispositivos cercanos». Solo sirve para sincronizar el pomodoro por tu wifi.",
        "Sincronizar con QR",
    ),
    AVISOS(
        "Para ver la cuenta atrás",
        "También te avisa cuando toca descansar.",
        "Temporizador sin avisos",
    ),
}
