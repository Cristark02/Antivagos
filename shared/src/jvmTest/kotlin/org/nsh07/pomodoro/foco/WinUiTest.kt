package org.nsh07.pomodoro.foco

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.nsh07.pomodoro.foco.winui.ColoresWin
import org.nsh07.pomodoro.foco.winui.colorDelCirculo
import org.nsh07.pomodoro.foco.winui.esquemaWin
import org.nsh07.pomodoro.foco.winui.paletaWin
import org.nsh07.pomodoro.foco.winui.palabraDe
import org.nsh07.pomodoro.foco.winui.queHacer
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El aspecto de Windows 11: solo en Windows, con el coral de acento y legible. */
class WinUiTest {
    private val paletas = listOf(false to false, true to false, true to true)
        .map { (oscuro, negro) -> paletaWin(oscuro, negro, null) }

    private fun contraste(texto: Color, fondo: Color): Float {
        val a = texto.compositeOver(fondo).luminance() + 0.05f
        val b = fondo.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }

    private val ColoresWin.fondos: List<Color>
        get() {
            val capa = capa.compositeOver(fondo)
            return listOf(fondo, capa, tarjeta.compositeOver(capa))
        }

    @Test
    fun `el acento es el coral`() {
        for (c in paletas) assertEquals(Marca.CORAL, c.acento)
    }

    @Test
    fun `el circulo es coral en el foco, tambien con otro color elegido, y no en los descansos`() {
        val otro = paletaWin(false, false, Marca.oscuro)
        assertNotEquals(Marca.CORAL, otro.acento)
        for (c in paletas + otro) {
            assertEquals(Marca.CORAL, colorDelCirculo(TimerMode.FOCUS, c))
            for (modo in listOf(TimerMode.SHORT_BREAK, TimerMode.LONG_BREAK))
                assertNotEquals(Marca.CORAL, colorDelCirculo(modo, c))
        }
    }

    @Test
    fun `todo se lee`() {
        for (c in paletas) {
            for (fondo in c.fondos) for (texto in listOf(c.texto, c.textoSuave, c.textoAcento, c.fallo))
                assertTrue(contraste(texto, fondo) >= 4.5f, "oscuro=${c.oscuro}: $texto en $fondo")
            assertTrue(contraste(c.sobreAcento, c.acento) >= 4.5f)
            val e = esquemaWin(c, null)
            for ((texto, fondo) in listOf(
                e.onPrimary to e.primary, e.onSurface to e.surface, e.onSurfaceVariant to e.surfaceBright,
                e.onSecondaryContainer to e.secondaryContainer, e.onPrimaryContainer to e.primaryContainer,
                e.primary to e.surfaceBright,
            )) {
                assertEquals(1f, fondo.alpha) // lo de debajo no puede asomar en los avisos
                assertTrue(contraste(texto, fondo) >= 4.5f, "oscuro=${c.oscuro}: $texto en $fondo")
            }
        }
    }

    @Test
    fun `el tema negro tiene el fondo negro`() = assertEquals(Color.Black, paletaWin(true, true, null).fondo)

    @Test
    fun `cada cara y cada estado dicen algo`() {
        assertEquals(Cara.entries.size, Cara.entries.map { palabraDe(it).key }.toSet().size)
        for (s in SituacionPc.entries) {
            val vaBien = s == SituacionPc.LISTO || s == SituacionPc.BLOQUEANDO
            if (vaBien) assertNull(queHacer(s)) else assertNotNull(queHacer(s), "$s")
        }
    }

    /** Sin [LocalAspecto], las piezas y las pantallas son las de siempre. */
    @Test
    fun `Android no usa el aspecto de Windows`() {
        for (carpeta in listOf("src/androidMain", "../androidApp/src")) File(carpeta).walk()
            .filter { it.extension == "kt" }
            .forEach { assertTrue("LocalAspecto" !in it.readText() && "winui" !in it.readText(), it.name) }
    }
}
