package org.nsh07.pomodoro.foco

import com.sun.jna.platform.win32.Kernel32
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El día a día en Windows, con reloj y red falsos: suspender, cambiar de red y quedarse sin ella. */
class AguanteTest {
    private val carpeta = Files.createTempDirectory("antivagos").toFile()
    private val banco = BancoDeTemporizador()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val almacen = AlmacenEscritorio(File(carpeta, "foco.properties")).apply { codigo = CLAVE }

    /** Lo que ha dormido el PC */
    @Volatile
    private var dormido = 0L

    @Volatile
    private var salida: Any? = "192.168.1.20"
    private val servicio = ServicioFalso { ahora() }
    private val redes = CopyOnWriteArrayList<Aire>()
    private val salidos = CopyOnWriteArrayList<Mensaje>()
    private val movil = Nodo("movil-1", CLAVE, { datos -> redes.forEach { it.red.llega(datos) } }, ::ahora) {}

    private fun ahora() = relojQueNoDuerme() + dormido

    /** Una red en la que está el móvil. Lo que se manda por una que ya no es la de salida se pierde. */
    private inner class Aire(val red: RedFalsa = RedFalsa(), val por: Any? = salida) : Red by red {
        @Volatile
        var saludada = false

        override fun enviar(datos: ByteArray) {
            if (salida != por) throw IOException("Network is unreachable")
            val m = Mensaje.abrir(datos, CLAVE)!!
            salidos += m
            if (m.type == Mensaje.HELLO) saludada = true
            movil.recibir(datos)
        }
    }

    private val escritorio = Escritorio(
        timer = banco.timer,
        almacen = almacen,
        abrir = { if (salida == null) throw IOException("sin red") else Aire().also { redes += it } },
        salida = { salida },
        guardia = Guardia(servicio::pedir, ::ahora),
        servicios = ServiciosPc(carpeta) { "ok" },
        alAplicar = {},
        ambito = ambito,
        cadaVigilancia = 50,
        ahora = ::ahora,
    )

    @AfterTest
    fun parar() {
        runBlocking { ambito.coroutineContext.job.cancelAndJoin() }
        carpeta.deleteRecursively()
    }

    private suspend fun conectar() {
        escritorio.arrancar()
        hasta("saluda") { redes.singleOrNull()?.saludada == true }
    }

    /** Duerme y despierta: el reloj avanza y el móvil ha podido cambiar mientras. */
    private fun dormir(ms: Long, mientras: () -> Unit = {}) {
        dormido += ms
        mientras()
    }

    /**
     * El de Windows, desde que arrancó y contando lo dormido, según su documentación. Si este PC se
     * ha suspendido desde entonces, demuestra que el nuestro también lo cuenta.
     */
    @Test
    fun `el reloj cuenta el tiempo dormido`() {
        if (currentOS != OS.WINDOWS) return
        val windows = Kernel32.INSTANCE.GetTickCount64()
        val nuestro = relojQueNoDuerme()
        assertTrue(abs(windows - nuestro) < 60_000 + windows / 1_000, "Windows $windows, el nuestro $nuestro")
    }

    @Test
    fun `tras una siesta corta o larga vuelve a abrir la red, saluda y se pone al dia`() = runBlocking {
        conectar()
        for ((i, siesta) in listOf(4 * SEGUNDO, 40 * SEGUNDO, 8 * 60 * MINUTO).withIndex()) {
            // El móvil cambia mientras duerme, y el PC no lo oye
            val nuevo = foco(Status.PAUSED, (i + 1) * MINUTO)
            val antes = redes.toList()
            salida.let { era -> salida = null; dormir(siesta) { movil.cambio(nuevo) }; salida = era }
            hasta("se abre otra vez tras $siesta") { redes.size == antes.size + 1 && redes.last().saludada && antes.all { it.red.cerrada } }
            hasta("al día") { banco.timer.syncState() == nuevo }
        }
        assertTrue(salidos.none { it.type == Mensaje.STATE && it.device != "movil-1" }, "no inventa cambios")
    }

    @Test
    fun `sin siesta no se vuelve a abrir la red`() = runBlocking {
        conectar()
        delay(500)
        assertEquals(1, redes.size)
    }

