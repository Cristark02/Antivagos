package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Una red de mentira: lo que se le mande queda en [enviados]. */
class RedFalsa : Red {
    val enviados = CopyOnWriteArrayList<ByteArray>()
    private val entrada = LinkedBlockingQueue<Result<ByteArray>>()

    @Volatile
    var fallo: Exception? = null

    @Volatile
    var cerrada = false
        private set

    override fun enviar(datos: ByteArray) {
        fallo?.let { throw it }
        enviados += datos
    }

    override fun recibir(): ByteArray = entrada.take().getOrThrow()

    override fun cerrar() {
        cerrada = true
        entrada.put(Result.failure(IOException("Socket closed")))
    }

    fun llega(datos: ByteArray) = entrada.put(Result.success(datos))
    fun seRompe() = entrada.put(Result.failure(IOException("Network is down")))
    fun tipos() = enviados.map { Mensaje.abrir(it, CLAVE)!!.type }
}

suspend fun hasta(que: String, condicion: () -> Boolean) {
    try {
        withTimeout(5_000) { while (!condicion()) delay(5) }
    } catch (e: Exception) {
        throw AssertionError("No ha pasado: $que", e)
    }
}

val EPERM = IOException("sendto failed: EPERM (Operation not permitted)")

class EnlaceTest {
    private val redes = CopyOnWriteArrayList<RedFalsa>()

    @Volatile
    private var permitido = true

    @Volatile
    private var alAbrir: () -> Unit = {}
    private val recibidos = CopyOnWriteArrayList<String>()

    private val enlace = Enlace(
        abrir = { alAbrir(); RedFalsa().also { redes += it } },
        permitido = { permitido },
    )
    private val nodo = Nodo("movil", CLAVE, enlace::enviar, { 0 }) {}

    private fun prueba(cuerpo: suspend CoroutineScope.() -> Unit) = runBlocking {
        val servicio: Job = launch(Dispatchers.Default) {
            enlace.servir(alConectar = nodo::hola, alRecibir = { recibidos += it.decodeToString() })
        }
        try {
            cuerpo()
        } finally {
            withTimeout(5_000) { servicio.cancelAndJoin() }
        }
    }

    private suspend fun esperar(c: Conexion) =
        hasta("$c (está ${enlace.conexion.value})") { enlace.conexion.value == c }

    @Test
    fun `conectado, saluda, entrega lo que llega y al parar cierra`() {
        prueba {
            esperar(Conexion.CONECTADA)
            hasta("hello") { redes.single().tipos() == listOf("hello") }
            redes.single().llega("hola".encodeToByteArray())
            hasta("recibido") { recibidos == listOf("hola") }
        }
        assertTrue(redes.single().cerrada)
        assertEquals(Conexion.APAGADA, enlace.conexion.value)
    }

    @Test
    fun `sin permiso no abre la red, y al concederlo conecta`() {
        permitido = false
        prueba {
            esperar(Conexion.SIN_PERMISO)
            enlace.enviar(ByteArray(1)) // no falla ni se queda esperando
            assertEquals(0, redes.size)

            permitido = true
            enlace.reintentar()
            esperar(Conexion.CONECTADA)
        }
    }

    @Test
    fun `EPERM o SecurityException al abrir queda como sin permiso`() {
        listOf(EPERM, SecurityException("denegado")).forEach { error ->
            alAbrir = { throw error }
            prueba { esperar(Conexion.SIN_PERMISO) }
        }
    }

    @Test
    fun `EPERM al enviar no rompe nada y el estado lo refleja`() = prueba {
        esperar(Conexion.CONECTADA)
        hasta("hello") { redes.single().enviados.size == 1 }

        redes.single().fallo = EPERM
        nodo.hola()
        esperar(Conexion.SIN_PERMISO)

        redes.single().fallo = null
        nodo.hola()
        esperar(Conexion.CONECTADA)
    }

    @Test
    fun `al perder la red cierra, y al volver reconecta y envia hello`() = prueba {
        esperar(Conexion.CONECTADA)

        enlace.hayRed(false)
        esperar(Conexion.SIN_RED)
        hasta("cerrada") { redes.single().cerrada }
        nodo.hola() // sin red se pierde
        delay(50)
        assertEquals(1, redes.size)

        enlace.hayRed(true)
        esperar(Conexion.CONECTADA)
        hasta("hello") { redes.size == 2 && redes[1].tipos() == listOf("hello") }
    }

    @Test
    fun `si la red se rompe o no se puede abrir, espera al siguiente aviso`() {
        alAbrir = { throw IOException("sin interfaz") }
        prueba {
            esperar(Conexion.SIN_RED)

            alAbrir = {}
            enlace.reintentar()
            esperar(Conexion.CONECTADA)

            redes.single().seRompe()
            esperar(Conexion.SIN_RED)
            assertTrue(redes.single().cerrada)

            enlace.hayRed(true)
            esperar(Conexion.CONECTADA)
            assertEquals(2, redes.size)
        }
    }
}

/** Cuándo hay que volver a llamar a tick: fuera de eso no se despierta a nadie. */
class EsperaTest {
    private var ahora = 1_000L
    private val nodo = Nodo("movil", CLAVE, {}, { ahora }) {}

    @Test
    fun `sin nada pendiente no hay espera`() {
        assertEquals(null, nodo.espera())
        nodo.local(foco(Status.RUNNING, 0))
        assertEquals(null, nodo.espera())
    }

    @Test
    fun `tras un cambio espera a los reenvios, al ack y a la repeticion`() {
        nodo.cambio(foco(Status.RUNNING, 0))
        val plazos = mutableListOf<Long>()
        repeat(5) {
            val espera = nodo.espera()!!
            plazos += espera
            ahora += espera
            nodo.tick()
        }
        assertEquals(listOf<Long>(100, 100, 1_800, 3_200, 5_000), plazos)
    }

    @Test
    fun `en pausa, pasados reenvios y ack, no queda nada`() {
        nodo.cambio(foco(Status.PAUSED, SEGUNDO))
        repeat(3) {
            ahora += nodo.espera()!!
            nodo.tick()
        }
        assertEquals(null, nodo.espera())
    }

    @Test
    fun `un plazo ya pasado da cero`() {
        nodo.cambio(foco(Status.RUNNING, 0))
        ahora += 60 * SEGUNDO
        assertEquals(0, nodo.espera())
    }
}
