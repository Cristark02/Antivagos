package org.nsh07.pomodoro.foco

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cómo va la búsqueda del ordenador al emparejar. */
enum class Busqueda { BUSCANDO, ENCONTRADO, NO_ENCONTRADO }

// Los dos únicos mensajes sin firma, ver foco/docs/arquitectura.md. No llevan ningún dato.
private const val BUSCA = """{"type":"find"}"""
private const val AQUI = """{"type":"here"}"""
private const val PREGUNTAS = 4

/** Pregunta por la wifi si hay algún ordenador con Foco, durante [plazo] milisegundos como mucho. */
suspend fun hayOrdenador(abrir: () -> Red, plazo: Long): Boolean = withContext(Dispatchers.IO) {
    try {
        val red = abrir()
        coroutineScope {
            val preguntas = launch {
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
