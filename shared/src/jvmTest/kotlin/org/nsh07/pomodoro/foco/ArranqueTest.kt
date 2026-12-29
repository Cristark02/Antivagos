package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El móvil se reinicia y nadie abre la app. */
class ArranqueTest {
    private val banco = BancoDeTemporizador()
    private val almacen = object : Almacen, AlmacenBloqueo {
        override var codigo: String? = null
        override val id = "movil-1"
        override var rev = 0L
        override var avisosExplicados = true
        override var activado = true
        override var servicios: Set<String>? = null
    }
    private var redLocal = true
    private val hecho = CopyOnWriteArrayList<String>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var control: Control
    private lateinit var bloqueo: Bloqueo

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    private fun reiniciarMovil(apagado: Long = 2 * MINUTO) = runBlocking {
        banco.apagarYEncender(apagado)
        control = Control(
            timer = banco.timer,
            almacen = almacen,
            concedido = { it != Permiso.RED_LOCAL || redLocal },
            abrir = { RedFalsa() },
            escuchar = { hecho += "escuchar $it" },
            alAplicar = {},
            ahora = { System.nanoTime() / 1_000_000 },
            ambito = ambito,
        )
        bloqueo = Bloqueo(
            timer = banco.timer,
            lista = leerLista(File("../foco/blocklist.json").readText()),
            almacen = almacen,
            otraVpn = { false },
            permitido = { true },
            encender = { hecho.add("bloquear") },
        )
        alArrancar(banco.timer, control, bloqueo) { hecho += "mostrar" }
    }

    @Test
    fun `emparejado vuelve a escuchar`() {
        almacen.codigo = "ABCD-EFGH-IJKL-2345"
        reiniciarMovil()
        assertEquals(listOf("escuchar true"), hecho.toList())
        assertNull(control.pantalla.value)
    }

    @Test
    fun `sin emparejar, o sin permiso de red local, no hace nada`() {
        reiniciarMovil()
        almacen.codigo = "ABCD-EFGH-IJKL-2345"
        redLocal = false
        reiniciarMovil()
        assertEquals(emptyList(), hecho.toList())
        assertNull(control.pantalla.value)
        assertNull(banco.alarma)
    }

    @Test
    fun `un foco a medias sigue donde toca y recupera el bloqueo`() = runBlocking {
        banco.pulsar()
        banco.reloj += 10 * MINUTO
        banco.timer.saveTimeToDb() // con la cuenta en marcha se guarda cada minuto
        reiniciarMovil(apagado = 2 * MINUTO)

        assertEquals(foco(Status.RUNNING, 12 * MINUTO), banco.timer.syncState())
        assertNotNull(bloqueo.dominios.value)
        assertEquals(listOf("bloquear", "mostrar"), hecho.toList())
        assertEquals(banco.reloj + 13 * MINUTO, banco.alarma)

        banco.reloj += 13 * MINUTO
        assertTrue(banco.acabar())
        bloqueo.revisar()
        assertNull(bloqueo.dominios.value)
        assertEquals(23 * MINUTO, banco.estadisticas.focusTime) // sin los 2 apagado
    }

    @Test
    fun `en las estadisticas, lo que no se sabe si fue apagado no cuenta`() = runBlocking {
        banco.pulsar()
        banco.reloj += 10 * MINUTO
        banco.timer.saveTimeToDb()
        banco.reloj += MINUTO / 2 // sin guardar aún
        reiniciarMovil(apagado = 5 * MINUTO)
        banco.timer.saveTimeToDb()
        assertEquals(10 * MINUTO, banco.estadisticas.focusTime)

        // Otro reinicio, y lo de después sí cuenta
        banco.reloj += MINUTO
        banco.timer.saveTimeToDb()
        reiniciarMovil(apagado = 3 * MINUTO)
        banco.reloj += MINUTO
        banco.timer.saveTimeToDb()
        assertEquals(12 * MINUTO, banco.estadisticas.focusTime)
    }

    @Test
    fun `lo hecho antes de una pausa cuenta aunque se reinicie en pausa`() = runBlocking {
        banco.pulsar()
        banco.reloj += 10 * MINUTO
        banco.pulsar()
        reiniciarMovil(apagado = 60 * MINUTO)
        banco.pulsar()
        banco.reloj += MINUTO
        banco.timer.saveTimeToDb()
        assertEquals(11 * MINUTO, banco.estadisticas.focusTime)
    }

    @Test
    fun `emparejado y a medio foco, el servicio que escucha ya ensena la cuenta`() {
        almacen.codigo = "ABCD-EFGH-IJKL-2345"
        banco.pulsar()
        reiniciarMovil()
        assertEquals(setOf("escuchar true", "bloquear"), hecho.toSet())
    }

    @Test
    fun `un foco en pausa sigue en pausa y bloqueando`() {
        banco.pulsar()
        banco.reloj += 10 * MINUTO
        banco.pulsar()
        banco.reloj += MINUTO
        reiniciarMovil(apagado = 60 * MINUTO)
        assertEquals(foco(Status.PAUSED, 10 * MINUTO), banco.timer.syncState())
        assertNotNull(bloqueo.dominios.value)
        assertNull(banco.alarma)
    }

    @Test
    fun `lo que acabo con el movil apagado no suena ni bloquea`() {
        banco.pulsar()
        banco.reloj += 10 * MINUTO
        reiniciarMovil(apagado = 60 * MINUTO)
        assertEquals(PARADO, banco.timer.syncState())
        assertNull(banco.alarma)
        assertEquals(emptyList(), hecho.toList())
    }

    @Test
    fun `un foco sin fin no cuenta la noche entera`() {
        banco.repositorio.timerState.update { it.copy(infiniteFocus = true) }
        banco.pulsar()
        reiniciarMovil(apagado = 8 * 60 * MINUTO)
        assertEquals(PARADO, banco.timer.syncState())
        assertEquals(emptyList(), hecho.toList())
    }

    @Test
    fun `solo Android puede avisar al receptor`() {
        val receptor = File("../androidApp/src/main/AndroidManifest.xml").readText()
            .substringAfter(".foco.AlEncender\"", "").substringBefore("</receiver>")
        assertTrue("android:exported=\"false\"" in receptor)
        assertTrue("android.intent.action.BOOT_COMPLETED" in receptor)
        assertTrue("android.intent.action.MY_PACKAGE_REPLACED" in receptor)
    }
}
