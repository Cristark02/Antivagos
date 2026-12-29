package org.nsh07.pomodoro.foco

import org.jetbrains.compose.resources.StringResource
import org.nsh07.pomodoro.foco.winui.Icono
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_seguir
import tomato.shared.generated.resources.pause
import tomato.shared.generated.resources.play
import tomato.shared.generated.resources.stop_alarm
import kotlin.math.roundToInt

/** Lo que cabe en la barra de tareas. */
data class Vistazo(
    val modo: TimerMode,
    val tiempo: String,
    val enMarcha: Boolean,
    val aMedias: Boolean,
    /** Ha empezado algo: si no, no hay nada que contar */
    val activo: Boolean,
    val sinLimite: Boolean,
    val cara: Cara,
    /** Cuánto lleva cada foco del ciclo, de 0 a 1. Como `esfera` de `textos.py` */
    val etapas: List<Float>,
    /** Lo de la etapa de ahora */
    val lleva: Float,
)

fun vistazoDe(estado: TimerState, queda: Long): Vistazo {
    val enFoco = estado.timerMode != TimerMode.SHORT_BREAK && estado.timerMode != TimerMode.LONG_BREAK
    val sinLimite = enFoco && estado.infiniteFocus
    val lleva = when {
        !enFoco -> 1f // en el descanso, el foco de esta etapa ya está hecho
        sinLimite || estado.totalTime <= 0 -> 0f
        else -> (1 - queda.toDouble() / estado.totalTime).toFloat().coerceIn(0f, 1f)
    }
    return Vistazo(
        modo = estado.timerMode,
        tiempo = estado.timeStr,
        enMarcha = estado.timerRunning,
        aMedias = estado.aMedias,
        activo = estado.sessionActive,
        sinLimite = sinLimite,
        cara = caraDe(estado),
        etapas = (1..estado.totalFocusCount).map {
            if (it < estado.currentFocusCount) 1f else if (it == estado.currentFocusCount) lleva else 0f
        },
        lleva = lleva,
    )
}

/** Lo lleno que está el icono de la barra. */
sealed interface Progreso {
    data object Nada : Progreso

    /** @param mil cuánto, de 0 a 1000. En pausa sale en amarillo */
    data class De(val mil: Int, val pausa: Boolean) : Progreso
}

/** Solo en el foco: un descanso que se llena igual se confundiría con él. */
fun progresoDe(v: Vistazo): Progreso =
    if (v.cara == Cara.DESCANSO || v.sinLimite) Progreso.Nada
    else Progreso.De((v.lleva * 1000).roundToInt(), !v.enMarcha)

/** El botón principal que sale al pasar el ratón por el icono. El otro es saltar. */
enum class BotonesBarra(val signo: String, val texto: StringResource, val accion: TimerAction, val sePuedeSaltar: Boolean = true) {
    EMPEZAR(Icono.SEGUIR, Res.string.play, TimerAction.ToggleTimer),
    PAUSAR(Icono.PAUSA, Res.string.pause, TimerAction.ToggleTimer),
    SEGUIR(Icono.SEGUIR, Res.string.foco_seguir, TimerAction.ToggleTimer),
    CALLAR(Icono.CAMPANA, Res.string.stop_alarm, TimerAction.StopAlarm, false),
}

fun botonesDe(estado: TimerState): BotonesBarra = when {
    estado.alarmRinging -> BotonesBarra.CALLAR
    estado.timerRunning -> BotonesBarra.PAUSAR
    estado.aMedias -> BotonesBarra.SEGUIR
    else -> BotonesBarra.EMPEZAR
}
