package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.foco.Status.PAUSED
import org.nsh07.pomodoro.foco.Status.RUNNING
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un estado remoto deja el temporizador en el modo, tiempo y pausa correctos. */
class EstadoRemotoTest {
    private val b = BancoDeTemporizador()

    private fun queda(modo: TimerMode, corre: Boolean, resto: Long, texto: String) {
        assertEquals(modo, b.pantalla.timerMode)
        assertEquals(corre, b.pantalla.timerRunning)
        assertEquals(resto, b.repositorio.time.value)
        assertEquals(texto, b.pantalla.timeStr)
        assertEquals(if (corre) b.reloj + resto else null, b.alarma)
    }

    @Test
    fun `corriendo, en pausa y parado`() = runBlocking {
        b.remoto(foco(RUNNING, 10 * MINUTO))
        queda(TimerMode.FOCUS, true, 15 * MINUTO, "15:00")
        assertEquals(foco(RUNNING, 10 * MINUTO), b.timer.syncState())

        b.reloj += MINUTO
        assertEquals(foco(RUNNING, 11 * MINUTO), b.timer.syncState())

        b.remoto(foco(PAUSED, 11 * MINUTO))
        queda(TimerMode.FOCUS, false, 14 * MINUTO, "14:00")
        b.reloj += 60 * MINUTO
        assertEquals(foco(PAUSED, 11 * MINUTO), b.timer.syncState())

        b.remoto(PARADO)
        queda(TimerMode.FOCUS, false, 25 * MINUTO, "25:00")
        assertEquals(PARADO, b.timer.syncState())
        assertFalse(b.pantalla.sessionActive)
    }

    @Test
    fun `parado ignora el modo y la duracion que lleguen`() = runBlocking {
        b.remoto(descanso(RUNNING, MINUTO))
        b.remoto(Estado(TimerMode.LONG_BREAK, Status.STOPPED, 3, 0))
        queda(TimerMode.FOCUS, false, 25 * MINUTO, "25:00")
    }

    @Test
    fun `al reanudar o acabar en el movil sigue desde ahi`() = runBlocking {
        b.remoto(foco(PAUSED, 10 * MINUTO))
        b.reloj += 60 * MINUTO
        b.pulsar()
        assertEquals(b.reloj + 15 * MINUTO, b.alarma)

        b.reloj += 15 * MINUTO
        assertTrue(b.acabar())
        assertEquals(TimerMode.SHORT_BREAK, b.pantalla.timerMode)
        assertEquals(5 * MINUTO, b.repositorio.time.value)
        assertNull(b.alarma)
    }

    @Test
    fun `el ciclo avanza hasta el modo que llega`() = runBlocking {
        b.remoto(descanso(RUNNING, 0))
        assertEquals(1, b.timer.cycles)
        b.remoto(foco(RUNNING, 0))
        assertEquals(2, b.timer.cycles)
        assertEquals(2, b.pantalla.currentFocusCount)
        b.remoto(foco(PAUSED, MINUTO))
        assertEquals(2, b.timer.cycles, "el mismo modo no mueve el ciclo")
        b.remoto(Estado(TimerMode.LONG_BREAK, RUNNING, 0, 15 * MINUTO))
        assertEquals(7, b.timer.cycles)
        assertEquals(TimerMode.FOCUS, b.pantalla.nextTimerMode)
        b.remoto(foco(RUNNING, 0))
        assertEquals(0, b.timer.cycles)
    }

    @Test
    fun `un descanso corto cabe en un tema de una sola fase`() = runBlocking {
        val corto = BancoDeTemporizador(sessionLength = 1)
        corto.remoto(descanso(RUNNING, MINUTO))
        assertEquals(descanso(RUNNING, MINUTO), corto.timer.syncState())
    }

    @Test
    fun `manda la duracion del otro equipo, solo en esa fase`() = runBlocking {
        val largo = Estado(TimerMode.FOCUS, RUNNING, 30 * MINUTO, 50 * MINUTO)
        b.remoto(largo)
        queda(TimerMode.FOCUS, true, 20 * MINUTO, "20:00")
        assertEquals(50 * MINUTO, b.pantalla.totalTime)

        b.reiniciar() // Android mata el proceso
        assertEquals(largo, b.timer.syncState())
        assertEquals(b.reloj + 20 * MINUTO, b.alarma)

        b.timer.resetTimer {}
        assertEquals(25 * MINUTO, b.repositorio.time.value)
        b.timer.undoReset()
        assertEquals(largo.copy(status = PAUSED), b.timer.syncState())

        b.saltar()
        b.saltar()
        assertEquals(25 * MINUTO, b.timer.syncState().duration)
    }

    @Test
    fun `una duracion remota no sobrevive a un cambio de tema`() = runBlocking {
        b.remoto(Estado(TimerMode.FOCUS, PAUSED, 0, 50 * MINUTO))
        b.repositorio.setTopic(b.tema.copy(id = 43, focusTime = 30 * MINUTO))
        b.pulsar()
        assertEquals(b.reloj + 30 * MINUTO, b.alarma)
    }

    @Test
    fun `mas tiempo que el que lleva encendido el movil`() = runBlocking {
        b.reloj = MINUTO
        b.remoto(foco(RUNNING, 10 * MINUTO))
        assertEquals(foco(RUNNING, 10 * MINUTO), b.timer.syncState())
        b.reiniciar()
        assertEquals(foco(RUNNING, 10 * MINUTO), b.timer.syncState())
    }

    @Test
    fun `una fase ya pasada de hora acaba en cuanto llega`() = runBlocking {
        b.remoto(foco(RUNNING, 40 * MINUTO))
        assertEquals(b.reloj, b.alarma)
        assertTrue(b.acabar())
    }

    /** Focus Timer no tiene foco infinito: para los demás dura 24 h. */
    @Test
    fun `un foco infinito va y vuelve`() = runBlocking {
        b.repositorio.timerState.value =
            b.pantalla.copy(infiniteFocus = true, totalTime = Long.MAX_VALUE)
        b.pulsar()
        b.reloj += 30 * MINUTO
        val e = b.timer.syncState()
        assertEquals(Estado(TimerMode.FOCUS, RUNNING, 30 * MINUTO, 24 * 60 * MINUTO), e)

        b.remoto(e.copy(status = PAUSED))
        assertTrue(b.pantalla.infiniteFocus)
        assertEquals("30:00", b.pantalla.timeStr)

        b.remoto(foco(RUNNING, 0))
        assertFalse(b.pantalla.infiniteFocus)
        assertEquals(b.reloj + 25 * MINUTO, b.alarma)
    }

    @Test
    fun `numeros absurdos no desbordan`() = runBlocking {
        b.remoto(Estado(TimerMode.SHORT_BREAK, RUNNING, Long.MAX_VALUE, Long.MAX_VALUE))
        assertEquals(b.reloj, b.alarma)
        b.remoto(Estado(TimerMode.FOCUS, RUNNING, Long.MAX_VALUE, Long.MAX_VALUE))
        assertNull(b.alarma)
        assertEquals(24 * 60 * MINUTO, b.timer.syncState().elapsed)
    }
}
