package org.nsh07.pomodoro.foco

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Como los de Go para bloqueo.Guardia. */
class GuardiaTest {
    private var ahora = 0L
    private val ordenes = mutableListOf<String>()
    private var responde: (String) -> String = { "ok" }
    private val guardia = Guardia({ ordenes += it; responde(it) }, { ahora })

    private fun revisar(e: Estado): List<String> = runBlocking {
        ordenes.clear()
        guardia.revisar(e)
        ordenes.filter { it != "status" }
    }

    @Test
    fun `el foco bloquea, la pausa mantiene, y el descanso y parar desbloquean`() {
        assertEquals(emptyList(), revisar(PARADO), "al arrancar no pide desbloquear")
        assertEquals(SituacionPc.LISTO, guardia.situacion.value)
        for (fin in listOf(PARADO, descanso(Status.RUNNING, 0))) {
            assertEquals(listOf("block"), revisar(foco(Status.RUNNING, 0)))
            assertEquals(SituacionPc.BLOQUEANDO, guardia.situacion.value)
            assertEquals(emptyList(), revisar(foco(Status.PAUSED, MINUTO)))
            assertEquals(SituacionPc.BLOQUEANDO, guardia.situacion.value)
            assertEquals(listOf("unblock"), revisar(fin))
            assertEquals(SituacionPc.LISTO, guardia.situacion.value)
            assertEquals(emptyList(), revisar(fin))
        }
    }

    @Test
    fun `repite la señal cada 10 s`() {
        var veces = 0
        repeat(120) { // un minuto
            veces += revisar(foco(Status.RUNNING, ahora)).size
            ahora += 500
        }
        assertEquals(6, veces)
    }

    @Test
    fun `sin servicio lo dice, no falla y lo reintenta`() {
        responde = { throw IOException("no hay nadie") }
        revisar(PARADO)
        assertEquals(SituacionPc.SIN_SERVICIO, guardia.situacion.value)
        assertEquals(listOf("block"), revisar(foco(Status.RUNNING, 0)))
        assertEquals(SituacionPc.SIN_SERVICIO, guardia.situacion.value)
        responde = { "error: hosts está en UTF-16" }
        assertEquals(listOf("block"), revisar(foco(Status.RUNNING, 0)))
        assertEquals(SituacionPc.FALLO, guardia.situacion.value)
        responde = { "ok" }
        assertEquals(listOf("block"), revisar(foco(Status.RUNNING, 0)))
        assertEquals(SituacionPc.BLOQUEANDO, guardia.situacion.value)
        // Si no puede desbloquear, insiste
        responde = { throw IOException("no hay nadie") }
        assertEquals(listOf("unblock"), revisar(PARADO))
        responde = { "ok" }
        assertEquals(listOf("unblock"), revisar(PARADO))
    }

    @Test
    fun `si faltan el servicio y su limpieza, dice que quedan webs bloqueadas`() {
        val hosts = File.createTempFile("hosts", "")
        val guardia = Guardia({ throw IOException("no hay nadie") }, { 0 }) { hayRestos(hosts) }
        fun situacion(texto: String) = runBlocking {
            hosts.writeText(texto)
            guardia.revisar(PARADO)
            guardia.situacion.value
        }
        try {
            assertEquals(
                SituacionPc.RESTOS,
                situacion("127.0.0.1 localhost\r\n# >>> foco >>>\n0.0.0.0 a.com\n# <<< foco <<<\n")
            )
            assertEquals(SituacionPc.RESTOS, situacion("localhost\n# >>> foco >>> sin-salto\n"))
            assertEquals(SituacionPc.SIN_SERVICIO, situacion("127.0.0.1 localhost\r\n"))
        } finally {
            hosts.delete()
        }
        assertEquals(false, hayRestos(hosts), "sin fichero no hay restos")
    }

    @Test
    fun `si el servicio aun no ha podido desbloquear, no dice que esta listo`() {
        responde = { if (it == "status") "blocked" else "ok" }
        revisar(PARADO)
        assertEquals(SituacionPc.BLOQUEANDO, guardia.situacion.value)
    }

    /** El servicio de foco/pc/windows, con un hosts temporal y sin administrador. */
    @Test
    fun `habla con el servicio de verdad`() {
        if (currentOS != OS.WINDOWS) return // no existe en los demás
        val carpeta = Files.createTempDirectory("av").toFile()
        val exe = File(carpeta, "servicio.exe")
        val compila = ProcessBuilder("go", "build", "-o", exe.path, "./windows")
            .directory(File("../foco/pc")).redirectErrorStream(true).start()
        val dice = compila.inputStream.bufferedReader().readText()
        assertEquals(0, compila.waitFor(), dice)
        val hosts = File(carpeta, "hosts").apply { writeText("127.0.0.1 localhost\r\n") }
        File("../foco/blocklist.json").copyTo(File(carpeta, "blocklist.json"))
        val proceso = ProcessBuilder(exe.path, "probar", carpeta.path).redirectErrorStream(true).start()
        try {
            assertEquals("listo", proceso.inputStream.bufferedReader().readLine())
            val servicio = ServicioWindows(File(carpeta, "servicio.sock"))
            val guardia = Guardia(servicio::pedir, { System.nanoTime() / 1_000_000 })
            runBlocking {
                guardia.revisar(foco(Status.RUNNING, 0))
                assertEquals(SituacionPc.BLOQUEANDO, guardia.situacion.value)
                assertTrue("\n0.0.0.0 instagram.com\n" in hosts.readText())
                assertEquals("blocked", servicio.pedir("status"))
                guardia.revisar(PARADO)
                assertEquals("127.0.0.1 localhost\r\n", hosts.readText())

                guardia.revisar(foco(Status.RUNNING, 0))
                proceso.outputStream.close() // se para en pleno foco
                assertTrue(proceso.waitFor(5, TimeUnit.SECONDS))
                assertEquals("127.0.0.1 localhost\r\n", hosts.readText())
                assertFailsWith<IOException> { servicio.pedir("status") }
            }
        } finally {
            proceso.destroyForcibly().waitFor()
            carpeta.deleteRecursively()
        }
    }

    @Test
    fun `un servicio que no contesta no deja colgada la app`() = runBlocking {
        if (currentOS != OS.WINDOWS) return@runBlocking
        val carpeta = Files.createTempDirectory("av").toFile()
        val ruta = File(carpeta, "s")
        java.nio.channels.ServerSocketChannel.open(java.net.StandardProtocolFamily.UNIX).use {
            it.bind(java.net.UnixDomainSocketAddress.of(ruta.path))
            val antes = System.nanoTime()
            assertFailsWith<IOException> { ServicioWindows(ruta, plazo = 300).pedir("status") }
            assertTrue(System.nanoTime() - antes < 3_000_000_000)
            delay(1)
        }
        carpeta.deleteRecursively()
        Unit
    }
}
