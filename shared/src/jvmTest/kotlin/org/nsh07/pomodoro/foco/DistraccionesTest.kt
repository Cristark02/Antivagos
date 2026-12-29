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
private const val YOUTUBE = "com.google.android.youtube"
private const val JUEGO = "com.ejemplo.juego"

/** Webs y apps, con un solo interruptor y una sola lista de redes. */
class DistraccionesTest {
    private val banco = BancoDeTemporizador()
    private val almacen = object : AlmacenBloqueo, AlmacenApps {
        override var activado = false
        override var servicios: Set<String>? = null
        override var appsActivado = false
        override var apps: Set<String>? = null
    }
    private var instaladas = listOf(
        App(INSTAGRAM, "Instagram"), App(YOUTUBE, "YouTube"), App(JUEGO, "Juego")
    )
    private val concedidos = Permiso.entries.toMutableSet()
    private val lista = leerLista(File("../foco/blocklist.json").readText())
    private val bloqueo by lazy {
        Bloqueo(
            timer = banco.timer, lista = lista, almacen = almacen, otraVpn = { false },
            permitido = { Permiso.VPN in concedidos }, encender = { true },
        )
    }
    private val apps by lazy {
        BloqueoApps(
            timer = banco.timer, lista = lista, almacen = almacen, instaladas = { instaladas },
            protegidas = { emptySet() }, concedido = { it in concedidos },
            redes = { bloqueo.elegidos.value },
        )
    }
    private val todo by lazy { Distracciones(bloqueo, apps) }

    private fun revisar() {
        bloqueo.revisar()
        apps.revisar()
    }

    private fun encendido() {
        almacen.activado = true
        almacen.appsActivado = true
    }

    @Test
    fun `un interruptor enciende y apaga las dos cosas`() {
        assertNull(todo.activar(true))
        assertTrue(almacen.activado && almacen.appsActivado)
        assertNull(todo.activar(false))
        assertFalse(almacen.activado || almacen.appsActivado)
    }

    @Test
    fun `los permisos se piden uno tras otro, y decir que no a uno no para los demas`() {
        concedidos.clear()
        assertEquals(Permiso.VPN, todo.activar(true))
        bloqueo.rechazada()
        assertEquals(Permiso.USO, todo.faltaParaApps())
        concedidos += Permiso.USO
        assertEquals(Permiso.ENCIMA, todo.faltaParaApps())
        concedidos += Permiso.ENCIMA
        assertNull(todo.faltaParaApps())
        banco.pulsar()
        revisar()
        assertNull(bloqueo.dominios.value)
        assertEquals(setOf(INSTAGRAM), apps.tapar.value)
    }

    @Test
    fun `marcar una red vale para su web y su app`() {
        encendido()
        todo.elegirRed("youtube", true)
        todo.elegirRed("instagram", false)
        banco.pulsar()
        revisar()
        assertEquals(setOf(YOUTUBE), apps.tapar.value)
        assertTrue("youtube.com" in bloqueo.dominios.value!!)
        assertFalse("instagram.com" in bloqueo.dominios.value!!)
    }

    @Test
    fun `una red marcada incluye su app aunque se instale despues`() {
        encendido()
        almacen.apps = setOf(INSTAGRAM)
        instaladas = instaladas + App(TIKTOK, "TikTok")
        banco.pulsar()
        revisar()
        assertEquals(setOf(INSTAGRAM, TIKTOK), apps.tapar.value)
    }

    @Test
    fun `lo elegido antes de juntarlos se sigue bloqueando y se puede quitar`() {
        encendido()
        almacen.apps = setOf(INSTAGRAM, YOUTUBE, JUEGO) // YouTube, solo la app
        banco.pulsar()
        revisar()
        assertEquals(setOf(INSTAGRAM, YOUTUBE, JUEGO), apps.tapar.value)
        assertEquals(setOf(YOUTUBE, JUEGO), apps.otras().map { it.paquete }.toSet())
        runBlocking { banco.timer.resetTimer {} }
        revisar()
        apps.elegir(YOUTUBE, false)
        todo.elegirRed("instagram", false)
        assertEquals(setOf(JUEGO), almacen.apps)
        assertEquals(setOf(JUEGO), apps.elegidas.value)
    }

    @Test
    fun `en otras apps no salen las redes`() {
        encendido()
        assertEquals(listOf(JUEGO), apps.otras().map { it.paquete })
        apps.elegir(JUEGO, true)
        assertEquals(setOf(JUEGO), almacen.apps)
        assertEquals(setOf(INSTAGRAM, JUEGO), apps.elegidas.value)
    }

    @Test
    fun `durante el foco se pueden anadir apps pero no quitar redes ni apagar`() {
        encendido()
        almacen.activado = false // aunque solo funcione la mitad
        banco.pulsar()
        revisar()
        todo.elegirRed("instagram", false)
        todo.activar(false)
        apps.elegir(JUEGO, true)
        assertEquals(setOf(INSTAGRAM, JUEGO), apps.tapar.value)
        assertTrue("instagram" in bloqueo.elegidos.value)
        assertTrue(almacen.appsActivado)
    }

    @Test
    fun `encender la mitad que falta no toca la que ya bloquea`() {
        almacen.activado = true
        banco.pulsar()
        revisar()
        assertEquals(Situacion.BLOQUEANDO, bloqueo.situacion.value)
        assertNull(todo.activar(true))
        assertEquals(Situacion.BLOQUEANDO, bloqueo.situacion.value)
        assertEquals(SituacionApps.BLOQUEANDO, apps.situacion.value)
    }

    @Test
    fun `se dice que mitad no se bloquea, y nunca que todo va bien si no va`() {
        fun de(webs: Situacion, apps: SituacionApps) = resumen(webs, null, apps)
        with(de(Situacion.APAGADO, SituacionApps.APAGADO)) { assertTrue(webs == null && apps == null) }
        with(de(Situacion.LISTO, SituacionApps.LISTO)) { assertTrue(webs == null && apps == null) }
        with(de(Situacion.BLOQUEANDO, SituacionApps.SIN_USO)) {
            assertNull(webs)
            assertEquals(textoDeLasApps(SituacionApps.SIN_USO), apps)
        }
        with(de(Situacion.APAGADO, SituacionApps.LISTO)) { assertTrue(webs != null && apps == null) }
        with(de(Situacion.LISTO, SituacionApps.APAGADO)) { assertTrue(webs == null && apps != null) }
        val nada = de(Situacion.OTRA_VPN, SituacionApps.SIN_ENCIMA)
        assertTrue(nada.webs != null && nada.apps != null)
        assertTrue("no se bloquea nada" in texto(nada.general))
    }
}
