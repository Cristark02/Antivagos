package org.nsh07.pomodoro.foco

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.service.FakePreferenceRepository
import org.nsh07.pomodoro.service.FakeStatRepository
import org.nsh07.pomodoro.service.FakeTopicRepository
import org.nsh07.pomodoro.service.PersistedTimerState
import org.nsh07.pomodoro.service.TimerManager
import org.nsh07.pomodoro.service.TimerStateStore
import org.nsh07.pomodoro.timer.DesktopTimerHelper
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lo que pasa aquí y lo que llega de otro equipo, a la vez. */
class ChoquesTest {
    private val tema = BancoDeTemporizador().tema.copy(autostartNextSession = true)
    @Volatile
    private var reloj = 90 * MINUTO
    private val estadisticas = FakeStatRepository()

    private inner class App(guardado: TimerStateStore = TimerStateStore.None) {
        val repositorio = StateRepository(FakePreferenceRepository(tema.id), FakeTopicRepository(tema))
        val timer = TimerManager(repositorio, estadisticas, { reloj }, guardado)
        val ayudante = DesktopTimerHelper(timer, repositorio)
        val pantalla get() = repositorio.timerState.value

        suspend fun lista() = apply {
            hasta("tema") { repositorio.currentTopic.value == tema && repositorio.topicLoaded.value }
            timer.awaitRestore()
            repositorio.settingsState.update { it.copy(alarmEnabled = false) } // sin ruido
        }

        suspend fun remoto(e: Estado) {
            timer.applyRemote { e }
            ayudante.aplicarRemoto()
        }

        suspend fun acabarFoco() {
            ayudante.onAction(TimerAction.ToggleTimer)
            hasta("empieza") { pantalla.timerRunning }
            reloj += 26 * MINUTO
            hasta("alarma") { pantalla.alarmRinging }
        }
    }

    @Test
    fun `callar la alarma no pausa el descanso que ya ha empezado otro equipo`() = runBlocking {
        val app = App().lista()
        app.acabarFoco()
        app.remoto(descanso(Status.RUNNING, 0))
        assertFalse(app.pantalla.alarmRinging)
        app.ayudante.onAction(TimerAction.StopAlarm) // el botón, pulsado a la vez
        delay(100)
        assertEquals(descanso(Status.RUNNING, 0), app.timer.syncState())
    }

    @Test
    fun `callar la alarma empieza lo siguiente si nadie lo ha hecho`() = runBlocking {
        val app = App().lista()
        app.acabarFoco()
        app.ayudante.onAction(TimerAction.StopAlarm)
        hasta("empieza el descanso") { app.timer.syncState() == descanso(Status.RUNNING, 0) }
        app.remoto(PARADO)
    }

    /** La alarma suena un instante antes de que la fase acabe de cerrarse. */
    @Test
    fun `callar la alarma nada mas sonar tambien empieza lo siguiente`() = runBlocking {
        val cerrando = CountDownLatch(1)
        val parar = AtomicBoolean()
        val app = App(object : TimerStateStore {
            override fun load(): PersistedTimerState? = null
            override fun save(state: PersistedTimerState) {
                if (parar.get()) cerrando.await()
            }
        }).lista()
        app.ayudante.onAction(TimerAction.ToggleTimer)
        hasta("empieza") { app.pantalla.timerRunning }
        parar.set(true)
        reloj += 26 * MINUTO
        hasta("alarma") { app.pantalla.alarmRinging }
        app.ayudante.onAction(TimerAction.StopAlarm)
        parar.set(false)
        cerrando.countDown()
        hasta("empieza el descanso") { app.timer.syncState() == descanso(Status.RUNNING, 0) }
        app.remoto(PARADO)
    }

    @Test
    fun `el fin de una fase a la vez que un cambio remoto acaba en lo que dice el remoto`() = runBlocking {
        val app = App().lista()
        repeat(100) { i ->
            app.remoto(foco(Status.RUNNING, 25 * MINUTO - 5)) // a punto de acabar
            val remoto = async(Dispatchers.IO) { delay(i % 10L); app.remoto(descanso(Status.RUNNING, MINUTO)) }
            reloj += 10
            remoto.await()
            delay(5)
            assertEquals(TimerMode.SHORT_BREAK to true, app.pantalla.run { timerMode to timerRunning }, "vez $i")
            assertFalse(app.pantalla.alarmRinging, "vez $i: sigue sonando")
        }
        app.remoto(PARADO)
    }

    @Test
    fun `la cuenta usa la duracion del otro equipo, no la de aqui`() = runBlocking {
        val app = App().lista()
        app.remoto(Estado(TimerMode.FOCUS, Status.RUNNING, 30 * MINUTO, 50 * MINUTO))
        assertEquals("20:00", app.pantalla.timeStr)
        assertEquals(50 * MINUTO, app.pantalla.totalTime)
        assertFalse(app.pantalla.alarmRinging)
        app.remoto(PARADO)
        assertEquals("25:00", app.pantalla.timeStr)
    }

    /** Pulsar nada más abrir la app no puede pisar el foco que se está recuperando. */
    @Test
    fun `lo que se pulsa antes de recuperar la sesion espera`() = runBlocking {
        val leer = CountDownLatch(1)
        val guardados = AtomicInteger()
        val app = App(object : TimerStateStore {
            override fun load(): PersistedTimerState {
                leer.await()
                return PersistedTimerState(0, reloj - 10 * MINUTO, 0, 0, 10 * MINUTO, true, false, 0, true)
            }

            override fun save(state: PersistedTimerState) {
                guardados.incrementAndGet()
            }
        })
        app.ayudante.onAction(TimerAction.SkipTimer(true))
        delay(100)
        leer.countDown()
        hasta("salta el foco recuperado") { guardados.get() > 0 }
        hasta("al descanso, en marcha") { app.pantalla.run { timerMode == TimerMode.SHORT_BREAK && timerRunning } }
        assertTrue(app.timer.cycles == 1)
        app.lista().remoto(PARADO)
    }
}
