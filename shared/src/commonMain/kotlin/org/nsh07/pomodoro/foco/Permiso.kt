package org.nsh07.pomodoro.foco

/**
 * Los permisos que Foco explica antes de pedirlos. Los textos son los de foco/docs/permisos.md, y
 * un test lo comprueba.
 */
enum class Permiso(val titulo: String, val texto: String, val siNo: String) {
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
