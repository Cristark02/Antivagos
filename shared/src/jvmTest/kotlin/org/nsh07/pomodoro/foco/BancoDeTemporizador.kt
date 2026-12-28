package org.nsh07.pomodoro.foco

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.data.Topic
import org.nsh07.pomodoro.data.TopicShape
import org.nsh07.pomodoro.service.FakePreferenceRepository
import org.nsh07.pomodoro.service.FakeStatRepository
import org.nsh07.pomodoro.service.FakeTimerStateStore
import org.nsh07.pomodoro.service.FakeTopicRepository
import org.nsh07.pomodoro.service.TimerManager
import kotlin.coroutines.CoroutineContext

/** Un [TimerManager] de verdad con reloj a mano, como el de TimerManagerTest de Tomato. */
class BancoDeTemporizador(sessionLength: Int = 4) {
    val tema = Topic(
        id = 42L, name = "Test", color = Color.White, shape = TopicShape.CIRCLE,
        focusTime = 25 * MINUTO, shortBreakTime = 5 * MINUTO, longBreakTime = 15 * MINUTO,
        sessionLength = sessionLength, autostartNextSession = false, dndEnabled = false
    )

    var reloj = 7L * 24 * 60 * MINUTO
    val estadisticas = FakeStatRepository()
    private val guardado = FakeTimerStateStore()
    lateinit var repositorio: StateRepository
        private set

    /** Cuándo despertará la alarma de fin, o null si no hay */
    var alarma: Long? = null
        private set
    lateinit var timer: TimerManager
        private set

    val pantalla get() = repositorio.timerState.value

    /** El bucle del temporizador nunca llega a ejecutarse */
    private val sinBucle = CoroutineScope(object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = Unit
    })

    init {
        reiniciar()
    }

    /** Lo que pasa cuando Android mata el proceso y lo vuelve a crear. */
    fun reiniciar() = runBlocking {
        repositorio = StateRepository(FakePreferenceRepository(tema.id), FakeTopicRepository(tema))
        withTimeout(5_000) {
            while (repositorio.currentTopic.value != tema || !repositorio.topicLoaded.value) yield()
        }
        alarma = null
        timer = TimerManager(repositorio, estadisticas, { reloj }, guardado) { alarma = it }
        withTimeout(5_000) { timer.awaitRestore() }
    }

    /** Reinicia el móvil: su reloj vuelve a empezar, tras estar [apagado] ese tiempo. */
    fun apagarYEncender(apagado: Long) {
        val alEncender = MINUTO / 2
        val sesion = guardado.load()
        val desfase = alEncender - reloj - apagado
        reloj = alEncender
        if (sesion != null) guardado.save(sesion.trasReinicio(desfase))
        reiniciar()
    }

    fun pulsar() = timer.toggleTimer(
        sinBucle, onPause = {}, onStart = {}, onTick = { _, _, _ -> }, onTimerExpired = {},
        onSkipComplete = {}, setDoNotDisturb = {}, onStateChanged = {}
    )

    suspend fun saltar() = timer.skipTimer({}, {}, {})

    suspend fun acabar() = timer.expireIntervalIfDue({}, {}, {})

    suspend fun remoto(e: Estado) = timer.applyRemote { e }
}
