package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.foco.Status.RUNNING
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val SEGUNDO = 1_000L

/** Lo que hace cómoda la app de Windows: el QR si el móvil no contesta y lo que se dice una vez. */
class UsarPcTest {
    @Test
    fun `pasados 2 s sin respuesta se nota, y con una tardia deja de notarse`() {
        val w = Mundo()
        val pc = w.equipo("pc")
        assertFalse(pc.nodo.sinRespuesta())
        pc.nodo.cambio(foco(RUNNING, 0))
        w.pasa(SEGUNDO)
        assertFalse(pc.nodo.sinRespuesta())
        w.pasa(2 * SEGUNDO)
        assertTrue(pc.nodo.sinRespuesta())
        w.equipo("movil")
        w.pasa(6 * SEGUNDO) // le llega la repetición y contesta
        assertFalse(pc.nodo.sinRespuesta())
    }

    @Test
    fun `el QR de sincronizar lleva la cuenta de ahora`() {
        val w = Mundo()
        val pc = w.equipo("pc")
        assertNull(pc.nodo.firmado(), "sin ningún cambio no hay nada que llevar")
        pc.nodo.cambio(foco(RUNNING, 0))
        w.pasa(9 * SEGUNDO)
        val enlace = assertIs<EnlaceFoco.Sync>(leerEnlace(enlaceDeSincronizar(pc.nodo.firmado()!!)))
        val movil = w.equipo("movil")
        assertEquals(Recibido.APLICADO, movil.nodo.recibirQr(enlace.datos))
        assertEquals(RUNNING, movil.nodo.estado().status)
        assertEquals(9 * SEGUNDO, movil.nodo.estado().elapsed)
    }

    @Test
    fun `lo que se dice una vez no se repite al reiniciar`() {
        val d = Files.createTempDirectory("antivagos").toFile()
        try {
            val f = File(d, "foco.properties")
            AlmacenEscritorio(f).run {
                assertFalse(primerUsoVisto || bandejaExplicada || sinAvisoQr)
                primerUsoVisto = true
                bandejaExplicada = true
                sinAvisoQr = true
            }
            AlmacenEscritorio(f).run { assertTrue(primerUsoVisto && bandejaExplicada && sinAvisoQr) }
        } finally {
            d.deleteRecursively()
        }
    }

    /** La autoría y la donación de Tomato siguen, diciendo para quién son. */
    @Test
    fun `en Windows se habla de Antivagos`() {
        val pantallas = File("src/jvmMain/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (texto in listOf("open_tomato", "quit_tomato", "tomato_foss", "bmc_desc", "help_with_translation"))
            assertTrue("string.$texto" !in pantallas, texto)
        assertTrue("Nishant Mishra" in File("src/jvmMain/kotlin/org/nsh07/pomodoro/di/AboutButtons.kt").readText().substringAfter("package "))
        val paquete = File("../desktopApp/build.gradle.kts").readText()
        assertTrue("vendor = \"Antivagos\"" in paquete)
        assertTrue(Regex("copyright = .*Nishant Mishra").containsMatchIn(paquete))
    }
}
