package org.nsh07.pomodoro.foco

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.data.Topic
import org.nsh07.pomodoro.service.FakePreferenceRepository
import org.nsh07.pomodoro.service.FakeTopicRepository
import org.nsh07.pomodoro.ui.settingsScreen.components.colorSchemes
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los colores de Antivagos: los mismos que en el ordenador, y no se le imponen a quien ya eligió. */
class ColoresTest {
    private val comunes = Json.parseToJsonElement(File("../foco/marca/colores.json").readText()).jsonObject
        .mapValues { (_, c) -> c.jsonObject.mapValues { it.value.jsonPrimitive.content } }

    private fun Color.texto() = "#%06X".format(toArgb() and 0xFFFFFF)

    private fun ColorScheme.papel(nombre: String): Color {
        // Color es una clase de valor: su lectura lleva un sufijo
        val lee = ColorScheme::class.java.methods.first {
            it.name.startsWith("get" + nombre.replaceFirstChar(Char::uppercase) + "-") && it.parameterCount == 0
        }
        return Color((lee.invoke(this) as Long).toULong())
    }

    @Test
    fun `los colores son los comunes`() {
        val marca = comunes.getValue("marca")
        assertEquals(marca.values.toList(), listOf(Marca.VERDE, Marca.CORAL, Marca.CREMA).map { it.texto() })
        for ((tema, esquema) in mapOf("claro" to Marca.claro, "oscuro" to Marca.oscuro))
            for ((papel, color) in comunes.getValue(tema))
                assertEquals(color, esquema.papel(papel).texto(), "$tema: $papel")
    }

    @Test
    fun `con el tema negro el fondo es negro y se lee igual`() {
        val negro = esquemaDeMarca(Marca.VERDE, oscuro = true, negro = true)!!
        assertEquals(Color.Black, negro.surface)
        assertEquals(Color.Black, negro.background)
        for (texto in listOf(negro.onSurface, negro.onSurfaceVariant, negro.primary, negro.tertiary, negro.error))
            assertTrue((texto.luminance() + 0.05f) / 0.05f >= 4.5f)
    }

    @Test
    fun `la marca solo sale con su color`() {
        assertEquals(Marca.claro, esquemaDeMarca(Marca.VERDE, oscuro = false, negro = false))
        assertEquals(Marca.oscuro, esquemaDeMarca(Marca.VERDE, oscuro = true, negro = false))
        assertNull(esquemaDeMarca(Color.White, oscuro = false, negro = false)) // los del fondo de pantalla
        assertNull(esquemaDeMarca(Color(0xffb0c6ff), oscuro = false, negro = false))
        assertEquals(Marca.VERDE, colorSchemes.first().color)
    }

    private fun alAbrir(preferencias: FakePreferenceRepository): Color = runBlocking {
        val estado = StateRepository(preferencias, FakeTopicRepository(Topic.defaultTopic))
        withTimeout(5_000) { estado.topicLoaded.first { it } }
        val color = estado.settingsState.value.colorScheme
        assertEquals(color, preferencias.getColorPreference("color_scheme"))
        color
    }

    @Test
    fun `quien no ha elegido color estrena los de Antivagos`() = runBlocking {
        assertEquals(Marca.VERDE, alAbrir(FakePreferenceRepository(1)))
        // La versión anterior guardaba el blanco sin que nadie lo eligiera
        val antes = FakePreferenceRepository(1).apply { saveColorPreference("color_scheme", Color.White) }
        assertEquals(Marca.VERDE, alAbrir(antes))
    }

    @Test
    fun `quien ya eligio un color lo conserva`() = runBlocking {
        val azul = Color(0xffb0c6ff)
        assertEquals(azul, alAbrir(FakePreferenceRepository(1).apply { saveColorPreference("color_scheme", azul) }))
    }

    @Test
    fun `los colores del fondo de pantalla elegidos despues se quedan`() = runBlocking {
        val preferencias = FakePreferenceRepository(1)
        alAbrir(preferencias)
        preferencias.saveColorPreference("color_scheme", Color.White)
        assertEquals(Color.White, alAbrir(preferencias))
    }
}
