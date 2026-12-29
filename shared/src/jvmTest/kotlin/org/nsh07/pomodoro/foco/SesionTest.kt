package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.service.FakePreferenceRepository
import org.nsh07.pomodoro.service.FakeStatRepository
import org.nsh07.pomodoro.service.FakeTopicRepository
import org.nsh07.pomodoro.service.TimerManager
import org.nsh07.pomodoro.timer.DesktopTimerHelper
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El PC se reinicia, o la app se cierra, con un foco a medias. */
class SesionTest {
    private val carpeta = Files.createTempDirectory("antivagos").toFile()
    private val fichero = File(carpeta, "sesion.properties")
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tema = BancoDeTemporizador().tema
    private val estadisticas = FakeStatRepository()
    private var pared = 1_800_000_000_000L
    private var reloj = 90 * MINUTO
    private val almacen = AlmacenEscritorio(File(carpeta, "foco.properties"))
    private val servicio = ServicioFalso { reloj }
    private val red = RedFalsa()
    private lateinit var repositorio: StateRepository
    private lateinit var timer: TimerManager
    private lateinit var ayudante: DesktopTimerHelper

    init {
        abrir()
    }

    @AfterTest
    fun parar() {
        runBlocking { ambito.coroutineContext.job.cancelAndJoin() }
        carpeta.deleteRecursively()
    }

    private fun abrir() = runBlocking {
        repositorio = StateRepository(FakePreferenceRepository(tema.id), FakeTopicRepository(tema))
        hasta("tema") { repositorio.currentTopic.value == tema && repositorio.topicLoaded.value }
        timer = TimerManager(repositorio, estadisticas, { reloj }, AlmacenSesion(fichero, { reloj }, { pared }))
        ayudante = DesktopTimerHelper(timer, repositorio)
        withTimeout(5_000) { timer.awaitRestore() }
    }

    private fun pasa(ms: Long) {
        reloj += ms
        pared += ms
    }

    /** Se apaga y se enciende: el reloj vuelve a empezar. */
    private fun reiniciarPc(apagado: Long) {
        pared += apagado
        reloj = MINUTO / 2
        abrir()
    }

    private fun arrancarApp() = Escritorio(
        timer = timer, almacen = almacen, abrir = { red }, salida = { "192.168.1.20" },
        guardia = Guardia(servicio::pedir, { reloj }), servicios = ServiciosPc(carpeta) { "ok" },
        alAplicar = ayudante::aplicarRemoto, ambito = ambito,
    ).also { it.arrancar() }

    /** Sin bucle: el de una app ya cerrada seguiría contando en el test. */
    private val sinBucle = CoroutineScope(object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = Unit
    })

    private fun pulsar() = timer.toggleTimer(sinBucle, {}, {}, { _, _, _ -> }, {}, {}, {}, {})

    private fun empezar() {
        pulsar()
        assertEquals(Status.RUNNING, timer.syncState().status)
    }

    @Test
    fun `tras reiniciar el PC el foco sigue, bloquea y no cuenta el tiempo apagado`() = runBlocking {
        empezar()
        pasa(10 * MINUTO)
        timer.saveTimeToDb() // con la cuenta en marcha se guarda cada minuto
        reiniciarPc(apagado = 3 * MINUTO)
        assertEquals(foco(Status.RUNNING, 13 * MINUTO), timer.syncState())

        arrancarApp()
        hasta("bloquea") { servicio.bloqueado }
        pasa(2 * MINUTO)
        hasta("la cuenta avanza sola") { repositorio.timerState.value.timeStr == "10:00" }
        timer.saveTimeToDb()
        assertEquals(12 * MINUTO, estadisticas.focusTime)

        pasa(11 * MINUTO)
        hasta("y acaba, con su alarma") { repositorio.timerState.value.alarmRinging }
        hasta("desbloquea") { !servicio.bloqueado }
        assertEquals(22 * MINUTO, estadisticas.focusTime)
        ayudante.aplicarRemoto() // que no se quede sonando
    }

    @Test
    fun `cerrar la app y abrirla sin reiniciar es lo mismo`() = runBlocking {
        empezar()
        pasa(10 * MINUTO)
        timer.saveTimeToDb()
        pasa(5 * MINUTO)
        abrir()
        assertEquals(foco(Status.RUNNING, 15 * MINUTO), timer.syncState())
        timer.saveTimeToDb()
        assertEquals(10 * MINUTO, estadisticas.focusTime)
    }

    @Test
    fun `lo que acabo con el PC apagado no suena ni bloquea`() = runBlocking {
        empezar()
        pasa(10 * MINUTO)
        reiniciarPc(apagado = 60 * MINUTO)
        assertEquals(PARADO, timer.syncState())
        arrancarApp()
        pasa(MINUTO)
        delay(700)
        assertFalse(servicio.bloqueado)
        assertFalse(repositorio.timerState.value.alarmRinging)
    }

    @Test
    fun `una pausa sigue en pausa, y parado sigue parado`() = runBlocking {
        empezar()
        pasa(10 * MINUTO)
        pulsar()
        reiniciarPc(apagado = 8 * 60 * MINUTO)
        assertEquals(foco(Status.PAUSED, 10 * MINUTO), timer.syncState())
        timer.resetTimer {}
        reiniciarPc(apagado = MINUTO)
        assertEquals(PARADO, timer.syncState())
    }

    @Test
    fun `si el movil lo tiene en marcha, sigue por donde vaya el movil`() = runBlocking {
        almacen.codigo = CLAVE
        almacen.rev = 4
        empezar()
        pasa(10 * MINUTO)
        reiniciarPc(apagado = 60 * MINUTO) // aquí ya habría acabado
        val app = arrancarApp()
        hasta("saluda") { "hello" in red.tipos() }
        red.llega(mensajeDe(6, "movil-1", foco(Status.RUNNING, 20 * MINUTO)))
        hasta("lo sigue") { timer.syncState().run { status == Status.RUNNING && elapsed - 20 * MINUTO in 0..5_000 } }
        hasta("y bloquea") { app.situacion.value == SituacionPc.BLOQUEANDO }
        hasta("con su número") { almacen.rev == 6L }
        assertTrue("state" !in red.tipos(), "no manda el suyo")
        timer.saveTimeToDb()
        assertEquals(0, estadisticas.focusTime)
    }

    @Test
    fun `si cambian la hora mientras esta apagado no se rompe`() = runBlocking {
        empezar()
        pasa(10 * MINUTO)
        timer.saveTimeToDb()
        reiniciarPc(apagado = -24 * 60 * MINUTO) // el reloj de pared va por detrás
        assertEquals(foco(Status.RUNNING, 10 * MINUTO), timer.syncState())
    }

    @Test
    fun `un fichero roto o absurdo es como si no estuviera`() = runBlocking {
        empezar()
        pasa(MINUTO)
        timer.saveTimeToDb()
        val bueno = fichero.readText()
        for (malo in listOf(
            "", "x=\\uZZZZ", bueno.lines().drop(4).joinToString("\n"),
            bueno.replace(Regex("=\\d+"), "=9999999999999999999999"),
            bueno.replace(Regex("(remota|guardado)=\\d+"), "$1=-5"),
        )) {
            fichero.writeText(malo)
            abrir()
            assertEquals(PARADO, timer.syncState(), malo)
        }
        fichero.delete()
        fichero.mkdir() // tampoco se puede guardar: el temporizador funciona igual
        File(fichero, "algo").writeText("")
        abrir()
        empezar()
        assertEquals(Status.RUNNING, timer.syncState().status)
    }
}
