package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.timer.DesktopTimerHelper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CODIGO = "ABCD-EFGH-IJKL-2345"

class EscritorioTest {
    private val carpeta = Files.createTempDirectory("antivagos").toFile()
    private val fichero = File(carpeta, "sub/foco.properties")
    private val banco = BancoDeTemporizador()
    private val redes = CopyOnWriteArrayList<RedFalsa>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val almacen = AlmacenEscritorio(fichero)

    @Volatile
    private var salida: Any? = "192.168.1.20"
    private val ordenes = CopyOnWriteArrayList<String>()

    private val escritorio = Escritorio(
        timer = banco.timer,
        almacen = almacen,
        abrir = { if (salida == null) throw IOException("sin red") else RedFalsa().also { redes += it } },
        salida = { salida },
        guardia = Guardia({ ordenes += it; "ok" }, { System.nanoTime() / 1_000_000 }),
        servicios = ServiciosPc(carpeta) { "ok" },
        alAplicar = {},
        ambito = ambito,
        cadaVigilancia = 30,
    )
    private val control get() = escritorio.control

    @AfterTest
    fun parar() {
        runBlocking { ambito.coroutineContext.job.cancelAndJoin() }
        carpeta.deleteRecursively()
    }

    private fun mensajes(red: RedFalsa, clave: String = CODIGO) =
        red.enviados.mapNotNull { Mensaje.abrir(it, clave)?.type }

    @Test
    fun `sin codigo no se crea ninguno ni se abre la red`() = runBlocking {
        escritorio.arrancar()
        banco.pulsar()
        delay(200)
        assertNull(almacen.codigo)
        assertNull(AlmacenEscritorio(fichero).codigo)
        assertEquals(0, redes.size)
        hasta("bloquea igual") { "block" in ordenes }
    }

    @Test
    fun `un codigo mal escrito se explica y no guarda nada`() = runBlocking {
        escritorio.arrancar()
        assertNotNull(control.emparejar("ABCD-1"))
        assertNull(AlmacenEscritorio(fichero).codigo)
        delay(100)
        assertEquals(0, redes.size)
    }

    @Test
    fun `con el codigo saluda, y al reiniciar sigue`() = runBlocking {
        escritorio.arrancar()
        assertNull(control.emparejar("abcdefghijkl2345"))
        assertNull(control.pantalla.value, "Windows no pide permisos")
        hasta("hello") { redes.firstOrNull()?.let(::mensajes)?.contains("hello") == true }
        val otro = AlmacenEscritorio(fichero)
        assertEquals(CODIGO, otro.codigo)
        assertEquals(almacen.id, otro.id)
    }

    @Test
    fun `cambiar o borrar el codigo no manda nada que cambie a los demas`() = runBlocking {
        escritorio.arrancar()
        control.emparejar(CODIGO)
        hasta("hello") { redes.firstOrNull()?.let(::mensajes)?.contains("hello") == true }
        assertNull(control.emparejar("BBBB-BBBB-BBBB-BBBB"))
        hasta("hello con el nuevo") { "hello" in mensajes(redes.first(), "BBBB-BBBB-BBBB-BBBB") }
        control.desemparejar()
        hasta("cerrada") { redes.all { it.cerrada } }
        banco.pulsar()
        delay(200)
        assertNull(AlmacenEscritorio(fichero).codigo)
        for (red in redes) for (clave in listOf(CODIGO, "BBBB-BBBB-BBBB-BBBB"))
            assertTrue(mensajes(red, clave).all { it == "hello" })
    }

    @Test
    fun `si cambia la red se vuelve a abrir`() = runBlocking {
        escritorio.arrancar()
        control.emparejar(CODIGO)
        hasta("conectado") { control.conexion.value == Conexion.CONECTADA }
        salida = null
        hasta("sin red") { control.conexion.value == Conexion.SIN_RED && redes.single().cerrada }
        salida = "10.0.0.7"
        hasta("otra vez") { redes.size == 2 && control.conexion.value == Conexion.CONECTADA }
    }

