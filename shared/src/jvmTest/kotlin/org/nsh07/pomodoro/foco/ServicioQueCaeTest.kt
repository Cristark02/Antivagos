package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El servicio se para, se reinicia o lo comparten dos usuarios de Windows, con la app abierta. */
class ServicioQueCaeTest {
    private var ahora = 0L
    private val servicio = ServicioFalso { ahora }
    private val enFoco = foco(Status.RUNNING, 0)

    /** Cada usuario tiene su app abierta. */
    private inner class Usuario(var estado: Estado = PARADO) {
        val guardia = Guardia(servicio::pedir, { ahora })
        val situacion get() = guardia.situacion.value
    }

    private fun pasa(ms: Long, vararg usuarios: Usuario) = runBlocking {
        repeat((ms / 500).toInt()) {
            ahora += 500
            servicio.repasar()
            usuarios.forEach { it.guardia.revisar(it.estado) }
        }
    }

    /** Cuánto tarda en pasar, repasando como la app. */
    private fun tarda(vararg usuarios: Usuario, que: () -> Boolean): Long {
        val desde = ahora
        while (!que() && ahora - desde < 60_000) pasa(500, *usuarios)
        return ahora - desde
    }

    @Test
    fun `si el servicio cae y vuelve durante un foco, bloquea otra vez en menos de 10 s`() {
        val yo = Usuario(enFoco)
        // Caiga cuando caiga respecto a la última señal, y tarde lo que tarde en volver
        for (cuando in 0..11_000L step 500) for (fuera in listOf(0L, 5_000L, 40_000L)) {
            pasa(20_000 + cuando, yo)
            servicio.caer()
            pasa(fuera, yo)
            if (fuera > 0) assertEquals(SituacionPc.SIN_SERVICIO, yo.situacion, "no se nota")
            servicio.volver()
            val tardado = tarda(yo) { servicio.bloqueado }
            assertTrue(tardado < 10_000, "cae a los $cuando, fuera $fuera: tarda $tardado")
            assertEquals(SituacionPc.BLOQUEANDO, yo.situacion)
        }
    }

    @Test
    fun `parado, se nota que no hay servicio y que ha vuelto`() {
        val yo = Usuario()
        pasa(1_000, yo)
        servicio.caer()
        assertTrue(tarda(yo) { yo.situacion == SituacionPc.SIN_SERVICIO } <= 10_000)
        servicio.volver()
        assertTrue(tarda(yo) { yo.situacion == SituacionPc.LISTO } <= 1_000)
        assertFalse(servicio.bloqueado)
    }

    @Test
    fun `con dos usuarios solo bloquea quien esta en foco, y al irse se limpia`() {
        val ana = Usuario()
        val luis = Usuario()
        pasa(60_000, ana, luis)
        assertFalse(servicio.bloqueado)

        ana.estado = enFoco
        assertTrue(tarda(ana, luis) { servicio.bloqueado } <= 1_000)
        pasa(60_000, ana, luis)
        assertTrue(servicio.bloqueado, "Luis, parado, no quita el bloqueo de Ana")

        // Luis hace un foco corto: al acabar el suyo, el de Ana sigue
        luis.estado = enFoco
        pasa(5_000, ana, luis)
        luis.estado = PARADO
        pasa(500, ana, luis)
        assertTrue(tarda(ana, luis) { servicio.bloqueado } <= 3_000, "el foco de Ana se queda sin bloqueo")
        pasa(60_000, ana, luis)
        assertTrue(servicio.bloqueado)

        // Ana cierra la sesión sin parar el foco
        assertTrue(tarda(luis) { !servicio.bloqueado } in 1..30_000)
        assertTrue(tarda(luis) { luis.situacion == SituacionPc.LISTO } <= 10_000)
        pasa(60_000, luis)
        assertFalse(servicio.bloqueado)
    }

    /** Lo mismo con el servicio de verdad, en una carpeta temporal y sin administrador. */
    @Test
    fun `el servicio de verdad cae, vuelve y atiende a dos usuarios`() {
        if (currentOS != OS.WINDOWS) return
        val carpeta = Files.createTempDirectory("av").toFile()
        val exe = File(carpeta, "servicio.exe")
        val compila = ProcessBuilder("go", "build", "-o", exe.path, "./windows")
            .directory(File("../foco/pc")).redirectErrorStream(true).start()
        val dice = compila.inputStream.bufferedReader().readText()
        assertEquals(0, compila.waitFor(), dice)
        val hosts = File(carpeta, "hosts").apply { writeText("127.0.0.1 localhost\r\n") }
        File("../foco/blocklist.json").copyTo(File(carpeta, "blocklist.json"))
        fun arrancar() = ProcessBuilder(exe.path, "probar", carpeta.path).redirectErrorStream(true).start()
            .also { assertEquals("listo", it.inputStream.bufferedReader().readLine()) }

        fun bloqueado() = "\n0.0.0.0 instagram.com\n" in hosts.readText()
        val deVerdad = ServicioWindows(File(carpeta, "servicio.sock"))
        val ana = Guardia(deVerdad::pedir, { ahora })
        val luis = Guardia(deVerdad::pedir, { ahora })
        fun revisar(guardia: Guardia, estado: Estado) = runBlocking { guardia.revisar(estado) }

        var proceso = arrancar()
        try {
            revisar(ana, enFoco)
            assertTrue(bloqueado())
            proceso.destroyForcibly().waitFor() // finalizado en el Administrador de tareas
            assertTrue(bloqueado(), "nadie ha limpiado")
            proceso = arrancar()
            assertFalse(bloqueado(), "al arrancar limpia")
            ahora += 3_000
            revisar(ana, enFoco)
            assertTrue(bloqueado(), "Ana sigue en foco")

            revisar(luis, enFoco)
            revisar(luis, PARADO)
            assertFalse(bloqueado())
            ahora += 3_000
            revisar(ana, enFoco)
            assertTrue(bloqueado())

            proceso.outputStream.close() // se para bien, como al actualizar
            assertTrue(proceso.waitFor(5, TimeUnit.SECONDS))
            assertFalse(bloqueado())
            ahora += 3_000
            revisar(ana, enFoco)
            assertEquals(SituacionPc.SIN_SERVICIO, ana.situacion.value)
            proceso = arrancar()
            revisar(ana, enFoco)
            assertEquals(SituacionPc.BLOQUEANDO, ana.situacion.value)
            assertTrue(bloqueado())
        } finally {
            proceso.destroyForcibly().waitFor()
            carpeta.deleteRecursively()
        }
    }
}
