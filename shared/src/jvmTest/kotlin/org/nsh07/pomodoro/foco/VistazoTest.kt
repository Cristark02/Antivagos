package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que se ve en la barra de tareas sale del mismo estado que el temporizador. */
class VistazoTest {
    private val banco = BancoDeTemporizador()
    private fun ahora() = vistazoDe(banco.pantalla, banco.repositorio.time.value)

    private fun comprobar(
        que: String, modo: TimerMode, tiempo: String, marcha: Boolean, etapas: List<Float>, icono: Progreso
    ) {
        val v = ahora()
        assertEquals(banco.pantalla.timeStr, v.tiempo, que)
        assertEquals(tiempo, v.tiempo, que)
        assertEquals(modo, v.modo, que)
        assertEquals(marcha, v.enMarcha, que)
        assertEquals(caraDe(banco.pantalla), v.cara, que)
        assertEquals(etapas.size, v.etapas.size, que)
        etapas.zip(v.etapas).forEach { (quiero, hay) -> assertEquals(quiero, hay, 0.001f, que) }
        assertEquals(icono, progresoDe(v), que)
    }

    @Test
    fun `en todos los modos, en marcha y en pausa`() = runBlocking {
        comprobar("parado", TimerMode.FOCUS, "25:00", false, listOf(0f, 0f, 0f, 0f), Progreso.Nada)
        for ((estado, marcha) in listOf(Status.RUNNING to true, Status.PAUSED to false)) {
            banco.timer.resetTimer {}
            banco.remoto(foco(estado, 5 * MINUTO))
            comprobar("foco $estado", TimerMode.FOCUS, "20:00", marcha, listOf(0.2f, 0f, 0f, 0f), Progreso.De(200, !marcha))
            banco.remoto(Estado(TimerMode.SHORT_BREAK, estado, MINUTO, 5 * MINUTO))
            comprobar("descanso $estado", TimerMode.SHORT_BREAK, "04:00", marcha, listOf(1f, 0f, 0f, 0f), Progreso.Nada)
            banco.remoto(foco(estado, 0))
            comprobar("otro foco $estado", TimerMode.FOCUS, "25:00", marcha, listOf(1f, 0f, 0f, 0f), Progreso.De(0, false).takeIf { marcha } ?: Progreso.Nada)
            banco.remoto(Estado(TimerMode.LONG_BREAK, estado, 3 * MINUTO, 15 * MINUTO))
            comprobar("largo $estado", TimerMode.LONG_BREAK, "12:00", marcha, listOf(1f, 1f, 1f, 1f), Progreso.Nada)
        }
    }

    @Test
    fun `al pulsar aqui tambien`() {
        banco.pulsar()
        assertTrue(ahora().enMarcha)
        banco.reloj += 10 * MINUTO
        banco.reiniciar() // la cuenta se lee del reloj
        assertEquals("15:00", ahora().tiempo)
        assertEquals(Progreso.De(400, false), progresoDe(ahora()))
    }

    @Test
    fun `el foco sin limite no llena nada`() = runBlocking {
        banco.remoto(Estado(TimerMode.FOCUS, Status.RUNNING, 5 * MINUTO, 24 * 60 * MINUTO))
        val v = ahora()
        assertEquals("05:00", v.tiempo)
        assertTrue(v.sinLimite)
        assertEquals(listOf(0f, 0f, 0f, 0f), v.etapas)
        assertEquals(Progreso.Nada, progresoDe(v))
    }

    @Test
    fun `nunca se sale de la raya`() {
        for (queda in listOf(-5_000L, 0L, 99 * MINUTO))
            assertTrue(vistazoDe(banco.pantalla, queda).etapas.all { it in 0f..1f })
        assertTrue(vistazoDe(banco.pantalla.copy(totalTime = 0), 0).etapas.all { it in 0f..1f })
    }

    @Test
    fun `los botones son los del momento`() = runBlocking {
        assertEquals(BotonesBarra.EMPEZAR, botonesDe(banco.pantalla))
        banco.remoto(foco(Status.RUNNING, MINUTO))
        assertEquals(BotonesBarra.PAUSAR, botonesDe(banco.pantalla))
        banco.remoto(foco(Status.PAUSED, MINUTO))
        assertEquals(BotonesBarra.SEGUIR, botonesDe(banco.pantalla))
        assertEquals(BotonesBarra.CALLAR, botonesDe(banco.pantalla.copy(alarmRinging = true)))
    }

    @Test
    fun `Windows acepta los iconos de los botones`() {
        if (currentOS != OS.WINDOWS) return
        for (lado in listOf(16, 24)) {
            val pausa = signoPng(BotonesBarra.PAUSAR.signo, lado, claro = false)
            assertFalse(pausa.contentEquals(signoPng(BotonesBarra.SEGUIR.signo, lado, claro = false)))
            val icono = iconoDe(pausa, lado)
            assertNotEquals(null, icono)
            soltarIcono(icono!!)
        }
        assertNull(iconoDe(byteArrayOf(1, 2, 3), 16))
    }
}