    @Test
    fun `cada equipo tiene su id, y un fichero roto no impide arrancar`() {
        assertTrue(Regex("pc-[0-9a-f]{8}").matches(almacen.id))
        val otra = AlmacenEscritorio(File(carpeta, "otra.properties"))
        assertNotEquals(almacen.id, otra.id)
        otra.rev = 7
        assertEquals(7, AlmacenEscritorio(File(carpeta, "otra.properties")).rev)

        val roto = File(carpeta, "roto.properties").apply { writeText("codigo=\\uZZZZ") }
        assertNull(AlmacenEscritorio(roto).codigo)
    }

    /** Un antivirus lo puede tener cogido justo al iniciar sesión. */
    @Test
    fun `si el fichero esta ocupado al abrir no se pierde el emparejamiento`() {
        almacen.codigo = CODIGO
        val canal = java.io.RandomAccessFile(fichero, "rw").channel
        canal.lock()
        val soltar = kotlin.concurrent.thread {
            Thread.sleep(400)
            canal.close()
        }
        val otro = AlmacenEscritorio(fichero)
        soltar.join()
        assertEquals(CODIGO, otro.codigo)
        assertEquals(almacen.id, otro.id)
    }

    @Test
    fun `los codigos nuevos valen y no se repiten`() {
        val nuevos = List(50) { codigoNuevo() }
        assertEquals(50, nuevos.toSet().size)
        for (c in nuevos) assertEquals(c, leerCodigo(c).codigo)
    }

    @Test
    fun `el codigo no sale en la salida ni en los errores`() {
        val salidas = System.out to System.err
        val todo = ByteArrayOutputStream()
        val errores = mutableListOf<Throwable>()
        PrintStream(todo, true).let { System.setOut(it); System.setErr(it) }
        try {
            runBlocking {
                escritorio.arrancar()
                control.emparejar(CODIGO)
                hasta("hello") { redes.isNotEmpty() }
                redes.first().llega("basura".encodeToByteArray())
                redes.first().seRompe()
                banco.pulsar()
                delay(200)
                control.desemparejar()
            }
            // Donde debería ir el fichero hay una carpeta: no se puede guardar
            val tapado = File(carpeta, "tapado").apply { File(this, "algo").mkdirs() }
            errores += assertFailsWith<IOException> { AlmacenEscritorio(tapado).codigo = CODIGO }
        } finally {
            System.setOut(salidas.first)
            System.setErr(salidas.second)
        }
        val dicho = todo.toString() + errores.joinToString { it.stackTraceToString() } + almacen + escritorio
        for (forma in listOf(CODIGO, CODIGO.replace("-", ""))) assertTrue(forma !in dicho)
    }

    @Test
    fun `un estado remoto mueve la cuenta y calla la alarma`() = runBlocking {
        val ayudante = DesktopTimerHelper(banco.timer, banco.repositorio)
        banco.repositorio.timerState.update { it.copy(alarmRinging = true) }
        banco.remoto(foco(Status.RUNNING, MINUTO))
        ayudante.aplicarRemoto()
        assertEquals(false, banco.pantalla.alarmRinging)
        assertEquals("24:00", banco.pantalla.timeStr)
        banco.reloj += MINUTO
        hasta("la cuenta avanza") { banco.pantalla.timeStr == "23:00" }

        banco.remoto(PARADO)
        ayudante.aplicarRemoto()
        assertEquals(false, banco.pantalla.timerRunning)
        assertEquals("25:00", banco.pantalla.timeStr)

        // Y el fin llega solo, con su alarma
        banco.remoto(foco(Status.RUNNING, 24 * MINUTO))
        ayudante.aplicarRemoto()
        banco.reloj += 2 * MINUTO
        hasta("alarma") { banco.pantalla.alarmRinging }
        ayudante.aplicarRemoto()
        assertEquals(false, banco.pantalla.alarmRinging)
    }

    /** Los datos no se mezclan con los de Tomato, y el programa se llama Antivagos. */
    @Test
    fun `la app de escritorio tiene su carpeta y su nombre`() {
        val main = File("../desktopApp/src").walk().single { it.name == "Main.kt" || it.name == "main.kt" }.readText()
        assertTrue("""appId = "app.foco.pomodoro"""" in main)
        assertTrue("""packageName = "Antivagos"""" in File("../desktopApp/build.gradle.kts").readText())
    }
}
