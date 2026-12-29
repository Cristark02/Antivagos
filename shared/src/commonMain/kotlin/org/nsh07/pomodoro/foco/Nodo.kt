package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs

enum class Status { STOPPED, RUNNING, PAUSED }

/** La cuenta de un temporizador en un instante, en milisegundos. */
data class Estado(val mode: TimerMode, val status: Status, val elapsed: Long, val duration: Long)

/** Qué ha pasado con el mensaje de un QR. */
enum class Recibido { APLICADO, AL_DIA, ANTIGUO, NO_VALIDO }

/** Parado, los demás campos no significan nada: se usan los mismos que envía el PC. */
val PARADO = Estado(TimerMode.FOCUS, Status.STOPPED, 0, 0)

/**
 * Las reglas de sincronización, iguales que en foco/pc/sincro/nodo.go. No tiene reloj ni hilos
 * propios: hay que llamar a [tick] a menudo (cada 50 ms sobra).
 *
 * @param enviar manda un mensaje a la red. No debe lanzar excepciones: lo que se pierda se cubre
 * con los reenvíos y el hello
 * @param ahora un reloj que no se pare ni salte, en milisegundos
 * @param alCambiar aplica en la app un estado llegado de fuera
 */
class Nodo(
    private val id: String,
    private val clave: String,
    private val enviar: (ByteArray) -> Unit,
    private val ahora: () -> Long,
    private val alCambiar: (Estado) -> Unit,
) {
    private val cerrojo = ReentrantLock()
    private var rev = 0L
    private var autor = "" // device de quien hizo el cambio rev
    private var estado = PARADO
    private var desde = ahora() // cuándo valía estado.elapsed

    private var quedan = 0 // reenvíos pendientes
    private var proximo = Long.MIN_VALUE
    private var limiteAck: Long? = null
    private var peerVisto = false
    private var sinConfirmar = false // el último cambio hecho aquí no ha tenido ack

    /**
     * Anota un cambio hecho por el usuario y lo envía. Si coincide con lo que ya se sabe (el eco de
     * un estado aplicado) no hace nada.
     */
    fun cambio(e: Estado) = cerrojo.withLock {
        if (parecidos(actual(), e)) return
        rev++
        autor = id
        guardar(e)
        quedan = REENVIOS
        proximo = ahora() + ENTRE_REENVIOS
        limiteAck = ahora() + PLAZO_ACK
        sinConfirmar = true
        enviarEstado()
    }

    /**
     * Anota un estado que el usuario no ha cambiado (el inicial o un cambio automático de fase): no
     * sube rev ni se envía.
     */
    fun local(e: Estado) = cerrojo.withLock { guardar(e) }

    /**
     * Pide el estado a los demás: al arrancar, encender la pantalla o cambiar de red. Antes repite
     * el cambio hecho aquí que nadie haya confirmado: pudo ser sin red.
     */
    fun hola() = cerrojo.withLock {
        if (sinConfirmar) {
            quedan = REENVIOS
            proximo = ahora() + ENTRE_REENVIOS
            enviarEstado()
        }
        enviar(Mensaje(Mensaje.HELLO, device = id).firmar(clave))
    }

    /** La cuenta ahora mismo. */
    fun estado(): Estado = cerrojo.withLock { actual() }

    /**
     * Recupera el rev de antes de reiniciar, para que los cambios nuevos no parezcan antiguos. El
     * estado llega después, de la app o de otro equipo.
     */
    fun restaurar(rev: Long) = cerrojo.withLock { this.rev = rev }

    /** El número del último cambio conocido. */
    fun rev(): Long = cerrojo.withLock { rev }

    /** False si aún no se ha oído a nadie o el último cambio no tuvo ack. */
    fun peerVisto(): Boolean = cerrojo.withLock { peerVisto }

    /** Si el último cambio hecho aquí sigue sin ack pasado el plazo. Si llega tarde, deja de decirlo. */
    fun sinRespuesta(): Boolean = cerrojo.withLock { sinConfirmar && limiteAck == null }

    /** El mensaje state de ahora mismo, para el QR. Null si aún no se conoce ningún cambio. */
    fun firmado(): ByteArray? = cerrojo.withLock { if (autor.isEmpty()) null else mensaje() }

    /** Procesa un mensaje de la red. Lo que no esté bien firmado se ignora. */
    fun recibir(datos: ByteArray) {
        val m = Mensaje.abrir(datos, clave) ?: return
        // Fuera del cerrojo: la app puede volver a llamar al nodo
        cerrojo.withLock { procesar(m) }?.let(alCambiar)
    }

    /**
     * Como [recibir], para un mensaje llegado por QR: dice qué ha pasado y no se fía de uno viejo,
     * que puede ser una foto o un enlace guardado.
     */
    fun recibirQr(datos: ByteArray): Recibido {
        val m = Mensaje.abrir(datos, clave)?.takeIf { it.type == Mensaje.STATE }
            ?: return Recibido.NO_VALIDO
        val nuevo = cerrojo.withLock {
            if (antiguo(m)) return Recibido.ANTIGUO
            val visto = peerVisto
            procesar(m).also { peerVisto = visto } // un QR no dice que el PC esté en la red
        } ?: return Recibido.AL_DIA
        alCambiar(nuevo)
        return Recibido.APLICADO
    }

    /** De un cambio anterior, o del mismo pero de hace un rato: dentro de un rev solo se avanza. */
    private fun antiguo(m: Mensaje): Boolean {
        val orden = m.rev!!.compareTo(rev).let { if (it != 0) it else comparar(m.device, autor) }
        val actual = actual()
        return orden < 0 || orden == 0 && actual.status == Status.RUNNING &&
                m.status == "running" && m.mode == actual.mode.name.lowercase() &&
                m.elapsedMs!! < actual.elapsed - TOLERANCIA
    }

    /** Devuelve el estado que la app debe aplicar, si lo hay. */
    private fun procesar(m: Mensaje): Estado? {
        val propio = m.device == id
        if (!propio) peerVisto = true

        when (m.type) {
            Mensaje.HELLO -> if (!propio && autor.isNotEmpty()) enviarEstado()
            Mensaje.ACK -> if (!propio && m.rev!! >= rev) {
                limiteAck = null
                sinConfirmar = false
            }

            Mensaje.STATE -> return procesarEstado(m, propio)
        }
        return null
    }

    private fun procesarEstado(m: Mensaje, propio: Boolean): Estado? {
        val suRev = m.rev!!
        val e = Estado(
            TimerMode.valueOf(m.mode!!.uppercase()), Status.valueOf(m.status!!.uppercase()),
            m.elapsedMs!!, m.durationMs!!
        )
        val aplicar = when {
            suRev > rev || (suRev == rev && comparar(m.device, autor) > 0) -> {
                // Si es propio, este equipo se ha reiniciado y recupera su cambio
                rev = suRev
                autor = m.device
                quedan = 0
                limiteAck = null
                sinConfirmar = false
                true
            }

            // Repetición: solo corrige derivas
            suRev == rev && m.device == autor && !propio -> {
                val actual = actual()
                !parecidos(actual, e) && !enElCambioDeFase(actual, e)
            }

            else -> return null // antiguo o eco propio
        }
        if (!propio) enviar(Mensaje(Mensaje.ACK, rev = rev, device = id).firmar(clave))
        if (!aplicar) return null
        guardar(e)
        return e
    }

    /**
     * Milisegundos hasta que [tick] tenga algo que hacer, o null si no hay nada pendiente: así el
     * móvil no se despierta para nada. Cambia al enviar o recibir.
     */
    fun espera(): Long? = cerrojo.withLock {
        val repite = quedan > 0 || (autor == id && estado.status == Status.RUNNING)
        val plazo = listOfNotNull(limiteAck, proximo.takeIf { repite }).minOrNull()
            ?: return null
        val t = ahora()
        if (plazo <= t) 0 else plazo - t // proximo empieza en MIN_VALUE: restar antes desbordaría
    }

    /** Hace lo que depende del tiempo: reenvíos, repeticiones y plazo del ack. */
    fun tick() = cerrojo.withLock {
        val t = ahora()
        if (limiteAck.let { it != null && t >= it }) {
            limiteAck = null
            peerVisto = false
        }

        if (t < proximo) return
        if (quedan > 0) quedan--
        else if (autor != id || estado.status != Status.RUNNING) return
        proximo = t + if (quedan > 0) ENTRE_REENVIOS else REPETICION
        enviarEstado()
    }

    private fun guardar(e: Estado) {
        estado = e
        desde = ahora()
    }

    private fun actual(): Estado =
        if (estado.status != Status.RUNNING) estado
        else estado.copy(
            elapsed = (estado.elapsed + ahora() - desde)
                .coerceAtMost(maxOf(estado.duration, estado.elapsed))
        )

    private fun enviarEstado() = enviar(mensaje())

    private fun mensaje(): ByteArray {
        val e = actual()
        return Mensaje(
            Mensaje.STATE, rev, autor, e.mode.name.lowercase(), e.status.name.lowercase(),
            e.elapsed, e.duration
        ).firmar(clave)
    }

    private companion object {
        const val REENVIOS = 2 // además del primer envío
        const val ENTRE_REENVIOS = 100L
        const val REPETICION = 5_000L
        const val PLAZO_ACK = 2_000L
        const val TOLERANCIA = 2_000L

        fun parecidos(a: Estado, b: Estado) = a.status == b.status &&
                (a.status == Status.STOPPED || a.mode == b.mode && a.duration == b.duration &&
                        abs(a.elapsed - b.elapsed) <= TOLERANCIA)

        /**
         * Si a y b están a menos de la tolerancia pero a distinto lado de un cambio de fase: uno
         * está acabando y el otro acaba de empezar.
         */
        fun enElCambioDeFase(a: Estado, b: Estado): Boolean {
            fun distancia(antes: Estado, despues: Estado) =
                (antes.duration - antes.elapsed).coerceAtLeast(0) + despues.elapsed
            return a.mode != b.mode && a.status == b.status &&
                    minOf(distancia(a, b), distancia(b, a)) <= TOLERANCIA
        }

        /** Por bytes UTF-8, como Go: String.compareTo ordena distinto fuera del plano básico. */
        fun comparar(a: String, b: String): Int {
            val x = a.encodeToByteArray()
            val y = b.encodeToByteArray()
            for (i in 0 until minOf(x.size, y.size)) {
                if (x[i] != y[i]) return x[i].toUByte().compareTo(y[i].toUByte())
            }
            return x.size - y.size
        }
    }
}
