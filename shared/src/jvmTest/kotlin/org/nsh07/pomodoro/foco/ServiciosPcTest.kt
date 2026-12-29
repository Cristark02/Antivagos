package org.nsh07.pomodoro.foco

import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Elegir qué se bloquea en Windows, como en Linux. */
class ServiciosPcTest {
    private val carpeta = Files.createTempDirectory("av").toFile()
    private val lista = File(carpeta, "blocklist.json").also { File("../foco/blocklist.json").copyTo(it) }
    private val elegidos = File(carpeta, "elegidos.json")

    @AfterTest
    fun borrar() {
        carpeta.deleteRecursively()
    }

    private fun ServiciosPc.activos() = lista.value.filter { it.activo }.map { it.id }

    @Test
    fun `salen los de la lista con lo elegido encima`() {
        val servicios = ServiciosPc(carpeta) { "ok" }
        servicios.leer()
        assertEquals(
            listOf("instagram", "tiktok", "x", "facebook", "reddit", "discord", "youtube"),
            servicios.lista.value.map { it.id }
        )
        val deSerie = listOf("instagram", "tiktok", "x", "facebook", "reddit")
        assertEquals(deSerie, servicios.activos())
        assertEquals(listOf("discord"), servicios.lista.value.filter { it.programas.isNotEmpty() }.map { it.id })

        elegidos.writeText("""{"youtube":true,"x":false,"otro":true}""")
        servicios.leer()
        assertEquals(deSerie - "x" + "youtube", servicios.activos())

        elegidos.writeText("{roto") // como el servicio: lo de serie
        servicios.leer()
        assertEquals(deSerie, servicios.activos())

        lista.delete()
        servicios.leer()
        assertEquals(emptyList(), servicios.lista.value)
    }

    @Test
    fun `si el servicio no puede, lo dice y todo sigue igual`() = runBlocking {
        for (falla in listOf<suspend (String) -> String>({ "error: no" }, { throw IOException("no hay nadie") })) {
            val servicios = ServiciosPc(carpeta, falla)
            servicios.leer()
            val antes = servicios.lista.value
            assertFalse(servicios.elegir("youtube", true))
            assertEquals(antes, servicios.lista.value)
        }
    }

    /** El servicio de foco/pc/windows, con un hosts temporal y sin administrador. */
    @Test
    fun `en pleno foco se anade y no se quita, con el servicio de verdad`() {
        if (currentOS != OS.WINDOWS) return
        val exe = File(carpeta, "servicio.exe")
        val compila = ProcessBuilder("go", "build", "-o", exe.path, "./windows")
            .directory(File("../foco/pc")).redirectErrorStream(true).start()
        val dice = compila.inputStream.bufferedReader().readText()
        assertEquals(0, compila.waitFor(), dice)
        val hosts = File(carpeta, "hosts").apply { writeText("127.0.0.1 localhost\r\n") }
        val proceso = ProcessBuilder(exe.path, "probar", carpeta.path).redirectErrorStream(true).start()
        try {
            assertEquals("listo", proceso.inputStream.bufferedReader().readLine())
            val servicio = ServicioWindows(File(carpeta, "servicio.sock"))
            val servicios = ServiciosPc(carpeta, servicio::pedir)
            servicios.leer()
            runBlocking {
                assertTrue(servicios.elegir("instagram", false))
                assertFalse("instagram" in servicios.activos())
                servicio.pedir("block")
                assertFalse("instagram.com" in hosts.readText())
                assertTrue("tiktok.com" in hosts.readText())

                assertTrue(servicios.elegir("youtube", true))
                assertTrue("\n0.0.0.0 youtube.com\n" in hosts.readText(), "se añade al momento")
                assertFalse(servicios.elegir("tiktok", false))
                assertTrue("tiktok" in servicios.activos())
                assertTrue("tiktok.com" in hosts.readText())

                servicio.pedir("unblock")
                assertTrue(servicios.elegir("tiktok", false))
                // Otra vez abierta, lo recuerda
                val otra = ServiciosPc(carpeta, servicio::pedir).also { it.leer() }
                assertEquals(servicios.lista.value, otra.lista.value)
            }
        } finally {
            proceso.destroyForcibly().waitFor()
        }
    }

    @Test
    fun `cierra los programas elegidos y ninguno mas`() {
        if (currentOS != OS.WINDOWS) return
        val ping = File(System.getenv("SystemRoot"), "System32/PING.EXE")
        val procesos = listOf("AntivagosPrueba1.exe", "AntivagosPrueba2.exe").map { nombre ->
            ping.copyTo(File(carpeta, nombre)).let {
                ProcessBuilder(it.path, "-t", "127.0.0.1").redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            }
        }
        try {
            cerrarProgramas(emptySet())
            assertTrue(procesos.all { it.isAlive })
            cerrarProgramas(setOf("antivagosprueba1.EXE")) // Windows no distingue mayúsculas
            assertTrue(procesos[0].waitFor(5, TimeUnit.SECONDS))
            assertTrue(procesos[1].isAlive)
        } finally {
            procesos.forEach { it.destroyForcibly().waitFor() }
        }
    }

    @Test
    fun `solo se cierran con un foco en marcha y el servicio elegido`() {
        val servicios = ServiciosPc(carpeta) { "ok" }
        servicios.leer()
        assertEquals(emptySet(), servicios.porCerrar(foco(Status.RUNNING, 0)))
        elegidos.writeText("""{"discord":true}""")
        servicios.leer()
        for (e in listOf(foco(Status.RUNNING, 0), foco(Status.PAUSED, 0)))
            assertEquals(setOf("Discord.exe"), servicios.porCerrar(e))
        for (e in listOf(PARADO, descanso(Status.RUNNING, 0))) assertEquals(emptySet(), servicios.porCerrar(e))
    }

    @Test
    fun `sin nada elegido no dice que bloquea`() {
        val nada = listOf(ServicioPc("a", "A", false, emptyList()))
        val algo = nada + ServicioPc("b", "B", true, emptyList())
        for (s in listOf(SituacionPc.LISTO, SituacionPc.BLOQUEANDO)) {
            assertEquals("foco_bloqueo_nada", textoDelBloqueoPc(s, nada).key)
            assertEquals(s.texto, textoDelBloqueoPc(s, algo))
            assertEquals(s.texto, textoDelBloqueoPc(s, emptyList()), "sin lista no se sabe")
        }
        assertEquals(SituacionPc.FALLO.texto, textoDelBloqueoPc(SituacionPc.FALLO, nada))
    }
}
