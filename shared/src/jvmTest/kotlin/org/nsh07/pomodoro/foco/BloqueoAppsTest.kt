package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val INSTAGRAM = "com.instagram.android"
private const val TIKTOK = "com.zhiliaoapp.musically"
private const val TELEFONO = "com.google.android.dialer"
private const val WHATSAPP = "com.whatsapp"

class BloqueoAppsTest {
    private val banco = BancoDeTemporizador()
    private val almacen = object : AlmacenApps {
        override var appsActivado = true
        override var apps: Set<String>? = null
    }
    private var instaladas = listOf(
        App(INSTAGRAM, "Instagram"), App(TIKTOK, "TikTok"), App(TELEFONO, "Teléfono"),
        App(WHATSAPP, "WhatsApp"), App("com.google.android.youtube", "YouTube"),
    )
    private var miradas = 0
    private val concedidos = mutableSetOf(Permiso.USO, Permiso.ENCIMA)
    private val apps by lazy {
        BloqueoApps(
            timer = banco.timer,
            lista = leerLista(File("../foco/blocklist.json").readText()),
            almacen = almacen,
            instaladas = { miradas++; instaladas },
            protegidas = { setOf(TELEFONO) },
            concedido = { it in concedidos },
        )
    }

    private fun tapando(): Set<String>? {
        apps.revisar()
        return apps.tapar.value
    }

    @Test
    fun `tapa en foco y en pausa, no en el descanso ni parado`() {
        assertNull(tapando())
        assertEquals(SituacionApps.LISTO, apps.situacion.value)
        banco.pulsar()
        assertEquals(setOf(INSTAGRAM, TIKTOK), tapando())
        assertEquals(SituacionApps.BLOQUEANDO, apps.situacion.value)
        banco.reloj += MINUTO
        banco.pulsar()
        assertEquals(setOf(INSTAGRAM, TIKTOK), tapando())
        runBlocking { banco.saltar() }
        assertNull(tapando())
        assertEquals(SituacionApps.LISTO, apps.situacion.value)
        runBlocking { banco.timer.resetTimer {} }
        assertNull(tapando())
    }

    @Test
    fun `sin activar no tapa ni mira que hay instalado`() {
        almacen.appsActivado = false
        banco.pulsar()
        assertNull(tapando())
        assertEquals(SituacionApps.APAGADO, apps.situacion.value)
        assertEquals(0, miradas)
    }

    @Test
    fun `si falta un permiso no tapa y lo dice, tambien si se quita a medio foco`() {
        concedidos.clear()
        almacen.appsActivado = false
        assertEquals(Permiso.USO, apps.activar(true))
        assertEquals(SituacionApps.SIN_USO, apps.situacion.value)
        concedidos += Permiso.USO
        assertEquals(Permiso.ENCIMA, apps.falta())
        apps.comprobar()
        assertEquals(SituacionApps.SIN_ENCIMA, apps.situacion.value)
        banco.pulsar()
        assertNull(tapando())
        concedidos += Permiso.ENCIMA
        apps.comprobar() // al volver de los ajustes de Android
        assertEquals(setOf(INSTAGRAM, TIKTOK), apps.tapar.value)
        assertNull(apps.falta())
        concedidos -= Permiso.USO
        apps.comprobar()
        assertNull(apps.tapar.value)
        assertEquals(SituacionApps.SIN_USO, apps.situacion.value)
        assertEquals(Status.RUNNING, banco.timer.syncState().status)
    }

    @Test
    fun `las protegidas no se bloquean aunque esten guardadas`() {
        almacen.apps = setOf(TIKTOK, TELEFONO)
        banco.pulsar()
        assertEquals(setOf(TIKTOK), tapando())
        assertFalse(apps.paraElegir().any { it.paquete == TELEFONO })
        runBlocking { banco.timer.resetTimer {} }
        apps.elegir(TELEFONO, true)
        assertFalse(TELEFONO in almacen.apps.orEmpty() && TELEFONO in apps.elegidas.value)
    }

    @Test
    fun `las conocidas vienen marcadas, tambien con otro nombre de paquete`() {
        instaladas = listOf(App("com.instafel.android", "Instagram"), App(WHATSAPP, "WhatsApp"))
        banco.pulsar()
        assertEquals(setOf("com.instafel.android"), tapando())
        assertNull(almacen.apps) // sin tocar: si luego se instala TikTok, también
        assertEquals("com.instafel.android", apps.paraElegir().first().paquete)
    }

    @Test
    fun `durante un foco se puede anadir una app, pero no quitarla ni apagar`() {
        banco.pulsar()
        tapando()
        assertTrue(apps.fijo.value)
        apps.elegir(TIKTOK, false)
        assertEquals(setOf(INSTAGRAM, TIKTOK), apps.tapar.value)
        assertNull(almacen.apps)
        apps.activar(false)
        assertTrue(almacen.appsActivado)
        apps.elegir(WHATSAPP, true)
        assertEquals(setOf(INSTAGRAM, TIKTOK, WHATSAPP), apps.tapar.value)
        runBlocking { banco.timer.resetTimer {} }
        apps.revisar()
        assertFalse(apps.fijo.value)
        apps.elegir(TIKTOK, false)
        assertEquals(setOf(INSTAGRAM, WHATSAPP), almacen.apps)
        apps.activar(false)
        assertFalse(almacen.appsActivado)
    }

    @Test
    fun `se puede activar a medio foco`() {
        almacen.appsActivado = false
        banco.pulsar()
        tapando()
        assertFalse(apps.fijo.value)
        assertNull(apps.activar(true))
        assertEquals(setOf(INSTAGRAM, TIKTOK), apps.tapar.value)
    }

    @Test
    fun `la pantalla del temporizador dice claro que las apps no se bloquean`() {
        fun lineas(s: Situacion, a: SituacionApps) =
            lineasDeEstado(s, a).map { texto(it.texto) to it.falta }
        assertEquals(1, lineas(Situacion.APAGADO, SituacionApps.APAGADO).size)
        assertEquals(1, lineas(Situacion.BLOQUEANDO, SituacionApps.BLOQUEANDO).size)
        for (falta in listOf(SituacionApps.SIN_USO, SituacionApps.SIN_ENCIMA)) {
            val (dicho, rojo) = lineas(Situacion.BLOQUEANDO, falta).last()
            assertTrue("apps no se bloquean" in dicho && rojo)
        }
        // Sin VPN, pero con las apps: no puede decir solo «apagado»
        assertTrue("apps" in lineas(Situacion.APAGADO, SituacionApps.BLOQUEANDO).single().first)
    }
}
