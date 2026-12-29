package org.nsh07.pomodoro.foco

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El relojito, dibujado. Con MUESTRAS=1 guarda las imágenes en build/muestras. */
class DibujoRelojitoTest {
    private val casos = mapOf(
        "parado" to vistazoDe(TimerState(), 25 * MINUTO),
        "foco" to vistazoDe(TimerState(timeStr = "12:30", timerRunning = true, currentFocusCount = 2), 12 * MINUTO + 30_000),
        "pausa" to vistazoDe(TimerState(timeStr = "12:30", currentFocusCount = 2), 12 * MINUTO + 30_000),
        "descanso" to vistazoDe(
            TimerState(TimerMode.SHORT_BREAK, "03:10", 5 * MINUTO, true, currentFocusCount = 2), 3 * MINUTO + 10_000
        ),
        "largo" to vistazoDe(
            TimerState(timeStr = "1439:59", totalTime = Long.MAX_VALUE, timerRunning = true, infiniteFocus = true, totalFocusCount = 12, currentFocusCount = 7), 0
        ),
    )

    private fun pintar(v: Vistazo, claro: Boolean, escala: Float, alto: Int): Image =
        ImageComposeScene((112 * escala).toInt(), (alto * escala).toInt(), Density(escala)) {
            DibujoRelojito(v, claro)
        }.use { escena ->
            repeat(10) { // los dibujos llegan un poco después
                escena.render(it * 100_000_000L)
                Thread.sleep(10)
            }
            escena.render(2_000_000_000L)
        }

    /** Cuántos píxeles tienen el coral de las etapas, en la mitad derecha de abajo o en todo el ancho */
    private fun coral(imagen: Image): Int {
        val mapa = Bitmap.makeFromImage(imagen)
        val quiero = listOf(Marca.CORAL.red, Marca.CORAL.green, Marca.CORAL.blue).map { (it * 255).toInt() }
        return (mapa.width * 2 / 5 until mapa.width).sumOf { x ->
            (mapa.height / 2 until mapa.height).count { y ->
                val c = mapa.getColor(x, y)
                listOf(c shr 16 and 255, c shr 8 and 255, c and 255).zip(quiero).all { (a, b) -> abs(a - b) < 6 }
            }
        }
    }

    @Test
    fun `las etapas van en coral en el foco, en claro y en oscuro, a cualquier escala`() {
        for (claro in listOf(true, false)) for (escala in listOf(1f, 1.25f, 1.5f)) for (alto in listOf(28, 40)) {
            val fotos = casos.mapValues { (_, v) -> pintar(v, claro, escala, alto) }
            if (System.getenv("MUESTRAS") == "1") fotos.forEach { (nombre, foto) ->
                val donde = File("../build/muestras").apply { mkdirs() }
                val tono = if (claro) "claro" else "oscuro"
                File(donde, "relojito-$tono-${(escala * 100).toInt()}-alto$alto-$nombre.png")
                    .writeBytes(foto.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            val que = "claro=$claro $escala $alto"
            assertEquals(0, coral(fotos.getValue("parado")), que)
            assertEquals(0, coral(fotos.getValue("descanso")), que)
            val mitad = coral(fotos.getValue("foco"))
            assertTrue(mitad > 0, que)
            assertTrue(mitad > coral(pintar(casos.getValue("foco").copy(etapas = listOf(1f, 0.1f, 0f, 0f)), claro, escala, alto)), que)
        }
    }
}
