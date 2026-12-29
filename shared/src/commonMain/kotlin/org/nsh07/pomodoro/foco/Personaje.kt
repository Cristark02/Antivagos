package org.nsh07.pomodoro.foco

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_cara_descanso
import tomato.shared.generated.resources.foco_cara_foco
import tomato.shared.generated.resources.foco_cara_pausa
import tomato.shared.generated.resources.foco_frase_1
import tomato.shared.generated.resources.foco_frase_2
import tomato.shared.generated.resources.foco_frase_3
import tomato.shared.generated.resources.foco_frase_4

/** Las del tomate de `foco/marca/`. */
enum class Cara(val dibujo: DrawableResource) {
    FOCO(Res.drawable.foco_cara_foco),
    PAUSA(Res.drawable.foco_cara_pausa),
    DESCANSO(Res.drawable.foco_cara_descanso)
}

/** Vigila en el foco, sospecha si lo pausas y fuera de él te deja en paz. Como `cara` de `textos.py`. */
fun caraDe(estado: TimerState): Cara = when {
    estado.timerMode != TimerMode.FOCUS -> Cara.DESCANSO
    estado.timerRunning -> Cara.FOCO
    estado.aMedias -> Cara.PAUSA
    else -> Cara.DESCANSO
}

/** Lo que dice al tapar una app. */
val FRASES: List<StringResource> = listOf(
    Res.string.foco_frase_1, Res.string.foco_frase_2, Res.string.foco_frase_3, Res.string.foco_frase_4
)

/** Una distinta cada vez, en orden. */
fun fraseDe(vez: Int): StringResource = FRASES[vez.mod(FRASES.size)]
