/*
 * Copyright (c) 2026 Nishant Mishra
 *
 * This file is part of Tomato - a minimalist pomodoro timer for Android.
 *
 * Tomato is free software: you can redistribute it and/or modify it under the terms of the GNU
 * General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Tomato is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
 * the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Tomato.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package org.nsh07.pomodoro.timer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.service.TimerHelper
import org.nsh07.pomodoro.service.TimerManager
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import kotlin.time.Duration.Companion.milliseconds

class DesktopTimerHelper(
    private val timerManager: TimerManager,
    private val stateRepository: StateRepository
) : TimerHelper {
    private var job = SupervisorJob()
    private val timerScope = CoroutineScope(Dispatchers.IO + job)
    private val skipScope = CoroutineScope(Dispatchers.IO + job)

    private var autoAlarmStopScope: Job? = null

    private val _timerState by lazy { stateRepository.timerState }
    private val _settingsState by lazy { stateRepository.settingsState }

    private var mp3Player: MP3Player = MP3Player(null)

    override fun onAction(action: TimerAction) {
        when (action) {
            TimerAction.ResetTimer -> alRecuperar {
                timerManager.resetTimer {}
            }

            is TimerAction.SkipTimer -> alRecuperar {
                timerManager.skipTimer(
                    onStart = { showTimerNotification(complete = false) },
                    onCompletion = { },
                    setDoNotDisturb = { }
                )
            }

            TimerAction.StopAlarm -> stopAlarm()

            TimerAction.ToggleTimer -> alRecuperar { toggleTimer() }

            TimerAction.UndoReset -> alRecuperar { timerManager.undoReset() }

            else -> {
                System.err.println("Invalid action: $action")
            }
        }
    }

    /** Foco: nada cambia el temporizador antes de recuperar la sesión guardada: la pisaría. */
    private fun alRecuperar(hacer: suspend () -> Unit) {
        skipScope.launch(start = CoroutineStart.UNDISPATCHED) {
            timerManager.awaitRestore() // ya recuperada, sigue sin esperar
            hacer()
        }
    }

    private fun toggleTimer() {
        timerManager.toggleTimer(
            scope = timerScope,
            onPause = { showTimerNotification() },
            onStart = { },
            onTick = { _, updateNotification, _ ->
                if (updateNotification) {
                    showTimerNotification()
                }
            },
            onTimerExpired = {
                showTimerNotification(complete = true)
            },
            onSkipComplete = { },
            setDoNotDisturb = {},
            onStateChanged = {}
        )
    }

    /** Foco: otro equipo ha cambiado el temporizador, ver [TimerManager.applyRemote]. */
    @Synchronized
    fun aplicarRemoto() {
        // El otro ya ha seguido adelante: lo que sonaba aquí sobra
        if (_timerState.value.alarmRinging) stopAlarm(fromAutoStop = true)
        timerManager.startLoopIfRunning(
            scope = timerScope,
            onTick = { _, _, _ -> },
            onTimerExpired = { showTimerNotification(complete = true) },
            onSkipComplete = {},
            setDoNotDisturb = {}
        )
    }

    private fun showTimerNotification(complete: Boolean = false) {
        if (complete) {
            startAlarm()
            _timerState.update { currentState ->
                currentState.copy(alarmRinging = true)
            }
        }
    }

    private fun startAlarm() {
        val settingsState = _settingsState.value
        if (mp3Player.audioPath != settingsState.alarmSoundUri) {
            // if the alarm file is changed in settings, recreate the MP3Player
            mp3Player.release()
            mp3Player = MP3Player(settingsState.alarmSoundUri)
        }

        if (settingsState.alarmEnabled) mp3Player.play()

        autoAlarmStopScope = CoroutineScope(Dispatchers.IO).launch {
            delay((1 * 60 * 1000).milliseconds)
            stopAlarm(fromAutoStop = true)
        }
    }

    private fun stopAlarm(fromAutoStop: Boolean = false) {
        val settingsState = _settingsState.value
        val sonaba = _timerState.value.alarmRinging
        autoAlarmStopScope?.cancel()

        if (settingsState.alarmEnabled) {
            mp3Player.stop()
        }

//        activityCallbacks.activityTurnScreenOn(false)

        _timerState.update { currentState ->
            currentState.copy(alarmRinging = false)
        }

        showTimerNotification(complete = false)

        val currentTopic = stateRepository.currentTopic.value
        if (currentTopic.autostartNextSession && !fromAutoStop && sonaba) { // auto start next session
            alRecuperar {
                // Foco: suena un instante antes de que la fase acabe de cerrarse
                timerManager.awaitExpiry()
                // Si otro equipo ya ha seguido adelante, alternar lo desharía
                if (!_timerState.value.timerRunning) toggleTimer()
            }
        }
    }
}