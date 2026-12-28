package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.service.PersistedTimerState
import org.nsh07.pomodoro.service.TimerManager

/**
 * Lo que hace Foco al encenderse el móvil, sin que nadie abra la app: vuelve a escuchar si está
 * emparejado y recupera el foco que hubiera a medias, con su bloqueo.
 *
 * @param mostrar enseña la cuenta atrás. Si está emparejado ya lo hace el servicio que escucha
 */
suspend fun alArrancar(timer: TimerManager, foco: Control, bloqueo: Bloqueo, mostrar: () -> Unit) {
    foco.alAbrir()
    timer.awaitRestore()
    bloqueo.revisar()
    if (timer.syncState().status == Status.RUNNING && !foco.debeEscuchar) mostrar()
}

/**
 * La sesión guardada antes de reiniciar el móvil, con las horas en el reloj de ahora, que cuenta
 * desde el encendido. Pueden quedar negativas.
 *
 * @param desfase el instante del encendido anterior menos el del actual
 */
fun PersistedTimerState.trasReinicio(desfase: Long): PersistedTimerState {
    // El 0 quiere decir que no hay hora
    fun mover(hora: Long) = if (hora == 0L) 0L else (hora + desfase).let { if (it == 0L) -1L else it }
    return copy(
        startTime = mover(startTime), pauseTime = mover(pauseTime), afterReboot = true
    )
}
