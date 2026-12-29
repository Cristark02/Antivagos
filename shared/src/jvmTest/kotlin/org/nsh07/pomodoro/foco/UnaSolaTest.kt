package org.nsh07.pomodoro.foco

import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnaSolaTest {
    private val carpeta = Files.createTempDirectory("av").toFile()
    private val avisos = AtomicInteger()
    private val primera = UnaSola(File(carpeta, "sub"))

    @AfterTest
    fun cerrar() {
        primera.close()
        carpeta.deleteRecursively()
    }

    private fun avisada(veces: Int) {
        repeat(200) { if (avisos.get() < veces) Thread.sleep(10) }
        assertEquals(veces, avisos.get())
    }

    /** Solo la primera sigue: es quien abre el nodo y la red. */
    @Test
    fun `la segunda no sigue y avisa a la primera`() {
        assertTrue(primera.abrir { avisos.incrementAndGet() })
        repeat(2) {
            UnaSola(File(carpeta, "sub")).use { otra ->
                assertFalse(otra.abrir { error("no es la primera") })
            }
            avisada(it + 1)
        }
    }

    @Test
    fun `si la primera se cerro de golpe, la siguiente abre`() {
        File(carpeta, "sub").mkdirs()
        File(carpeta, "sub/ventana.sock").writeText("resto")
        File(carpeta, "sub/abierta.lock").writeText("")
        assertTrue(primera.abrir { avisos.incrementAndGet() })
        UnaSola(File(carpeta, "sub")).use { assertFalse(it.abrir {}) }
        avisada(1)
    }

    @Test
    fun `al cerrarse deja sitio a otra`() {
        assertTrue(primera.abrir {})
        primera.close()
        UnaSola(File(carpeta, "sub")).use { assertTrue(it.abrir {}) }
    }
}
