package org.nsh07.pomodoro.foco

import kotlinx.coroutines.channels.Channel
import org.nsh07.pomodoro.service.TimerManager
import kotlin.concurrent.Volatile

/**
 * Une el temporizador con el [nodo], como focustimer/puente.go en el PC. Quien lo use entrega lo
 * que llega de la red con `nodo.recibir` y llama a menudo a `nodo.tick`.
 *
 * @param revGuardado el último rev que recibió [guardarRev] antes de reiniciar
 * @param alAplicar tras cada estado remoto aplicado: es el momento de arrancar o parar el servicio
 */
class Sincronizador(
    private val timer: TimerManager,
    id: String,
    clave: String,
    enviar: (ByteArray) -> Unit,
    ahora: () -> Long,
    private var revGuardado: Long,
    private val guardarRev: (Long) -> Unit,
    private val alAplicar: suspend () -> Unit,
) {
    private val avisos = Channel<Unit>(Channel.CONFLATED)

    /** Hay un estado remoto que el temporizador aún no tiene */
    @Volatile
    private var pendiente = false

    // El aviso no lleva el estado: se le pide al nodo, y así siempre se aplica el último
    val nodo = Nodo(id, clave, enviar, ahora) {
        pendiente = true
        avisos.trySend(Unit)
    }.apply { restaurar(revGuardado) }

    /** Trabaja hasta que se cancele. */
    suspend fun servir() {
        // Antes de esperar: una acción que llegue mientras se restaura también hay que contarla
        timer.onSessionChange = ::anotar
        try {
            timer.awaitRestore()
            if (!pendiente) nodo.local(timer.syncState())
            nodo.hola()
            for (aviso in avisos) {
                timer.applyRemote {
                    pendiente = false
                    nodo.estado()
                }
                conservarRev()
                alAplicar()
            }
        } finally {
            timer.onSessionChange = {}
        }
    }

    private fun anotar(automatico: Boolean) {
        if (!automatico) {
            nodo.cambio(timer.syncState())
            conservarRev()
        } else if (!pendiente) { // si no, pisaría en el nodo lo que falta por aplicar
            nodo.local(timer.syncState())
        }
    }

    private fun conservarRev() {
        val rev = nodo.rev()
        if (rev == revGuardado) return
        revGuardado = rev
        guardarRev(rev)
    }
}
