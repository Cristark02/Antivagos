package org.nsh07.pomodoro.foco

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EnlacesTest {
    @Test
    fun `los enlaces de Acerca de llevan a ficheros que existen`() {
        val base = "$CODIGO_FUENTE/blob/HEAD/"
        for (enlace in listOf(PRIVACIDAD, CREDITOS)) {
            assertTrue(enlace.startsWith(base), enlace)
            assertTrue(File("..", enlace.removePrefix(base)).isFile, enlace)
        }
    }

    /** Quien tenga un problema con Foco no debe acabar en el chat de Tomato. */
    @Test
    fun `Acerca de lleva a Foco y no al chat de Tomato`() {
        val pantalla = File(
            "src/commonMain/kotlin/org/nsh07/pomodoro/ui/settingsScreen/screens/AboutScreen.kt"
        ).readText()
        for (enlace in listOf("CODIGO_FUENTE", "PRIVACIDAD", "CREDITOS")) {
            assertTrue("openUri($enlace)" in pantalla, enlace)
        }
        assertTrue("discord.gg" !in pantalla)
    }

    @Test
    fun `el nombre es Antivagos en todos los idiomas`() {
        val nombre = Regex("""<string name="app_name(?:_plus)?"[^>]*>([^<]*)<""")
        val nombres = File("src/commonMain/composeResources").walk()
            .filter { it.name == "strings.xml" }
            .flatMap { f -> nombre.findAll(f.readText()).map { it.groupValues[1] } }
        assertEquals(setOf("Antivagos"), nombres.toSet())
    }
}
