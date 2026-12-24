package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.foco.Status.PAUSED
import org.nsh07.pomodoro.foco.Status.RUNNING
import kotlin.test.Test
import kotlin.test.assertEquals

/** Sincronizar no cuenta dos veces el mismo tiempo, ni el que este equipo no ha medido. */
class EstadisticasTest {
    private val b = BancoDeTemporizador()

    private suspend fun cuenta(foco: Long, descanso: Long = 0) {
        b.timer.saveTimeToDb()
        assertEquals(foco, b.estadisticas.focusTime, "foco")
        assertEquals(descanso, b.estadisticas.breakTime, "descanso")
    }

    @Test
    fun `recibir otra vez el mismo estado no suma`() = runBlocking {
        b.pulsar()
        b.reloj += 10 * MINUTO
        repeat(3) {
            b.remoto(foco(RUNNING, 10 * MINUTO))
            cuenta(10 * MINUTO)
        }
        b.reloj += 5 * MINUTO
        cuenta(15 * MINUTO)
    }

    @Test
    fun `una fase corregida hacia atras no suma mas que su duracion`() = runBlocking {
        b.pulsar()
        repeat(4) {
            b.reloj += 5 * MINUTO
            b.timer.saveTimeToDb()
            b.remoto(foco(RUNNING, (it + 1) * 5 * MINUTO - (it + 1) * 3 * SEGUNDO))
            b.timer.saveTimeToDb() // con menos tiempo que el ya guardado
        }
        b.reloj += 5 * MINUTO + 12 * SEGUNDO
        b.acabar()
        cuenta(25 * MINUTO)
    }

    /** El PC se pausó a los 10 min, pero el móvil no se enteró hasta los 15. */
    @Test
    fun `una pausa que llega tarde, sin guardar`() = runBlocking {
        b.pulsar()
        b.reloj += 15 * MINUTO
        b.remoto(foco(PAUSED, 10 * MINUTO))
        cuenta(10 * MINUTO)
        b.pulsar()
        b.reloj += 5 * MINUTO
        cuenta(15 * MINUTO)
    }

    @Test
    fun `una pausa que llega tarde, con el tiempo ya guardado`() = runBlocking {
        b.pulsar()
        b.reloj += 15 * MINUTO
        cuenta(15 * MINUTO)
        b.remoto(foco(PAUSED, 10 * MINUTO))
        b.pulsar()
        b.reloj += 5 * MINUTO
        cuenta(15 * MINUTO)
        b.reloj += 3 * MINUTO
        cuenta(18 * MINUTO)
    }

    @Test
    fun `entrar a media fase solo cuenta lo que mide este equipo`() = runBlocking {
        b.remoto(foco(RUNNING, 10 * MINUTO))
        cuenta(0)
        b.reloj += 5 * MINUTO
        cuenta(5 * MINUTO)
    }

    @Test
    fun `al cambiar de fase cada tiempo va a la suya`() = runBlocking {
        b.pulsar()
        b.reloj += 10 * MINUTO
        b.remoto(descanso(RUNNING, SEGUNDO))
        cuenta(10 * MINUTO)
        b.reloj += 2 * MINUTO
        cuenta(10 * MINUTO, 2 * MINUTO)
        b.remoto(PARADO)
        cuenta(10 * MINUTO, 2 * MINUTO)
        b.reloj += 60 * MINUTO
        cuenta(10 * MINUTO, 2 * MINUTO)
    }

    @Test
    fun `una fase mas larga que la del tema cuenta entera`() = runBlocking {
        b.pulsar()
        b.remoto(foco(RUNNING, 0).copy(duration = 50 * MINUTO))
        b.reloj += 50 * MINUTO
        b.acabar()
        cuenta(50 * MINUTO)
    }

    @Test
    fun `tampoco se repite si Android mata el proceso`() = runBlocking {
        b.pulsar()
        b.reloj += 15 * MINUTO
        b.timer.saveTimeToDb()
        b.remoto(foco(RUNNING, 10 * MINUTO))
        b.reiniciar()
        b.reloj += 7 * MINUTO
        cuenta(17 * MINUTO)
    }
}
