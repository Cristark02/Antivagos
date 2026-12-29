package org.nsh07.pomodoro.foco

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PersonajeTest {
    private val modos = mapOf(
        "focus" to TimerMode.FOCUS,
        "short_break" to TimerMode.SHORT_BREAK,
        "long_break" to TimerMode.LONG_BREAK,
    )

    /** personaje_test.go compara las suyas con el mismo fichero. */
    @Test
    fun `pone la misma cara que en el ordenador`() {
        val casos = Json.parseToJsonElement(File("../foco/vectors/caras.json").readText())
            .jsonObject.getValue("casos").jsonArray.map { it.jsonObject }
        assertTrue(casos.size >= 7)
        for (caso in casos) {
            fun dato(clave: String) = caso.getValue(clave).jsonPrimitive.content
            val estado = TimerState(
                timerMode = modos.getValue(dato("modo")),
                timerRunning = dato("estado") == "running",
                timeStr = if (dato("estado") == "stopped") "25:00" else "24:10",
                totalTime = 1_500_000
            )
            assertEquals(dato("cara"), caraDe(estado).name.lowercase(), caso.toString())
        }
    }

    @Test
    fun `las frases rotan y ninguna se repite seguida`() {
        val vuelta = List(FRASES.size) { fraseDe(it) }
        assertTrue(FRASES.size in 3..4)
        assertEquals(FRASES.toSet(), vuelta.toSet())
        assertEquals(FRASES.first(), fraseDe(FRASES.size))
    }

    @Test
    fun `cada frase nombra la app, y el estado va aparte y sin bromas`() {
        for (idioma in listOf("values", "values-es")) {
            val textos = Regex("""<string name="(\w+)">([^<]*)</string>""")
                .findAll(File("src/commonMain/composeResources/$idioma/foco.xml").readText())
                .associate { it.groupValues[1] to it.groupValues[2] }
            for (frase in FRASES) assertTrue("%1\$s" in textos.getValue(frase.key), frase.key)
            // La fase se lee siempre, también sin cuenta atrás
            val estado = textos.getValue("foco_tapada_texto")
            assertTrue(textos.getValue("foco_tapada_titulo") in estado, estado)
            assertFalse(estado in FRASES.map { textos[it.key] })
        }
    }
}