    @Test
    fun `al despertar en pleno foco vuelve a bloquear enseguida`() = runBlocking {
        conectar()
        banco.pulsar()
        hasta("bloquea") { servicio.bloqueado }
        dormir(5 * MINUTO)
        servicio.repasar() // despierta antes que la app y ve que faltan señales
        assertEquals(false, servicio.bloqueado)
        val desde = System.nanoTime()
        hasta("bloquea otra vez") { servicio.bloqueado }
        assertTrue(System.nanoTime() - desde < 2_000_000_000)
    }

    @Test
    fun `de wifi a cable, y con una VPN que va y viene, elige otra vez la interfaz`() = runBlocking {
        conectar()
        for ((i, por) in listOf("192.168.1.31", "10.2.0.2", "192.168.1.31").withIndex()) {
            salida = por
            hasta("por $por") { redes.size == i + 2 && redes.last().saludada }
            assertEquals(por, redes.last().por)
            assertTrue(redes.dropLast(1).all { it.red.cerrada })
            hasta("conectado") { escritorio.control.conexion.value == Conexion.CONECTADA }
        }
    }

    @Test
    fun `un cambio hecho sin red llega al volver, y sin eco`() = runBlocking {
        conectar()
        salida = null
        hasta("sin red") { escritorio.control.conexion.value == Conexion.SIN_RED }
        banco.pulsar()
        banco.reloj += MINUTO
        banco.pulsar()
        delay(300)
        assertEquals(0, movil.rev())
        salida = "192.168.1.20"
        hasta("llega") { movil.estado() == foco(Status.PAUSED, MINUTO) && movil.rev() == 2L }
        delay(500)
        assertEquals(2, movil.rev())
        assertEquals(2, almacen.rev)
        assertEquals(setOf(2L), salidos.filter { it.type == Mensaje.STATE }.map { it.rev }.toSet())
        assertEquals(foco(Status.PAUSED, MINUTO), banco.timer.syncState())
    }

    @Test
    fun `mil mensajes rotos o enormes no tiran la app`() = runBlocking {
        conectar()
        val azar = java.util.Random(22)
        val bueno = mensajeDe(1, "movil-1", foco(Status.RUNNING, 0))
        repeat(1_000) { i ->
            val roto = when (i % 5) {
                0 -> ByteArray(azar.nextInt(2048)).also(azar::nextBytes)
                1 -> bueno.copyOf(azar.nextInt(bueno.size))
                2 -> bueno.clone().also { it[azar.nextInt(it.size)] = azar.nextInt().toByte() }
                    .takeUnless { it.contentEquals(bueno) } ?: ByteArray(0)
                3 -> ("[".repeat(1025 + azar.nextInt(1000))).encodeToByteArray()
                else -> bueno + ByteArray(1024) { ' '.code.toByte() }
            }
            redes.single().red.llega(roto)
        }
        redes.single().red.llega(mensajeDe(7, "movil-1", foco(Status.PAUSED, 3 * MINUTO)))
        hasta("sigue oyendo") { banco.timer.syncState() == foco(Status.PAUSED, 3 * MINUTO) }
        hasta("lo apunta") { almacen.rev == 7L }
        assertEquals(1, redes.size)
    }
}

/** Las reglas del servicio de foco/pc/bloqueo/ayudante.go. */
class ServicioFalso(private val ahora: () -> Long) {
    @Volatile
    var bloqueado = false
        private set

    @Volatile
    var vivo = true
        private set
    private var señal = 0L

    @Synchronized
    fun pedir(orden: String): String {
        if (!vivo) throw IOException("no hay nadie")
        return when (orden) {
            "block" -> "ok".also { bloqueado = true; señal = ahora() }
            "unblock" -> "ok".also { bloqueado = false }
            else -> if (bloqueado) "blocked" else "unblocked"
        }
    }

    /** Lo que hace cada segundo. */
    @Synchronized
    fun repasar() {
        if (ahora() - señal >= 30_000) bloqueado = false
    }

    /** Al pararse y al arrancar, limpia. */
    @Synchronized
    fun caer() {
        vivo = false
        bloqueado = false
    }

    fun volver() {
        vivo = true
    }
}
