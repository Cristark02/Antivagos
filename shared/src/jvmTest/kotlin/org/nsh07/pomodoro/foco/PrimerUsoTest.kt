package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrimerUsoTest {
    private val almacen = object : Almacen, AlmacenPrimerUso {
        override var codigo: String? = null
        override val id = "movil-1"
        override var rev = 0L
        override var avisosExplicados = false
        override var primerUsoVisto = false
    }
    private var configurado = false
    private val banco = BancoDeTemporizador()
    private val pedidos = mutableListOf<Any>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val control = Control(
        timer = banco.timer,
        almacen = almacen,
        concedido = { false },
        abrir = { RedFalsa().also { pedidos += it } },
        escuchar = { pedidos += it },
        alAplicar = {},
        ahora = { System.nanoTime() / 1_000_000 },
        ambito = ambito,
    )

    private fun abrirApp() = PrimerUso(almacen) { configurado }

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    @Test
    fun `se puede saltar entero y el temporizador funciona`() = runBlocking {
        control.arrancar()
        val primerUso = abrirApp()
        assertEquals(Paso.QUE_HACE, primerUso.paso.value)
        primerUso.saltar()
        assertNull(primerUso.paso.value)
        assertNull(abrirApp().paso.value) // ni vuelve a salir

        assertNull(control.pantalla.value)
        assertEquals(emptyList(), pedidos.toList())
        banco.pulsar()
        assertEquals(Status.RUNNING, banco.timer.syncState().status)
        banco.reloj += 25 * MINUTO
        assertTrue(banco.acabar())
        assertEquals(25 * MINUTO, banco.estadisticas.focusTime)
    }

    @Test
    fun `pasar los cuatro pasos sin aceptar nada tampoco pide permisos`() {
        val primerUso = abrirApp()
        val vistos = generateSequence { primerUso.paso.value?.also { primerUso.siguiente() } }.take(9)
        assertEquals(listOf(Paso.QUE_HACE, Paso.EMPAREJAR, Paso.EMPEZAR, Paso.BLOQUEAR), vistos.toList())
        assertTrue(almacen.primerUsoVisto)
        assertNull(control.pantalla.value)
        assertFalse(almacen.avisosExplicados) // se explicarán al empezar el primer pomodoro
    }

    @Test
    fun `atras vuelve al paso anterior, y en el primero sale`() {
        val primerUso = abrirApp()
        primerUso.siguiente()
        primerUso.anterior()
        assertEquals(Paso.QUE_HACE, primerUso.paso.value)
        assertFalse(almacen.primerUsoVisto) // a medias: si se cierra la app, vuelve a salir
        primerUso.anterior()
        assertNull(primerUso.paso.value)
        assertTrue(almacen.primerUsoVisto)
    }

    @Test
    fun `se repite desde Ajustes`() {
        almacen.primerUsoVisto = true
        val primerUso = abrirApp()
        assertNull(primerUso.paso.value)
        primerUso.repetir()
        assertEquals(Paso.QUE_HACE, primerUso.paso.value)
    }

    @Test
    fun `no sale a quien ya usaba Foco`() {
        configurado = true
        assertNull(abrirApp().paso.value)
        configurado = false // si luego desempareja, tampoco
        assertNull(abrirApp().paso.value)
    }

    @Test
    fun `los avisos explicados en su paso no se repiten al empezar`() {
        control.pedir(Permiso.AVISOS)
        control.rechazar()
        control.alEmpezarPomodoro()
        assertNull(control.pantalla.value)
    }
}
