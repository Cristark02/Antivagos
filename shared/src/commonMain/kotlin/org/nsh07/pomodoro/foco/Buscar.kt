package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cómo va la búsqueda del ordenador al emparejar. */
enum class Busqueda { BUSCANDO, ENCONTRADO, NO_ENCONTRADO }

// Los dos únicos mensajes sin firma, ver foco/docs/arquitectura.md. No llevan ningún dato.
internal const val BUSCA = """{"type":"find"}"""
internal const val AQUI = """{"type":"here"}"""
private const val PREGUNTAS = 4

/** Pregunta por la wifi si hay algún ordenador con Foco, durante [plazo] milisegundos como mucho. */
suspend fun hayOrdenador(abrir: () -> Red, plazo: Long): Boolean = withContext(Dispatchers.IO) {
    try {
        val red = abrir()
        coroutineScope {
            // Empieza ya, aunque se acabe de cancelar: si no, nadie cerraría la red
            val preguntas = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    repeat(PREGUNTAS) {
                        red.enviar(BUSCA.encodeToByteArray())
                        delay(plazo / PREGUNTAS)
                    }
                } finally {
                    red.cerrar() // desbloquea recibir
                }
            }
            while (red.recibir().decodeToString() != AQUI) Unit
            preguntas.cancel()
            true
        }
    } catch (_: Exception) {
        ensureActive()
        false // sin wifi, o se ha acabado el plazo
    }
}
