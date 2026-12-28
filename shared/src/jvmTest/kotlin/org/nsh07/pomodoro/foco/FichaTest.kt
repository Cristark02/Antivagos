package org.nsh07.pomodoro.foco

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La ficha de F-Droid, con los límites de su documentación. */
class FichaTest {
    private val version = Regex("""app-versionCode = "(\d+)"""")
        .find(File("../gradle/libs.versions.toml").readText())!!.groupValues[1]

    @Test
    fun `la ficha es la de Foco y cabe`() {
        val idiomas = File("../fastlane/metadata/android").listFiles()!!.sorted()
        assertEquals(listOf("en-US", "es-ES"), idiomas.map { it.name })
        for (idioma in idiomas) {
            fun texto(nombre: String) = File(idioma, nombre).readText().trim()
            assertEquals("Antivagos", texto("title.txt"))
            val corta = texto("short_description.txt")
            assertTrue(corta.length in 1..79 && !corta.endsWith("."), "$idioma: $corta")
            assertTrue(texto("full_description.txt").length in 1..4000, "$idioma")
            assertTrue(texto("changelogs/$version.txt").length in 1..500, "$idioma")
        }
    }
}
