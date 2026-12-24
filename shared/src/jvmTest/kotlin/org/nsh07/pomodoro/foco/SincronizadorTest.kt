package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.nsh07.pomodoro.foco.Status.PAUSED
import org.nsh07.pomodoro.foco.Status.RUNNING
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import kotlin.test.Test
import kotlin.test.assertEquals

class SincronizadorTest {
    private val b = BancoDeTemporizador()
    private val enviados = mutableListOf<Mensaje>()
    private val revs = mutableListOf<Long>()
    private var aplicados = 0

    private fun sincronizador(rev: Long = 0) = Sincronizador(
        b.timer, "movil", CLAVE, { enviados += Mensaje.abrir(it, CLAVE)!! }, { b.reloj },
        revGuardado = rev, guardarRev = { revs += it }, alAplicar = { aplicados++ }
    )

    /** Ejecuta [prueba] con el sincronizador ya en marcha. */
    private fun con(s: Sincronizador = sincronizador(), prueba: suspend (Sincronizador) -> Unit) =
        runBlocking {
            val servicio = launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { s.servir() }
            withTimeout(5_000) { while (enviados.none { it.type == Mensaje.HELLO }) yield() }
            try {
                prueba(s)
            } finally {
                servicio.cancel()
            }
        }

    private suspend fun esperaAplicados(n: Int) =
        withTimeout(5_000) { while (aplicados < n) yield() }

    @Test
    fun `cada accion del usuario genera un cambio`() = con { s ->
        var rev = 0L
        suspend fun genera(quiero: Estado, accion: suspend () -> Unit) {
            val antes = enviados.size
            accion()
            rev++
            assertEquals(rev, s.nodo.rev(), "$quiero")
            assertEquals(quiero, s.nodo.estado())
            assertEquals(antes + 1, enviados.size)
            assertEquals(rev, revs.last())
            b.reloj += MINUTO
        }
        genera(foco(RUNNING, 0)) { b.pulsar() }
        genera(foco(PAUSED, MINUTO)) { b.pulsar() }
        genera(foco(RUNNING, MINUTO)) { b.pulsar() }
        genera(descanso(RUNNING, 0)) { b.saltar() }
        genera(PARADO) { b.timer.resetTimer {} }
        genera(descanso(PAUSED, MINUTO)) { b.timer.undoReset() }
        genera(foco(PAUSED, 0)) { b.saltar() }
    }

    @Test
    fun `lo que no cambia nada no se envia`() = con { s ->
        b.timer.resetTimer {}
        b.timer.undoReset()
        assertEquals(0, s.nodo.rev())
    }

    @Test
    fun `el fin de una fase no es un cambio del usuario`() = con { s ->
        b.pulsar()
        b.reloj += 25 * MINUTO
        val antes = enviados.size
        b.acabar()
        assertEquals(1, s.nodo.rev())
        assertEquals(antes, enviados.size)
        assertEquals(descanso(PAUSED, 0), s.nodo.estado())
    }

    @Test
    fun `aplicar un cambio remoto no genera otro`() = con { s ->
        for ((i, e) in listOf(foco(RUNNING, MINUTO), descanso(PAUSED, 0), PARADO).withIndex()) {
            s.nodo.recibir(mensajeDe(i + 1L, "pc", e))
            esperaAplicados(i + 1)
            assertEquals(e, b.timer.syncState())
            assertEquals(i + 1L, s.nodo.rev())
            assertEquals(i + 1L, revs.last())
        }
        assertEquals(0, enviados.count { it.type == Mensaje.STATE })
    }

    /** Si no, el PC seguiría en marcha y el móvil volvería atrás. */
    @Test
    fun `el fin de una fase no pisa un estado remoto sin aplicar`() = runBlocking {
        b.pulsar()
        b.reloj += 25 * MINUTO
        val s = sincronizador()
        val servicio = launch(start = CoroutineStart.UNDISPATCHED) { s.servir() }
        s.nodo.recibir(mensajeDe(1, "pc", descanso(RUNNING, 4_000)))
        b.acabar() // antes de que servir haya podido aplicarlo
        esperaAplicados(1)
        assertEquals(descanso(RUNNING, 4_000), b.timer.syncState())
        servicio.cancel()
    }

    @Test
    fun `al arrancar conserva el rev y cuenta la sesion restaurada`() {
        b.pulsar()
        b.reloj += MINUTO
        b.reiniciar()
        con(sincronizador(rev = 7)) { s ->
            assertEquals(foco(RUNNING, MINUTO), s.nodo.estado())
            s.nodo.recibir(Mensaje(Mensaje.HELLO, device = "pc").firmar(CLAVE))
            assertEquals(0, enviados.count { it.type == Mensaje.STATE }, "no sabe de quién es")
            b.pulsar() // la sesión no tenía bucle: solo lo recupera
            b.pulsar()
            assertEquals(8, s.nodo.rev())
        }
    }

    @Test
    fun `al parar deja de escuchar al temporizador`() {
        val s = sincronizador()
        con(s) {}
        b.pulsar()
        assertEquals(0, s.nodo.rev())
    }

    /** Un ciclo entero, para ver que el PC (parado, descanso largo) y el móvil se entienden. */
    @Test
    fun `saltar el descanso largo deja el temporizador parado`() = con { s ->
        s.nodo.recibir(mensajeDe(1, "pc", Estado(TimerMode.LONG_BREAK, PAUSED, 0, 15 * MINUTO)))
        esperaAplicados(1)
        b.saltar()
        assertEquals(2, s.nodo.rev())
        assertEquals(PARADO, s.nodo.estado())
    }
}
