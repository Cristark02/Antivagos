package org.nsh07.pomodoro.foco

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** foco.xml guarda el código y el id del móvil: ni a la nube ni al móvil nuevo. */
class CopiaTest {
    private fun raiz(fichero: String): Element = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder().parse(File("../androidApp/src/main/res/xml/$fichero")).documentElement

    private fun excluye(e: Element): Boolean {
        val reglas = e.getElementsByTagName("exclude")
        return (0 until reglas.length).map { reglas.item(it) as Element }.any {
            it.getAttribute("domain") == "sharedpref" && it.getAttribute("path") == "foco.xml"
        }
    }

    @Test
    fun `ninguna copia se lleva el emparejamiento`() {
        assertTrue(excluye(raiz("backup_rules.xml")), "Android 11 o anterior")
        val nuevas = raiz("data_extraction_rules.xml")
        for (tipo in listOf("cloud-backup", "device-transfer")) {
            val regla = nuevas.getElementsByTagName(tipo).item(0) as Element?
            assertTrue(regla != null && excluye(regla), tipo)
        }
    }
}
