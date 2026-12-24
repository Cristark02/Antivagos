package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import kotlin.test.assertEquals

const val CLAVE = "K7QX-2M9P"
const val SEGUNDO = 1_000L
const val MINUTO = 60 * SEGUNDO

fun foco(status: Status, elapsed: Long) = Estado(TimerMode.FOCUS, status, elapsed, 25 * MINUTO)

fun descanso(status: Status, elapsed: Long) =
    Estado(TimerMode.SHORT_BREAK, status, elapsed, 5 * MINUTO)

fun mensajeDe(rev: Long, device: String, e: Estado): ByteArray = Mensaje(
    type = Mensaje.STATE, rev = rev, device = device, mode = e.mode.name.lowercase(),
    status = e.status.name.lowercase(), elapsedMs = e.elapsed, durationMs = e.duration
).firmar(CLAVE)

/**
 * Una red en memoria con su reloj, como el Bus de Go. Como el multicast, también devuelve cada
 * mensaje a quien lo envió. No entrega hasta llamar a [pasa].
 */
class Mundo {
    var ahora = 1_000_000L
    private val cola = ArrayDeque<ByteArray>()
    private val enviados = mutableListOf<Pair<Equipo, Mensaje>>()
    private val equipos = mutableListOf<Equipo>()

    inner class Equipo(id: String, desfase: Long) {
        val cambios = mutableListOf<Estado>()
        var conectado = true
        var alCambiar: (Estado) -> Unit = { cambios += it }
        val nodo: Nodo = Nodo(id, CLAVE, ::enviar, { ahora + desfase }) { alCambiar(it) }

        private fun enviar(datos: ByteArray) {
            enviados += this to Mensaje.abrir(datos, CLAVE)!!
            cola += datos
        }
    }

    fun equipo(id: String, desfase: Long = 0) = Equipo(id, desfase).also { equipos += it }

    /** Adelanta el tiempo en pasos de 50 ms, con sus tick y entregas. */
    fun pasa(ms: Long) {
        entregar()
        repeat((ms / 50).toInt()) {
            ahora += 50
            equipos.forEach { it.nodo.tick() }
            entregar()
        }
    }

    private fun entregar() {
        while (cola.isNotEmpty()) {
            val datos = cola.removeFirst()
            equipos.filter { it.conectado }.forEach { it.nodo.recibir(datos) }
        }
    }

    fun enviados(e: Equipo, tipo: String) = enviados.count { it.first === e && it.second.type == tipo }

    fun igual(quiero: Estado, e: Equipo) = assertEquals(quiero, e.nodo.estado())
}
