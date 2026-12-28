package org.nsh07.pomodoro.foco

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Las mismas palabras que el ordenador: palabras_test.go compara las suyas con el mismo fichero. */
class PalabrasTest {
    /** Los textos de la app que dicen cada una. */
    private val usos = mapOf(
        "foco" to listOf("focus"),
        "descanso_corto" to listOf("short_break"),
        "descanso_largo" to listOf("long_break"),
        "empezar" to listOf("start", "play"),
        "pausar" to listOf("pause"),
        "seguir" to listOf("foco_seguir"),
        "saltar" to listOf("skip", "skip_to_next"),
        "parar" to listOf("stop", "restart"),
        "sin_limite" to listOf("infinite_focus"),
    )

    @Test
    fun `las palabras son las del ordenador`() {
        val comunes = Json.parseToJsonElement(File("../foco/vectors/palabras.json").readText()).jsonObject
        assertEquals(comunes.keys, usos.keys)
        val texto = Regex("""<string name="(\w+)">([^<]*)</string>""")
        val textos = listOf("strings.xml", "foco.xml")
            .flatMap { texto.findAll(File("src/commonMain/composeResources/values-es/$it").readText()) }
            .associate { it.groupValues[1] to it.groupValues[2] }
        for ((clave, nombres) in usos) for (nombre in nombres)
            assertEquals(comunes.getValue(clave).jsonPrimitive.content, textos[nombre], nombre)
    }

    @Test
    fun `se sigue lo que esta a medias y se empieza lo que no`() {
        assertFalse(TimerState().aMedias)
        assertTrue(TimerState(timeStr = "24:10").aMedias)
        assertFalse(TimerState(timeStr = "24:10", timerRunning = true).aMedias)
        // Tras saltar, el descanso aún no ha empezado
        assertFalse(TimerState(timeStr = "05:00", totalTime = 300_000).aMedias)
        assertFalse(TimerState(timeStr = "00:00", infiniteFocus = true).aMedias)
    }
}
