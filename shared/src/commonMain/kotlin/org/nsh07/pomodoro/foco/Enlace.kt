package org.nsh07.pomodoro.foco

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Un socket ya abierto. Todo bloquea, y [cerrar] hace que [recibir] lance una excepción. */
interface Red {
    fun enviar(datos: ByteArray)
    fun recibir(): ByteArray
    fun cerrar()
}

enum class Conexion { APAGADA, SIN_PERMISO, SIN_RED, CONECTADA }

/**
 * La red de un móvil que va y viene, como el Enlace del PC. No reintenta por su cuenta, para no
 * despertar el móvil: espera a [hayRed] o a [reintentar].
 */
class Enlace(private val abrir: () -> Red, private val permitido: () -> Boolean) {

    private data class Pedido(val numero: Int, val hayRed: Boolean)

    private val pedido = MutableStateFlow(Pedido(0, true))
    private val salida = Channel<ByteArray>(16, BufferOverflow.DROP_OLDEST)
    private val _conexion = MutableStateFlow(Conexion.APAGADA)
    val conexion: StateFlow<Conexion> = _conexion.asStateFlow()

    /** No bloquea ni falla, se llame desde donde se llame. */
    fun enviar(datos: ByteArray) {
        salida.trySend(datos)
    }

    /** La red ha cambiado, se ha ido o ha vuelto: se cierra lo que hubiera y se abre de nuevo. */
    fun hayRed(hay: Boolean) = pedido.update { Pedido(it.numero + 1, hay) }

    /** Vuelve a probar si no está conectada. */
    fun reintentar() {
        if (_conexion.value != Conexion.CONECTADA) pedido.update { it.copy(numero = it.numero + 1) }
    }

    /** Atiende la red hasta que se cancele. */
    suspend fun servir(alConectar: () -> Unit, alRecibir: (ByteArray) -> Unit) {
        try {
            pedido.collectLatest {
                if (!it.hayRed) _conexion.value = Conexion.SIN_RED
                else sesion(alConectar, alRecibir)
            }
        } finally {
            _conexion.value = Conexion.APAGADA
        }
    }

    private suspend fun sesion(alConectar: () -> Unit, alRecibir: (ByteArray) -> Unit) =
        withContext(Dispatchers.IO) {
            if (!permitido()) {
                _conexion.value = Conexion.SIN_PERMISO
                return@withContext
            }
            try {
                val red = abrir()
                try {
                    // Lo que quedó sin enviar ya es viejo y corregiría mal a los demás
                    while (salida.tryReceive().isSuccess) Unit
                    coroutineScope {
                        launch { for (datos in salida) enviarPor(red, datos) }
                        launch {
                            try {
                                while (true) alRecibir(red.recibir())
                            } catch (e: Exception) {
                                ensureActive() // si es porque se ha cerrado, no es un fallo
                                throw e
                            }
                        }
                        _conexion.value = Conexion.CONECTADA
                        alConectar()
                        try {
                            awaitCancellation()
                        } finally {
                            red.cerrar() // desbloquea recibir
                        }
                    }
                } finally {
                    red.cerrar()
                }
            } catch (e: Exception) {
                ensureActive()
                _conexion.value = motivo(e)
            }
        }

    private fun enviarPor(red: Red, datos: ByteArray) {
        _conexion.value = try {
            red.enviar(datos)
            Conexion.CONECTADA
        } catch (e: Exception) {
            motivo(e)
        }
    }

    /** Android da EPERM cuando falta el permiso de red local. */
    private fun motivo(e: Exception) =
        if (e is SecurityException || "EPERM" in e.message.orEmpty()) Conexion.SIN_PERMISO
        else Conexion.SIN_RED
}
