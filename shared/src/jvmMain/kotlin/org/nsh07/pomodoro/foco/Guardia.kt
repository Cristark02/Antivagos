package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel

/** Cómo está el bloqueo en el ordenador. */
enum class SituacionPc {
    LISTO, BLOQUEANDO, SIN_SERVICIO, FALLO,

    /** No hay servicio y sus webs siguen en hosts: nadie las va a quitar. */
    RESTOS
}

/** Si hosts tiene el bloque que pone foco/pc/bloqueo/hosts.go. Leerlo no pide administrador. */
internal fun hayRestos(hosts: File): Boolean = try {
    hosts.readLines(Charsets.ISO_8859_1).any { it.startsWith("# >>> foco >>>") }
} catch (_: IOException) {
    false
}

/**
 * Pide bloquear o desbloquear según el estado, como bloqueo.Guardia en Go. Sin haber bloqueado no
 * pide desbloquear: los restos los limpia el servicio a los 30 s.
 *
 * @param pedir manda una orden al servicio. Lanza IOException si no está
 * @param ahora un reloj que no salte, en milisegundos
 * @param restos si quedan webs bloqueadas en hosts. Solo se mira sin servicio
 */
internal class Guardia(
    private val pedir: suspend (String) -> String,
    private val ahora: () -> Long,
    private val restos: () -> Boolean = { false },
) {
    private var bloqueando = false
    private var señal: Long? = null // la última que ha ido bien
    private var mirado = 0L

    private val _situacion = MutableStateFlow(SituacionPc.LISTO)
    val situacion: StateFlow<SituacionPc> = _situacion.asStateFlow()

    /** Hay que llamarlo a menudo. Lo que falle se reintenta en la siguiente. */
    suspend fun revisar(e: Estado) {
        val quiero = debeBloquear(e)
        val reciente = señal.let { it != null && ahora() - it < CADA_SEÑAL }
        if (quiero == bloqueando && reciente && (!quiero || sigueBloqueado())) return
        val orden = if (quiero) "block" else if (bloqueando) "unblock" else "status"
        val respuesta = try {
            pedir(orden)
        } catch (_: IOException) {
            señal = null
            _situacion.value = if (restos()) SituacionPc.RESTOS else SituacionPc.SIN_SERVICIO
            return
        }
        if (respuesta.startsWith("error")) {
            señal = null
            _situacion.value = SituacionPc.FALLO
            return
        }
        bloqueando = quiero
        señal = ahora()
        mirado = ahora()
        // «blocked» sin haberlo pedido: hosts está ocupado y el servicio sigue intentándolo
        _situacion.value = if (quiero || respuesta == "blocked") SituacionPc.BLOQUEANDO else SituacionPc.LISTO
    }

    /**
     * Entre dos señales, el servicio puede haberse reiniciado, u otro usuario de Windows haber
     * acabado su foco: los dos quitan también nuestro bloqueo.
     */
    private suspend fun sigueBloqueado(): Boolean {
        if (ahora() - mirado < CADA_MIRADA) return true
        mirado = ahora()
        return try {
            pedir("status") != "unblocked"
        } catch (_: IOException) {
            false // «block» fallará igual, y lo cuenta
        }
    }

    private companion object {
        const val CADA_MIRADA = 2_000L
        const val CADA_SEÑAL = 10_000L // el servicio espera 30 s
    }
}

/** El socket del servicio de foco/pc/windows. */
internal class ServicioWindows(private val socket: File, private val plazo: Long = 5_000) {
    suspend fun pedir(orden: String): String = try {
        withTimeoutOrNull(plazo) {
            // Interrumpir el hilo cierra el canal: es la forma de ponerle plazo
            runInterruptible(Dispatchers.IO) { hablar(orden) }
        } ?: throw IOException("El servicio no contesta")
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) { // sin sockets Unix, o sin permiso
        throw IOException(e)
    }

    private fun hablar(orden: String): String =
        SocketChannel.open(UnixDomainSocketAddress.of(socket.path)).use { canal ->
            canal.write(ByteBuffer.wrap("$orden\n".encodeToByteArray()))
            val bufer = ByteBuffer.allocate(1024)
            while (canal.read(bufer) >= 0 && bufer.hasRemaining()) Unit
            val respuesta = bufer.array().decodeToString(0, bufer.position())
            if ('\n' !in respuesta) throw IOException("Respuesta a medias")
            respuesta.substringBefore('\n')
        }
}
