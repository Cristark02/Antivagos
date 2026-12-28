package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class AlmacenBloqueoFalso(
    override var activado: Boolean = true,
    override var servicios: Set<String>? = null,
) : AlmacenBloqueo

class BloqueoTest {
    private val banco = BancoDeTemporizador()
    private val lista = leerLista(File("../foco/blocklist.json").readText())
    private val almacen = AlmacenBloqueoFalso()
    private var permiso = true
    private var otraVpn = false
    private var arranca = true
    private var preguntas = 0
    private var arranques = 0
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val bloqueo by lazy {
        Bloqueo(
            timer = banco.timer,
            lista = lista,
            almacen = almacen,
            otraVpn = { otraVpn },
            permitido = { preguntas++; permiso },
            encender = { arranques++; arranca },
        )
    }

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    private val encendido get() = bloqueo.dominios.value != null
    private fun revisar(): Boolean {
        bloqueo.revisar()
        return encendido
    }

    @Test
    fun `la misma regla que en el PC`() {
        assertTrue(debeBloquear(foco(Status.RUNNING, 0)))
        assertTrue(debeBloquear(foco(Status.PAUSED, MINUTO)))
        assertFalse(debeBloquear(PARADO))
        assertFalse(debeBloquear(descanso(Status.RUNNING, 0)))
        assertFalse(debeBloquear(descanso(Status.PAUSED, 0)))
    }

    @Test
    fun `se enciende en foco y en pausa, y se apaga en el descanso y al parar`() = runBlocking {
        assertFalse(revisar())
        banco.pulsar()
        assertTrue(revisar())
        assertEquals(Situacion.BLOQUEANDO, bloqueo.situacion.value)
        banco.reloj += MINUTO
        banco.pulsar()
        assertTrue(revisar())
        assertEquals(1, arranques)
        banco.saltar()
        assertFalse(revisar())
        assertEquals(Situacion.LISTO, bloqueo.situacion.value)
        banco.saltar() // otro foco, sin empezar
        assertTrue(revisar())
        banco.timer.resetTimer {}
        assertFalse(revisar())
    }

    @Test
    fun `sigue solo al temporizador, venga el cambio de donde venga`() = runBlocking {
        bloqueo.arrancar(ambito)
        banco.pulsar()
        hasta("encendido al empezar") { encendido }
        banco.timer.resetTimer {} // en el mismo instante: la pantalla no cambia de hora
        hasta("apagado al parar") { !encendido }
        banco.remoto(foco(Status.RUNNING, MINUTO))
        hasta("encendido por el PC") { encendido }
        banco.reloj += 24 * MINUTO
        banco.acabar()
        hasta("apagado al acabar") { !encendido }
        banco.timer.undoReset()
        banco.remoto(PARADO)
        hasta("apagado por el PC") { !encendido }
    }

    @Test
    fun `al volver a crear el proceso a medio foco se enciende otra vez`() = runBlocking {
        banco.pulsar()
        banco.reiniciar()
        bloqueo.arrancar(ambito)
        hasta("encendido") { encendido }
    }

    @Test
    fun `sin activar no pregunta nada a Android`() {
        almacen.activado = false
        banco.pulsar()
        assertFalse(revisar())
        assertEquals(Situacion.APAGADO, bloqueo.situacion.value)
        assertEquals(0, preguntas)
    }

    @Test
    fun `con el permiso denegado el temporizador sigue y se avisa`() {
        permiso = false
        almacen.activado = false
        assertTrue(bloqueo.activar(true)) // falta el permiso: hay que explicarlo y pedirlo
        bloqueo.respuesta()
        assertEquals(Situacion.SIN_PERMISO, bloqueo.situacion.value)

        banco.pulsar()
        assertFalse(revisar())
        banco.reloj += MINUTO
        banco.pulsar()
        assertEquals(foco(Status.PAUSED, MINUTO), banco.timer.syncState())
        assertEquals(0, arranques)

        permiso = true // concedido después desde Ajustes
        bloqueo.respuesta()
        assertTrue(encendido)
    }

    @Test
    fun `si retiran la VPN a medio foco se apaga, se avisa y no se insiste`() = runBlocking {
        banco.pulsar()
        assertTrue(revisar())
        bloqueo.retirada()
        assertFalse(encendido)
        assertEquals(Situacion.RETIRADA, bloqueo.situacion.value)
        assertEquals(Status.RUNNING, banco.timer.syncState().status)
        assertFalse(revisar()) // aunque Android dijera que sí

        banco.saltar()
        assertFalse(revisar())
        banco.saltar()
        assertTrue(revisar()) // en el siguiente foco, otra vez
    }

