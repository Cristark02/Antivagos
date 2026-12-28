package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import org.nsh07.pomodoro.utils.millisecondsToStr

/** En pausa con algo ya contado: el botón dice «Seguir» y no «Empezar». */
val TimerState.aMedias: Boolean
    get() = !timerRunning && timeStr != millisecondsToStr(if (infiniteFocus) 0 else totalTime)