    @Test
    fun `con otra VPN activa no se la quita`() {
        otraVpn = true
        banco.pulsar()
        assertFalse(revisar())
        assertEquals(Situacion.OTRA_VPN, bloqueo.situacion.value)
        // Preguntar por el permiso ya desconectaría la otra
        assertEquals(0, preguntas)
        otraVpn = false
        assertTrue(revisar())
    }

    @Test
    fun `si Android no deja arrancar el servicio se vuelve a probar`() {
        arranca = false
        banco.pulsar()
        assertFalse(revisar())
        assertEquals(Situacion.FALLO, bloqueo.situacion.value)
        arranca = true
        assertTrue(revisar())
    }

    @Test
    fun `durante el foco no se puede quitar ni cambiar de servicios`() {
        banco.pulsar()
        assertTrue(revisar())
        assertTrue(bloqueo.fijo.value)
        bloqueo.elegir("tiktok", false)
        bloqueo.activar(false)
        assertTrue("tiktok" in bloqueo.elegidos.value)
        assertNull(almacen.servicios)
        assertTrue(almacen.activado)
        assertTrue(encendido)
    }

    @Test
    fun `la lista trae los servicios activados y se puede cambiar`() {
        assertEquals(setOf("instagram", "tiktok", "x", "facebook", "reddit"), bloqueo.elegidos.value)
        bloqueo.elegir("tiktok", false)
        bloqueo.elegir("youtube", true)
        assertEquals(setOf("instagram", "x", "facebook", "reddit", "youtube"), almacen.servicios)

        banco.pulsar()
        assertTrue(revisar())
        val dominios = assertNotNull(bloqueo.dominios.value)
        assertTrue(estaBloqueado("m.youtube.com", dominios))
        assertFalse(estaBloqueado("tiktok.com", dominios))
        assertEquals("YouTube", lista.single { it.id == "youtube" }.nombre)
    }

    @Test
    fun `sin ningun servicio elegido no hace falta la VPN`() {
        almacen.servicios = emptySet()
        banco.pulsar()
        assertFalse(revisar())
        assertEquals(0, preguntas)
    }

    @Test
    fun `mirar Ajustes no enciende nada`() {
        permiso = false
        bloqueo.comprobar()
        assertEquals(Situacion.SIN_PERMISO, bloqueo.situacion.value)
        permiso = true
        bloqueo.comprobar()
        assertEquals(Situacion.LISTO, bloqueo.situacion.value)
        assertEquals(0, arranques)
    }

    private val mensaje
        get() = texto(textoDelBloqueo(bloqueo.situacion.value, bloqueo.respuestaVpn.value))

    @Test
    fun `permiso de VPN rechazado, cerrado y concedido se dicen distinto`() = runBlocking {
        permiso = false
        almacen.activado = false
        assertTrue(bloqueo.activar(true))
        assertTrue("Falta el permiso" in mensaje)

        bloqueo.rechazada() // «Ahora no» en la explicación de Foco
        val rechazado = mensaje
        assertTrue("ahora no" in rechazado && "el temporizador funciona" in rechazado)

        bloqueo.respuesta() // el aviso de Android se cierra sin aceptar
        val cerrado = mensaje
        assertTrue("se ha cerrado" in cerrado && "repetirlo" in cerrado)
        bloqueo.comprobar() // volver a Ajustes no borra la explicación
        assertEquals(cerrado, mensaje)

        permiso = true // se repite y se acepta
        bloqueo.respuesta()
        val concedido = mensaje
        assertTrue("La llave aparecerá cuando empieces un foco" in concedido)
        assertEquals(3, setOf(rechazado, cerrado, concedido).size)

        banco.pulsar()
        assertTrue(revisar())
        assertTrue("Bloqueando" in mensaje)
        banco.timer.resetTimer {}
        revisar()
        assertEquals("Se activa solo durante el foco", mensaje) // ya se ha visto la llave
    }

    @Test
    fun `lo que se respondio no tapa otro problema`() {
        permiso = false
        bloqueo.respuesta()
        otraVpn = true
        bloqueo.comprobar()
        assertTrue("otra VPN" in mensaje)
        bloqueo.respuesta()
        otraVpn = false
        permiso = true
        bloqueo.comprobar()
        assertEquals("Se activa solo durante el foco", mensaje)
        bloqueo.activar(false)
        assertEquals("Apagado", mensaje)
    }
}
