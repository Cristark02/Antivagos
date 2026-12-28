package org.nsh07.pomodoro.foco

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Lo que ve quien usa la app habla de Foco. La autoría de Tomato se queda en «Acerca de». */
class IdentidadTest {
    private val foss = File("../androidApp/src/foss/java/org/nsh07/pomodoro")

    @Test
    fun `la copia de seguridad lleva el nombre de Foco`() {
        val copia = File(
            "src/androidMain/kotlin/org/nsh07/pomodoro/data/AndroidBackupRestoreManager.kt"
        ).readText()
        assertTrue("\"antivagos-backup-" in copia)
        assertTrue("tomato-backup" !in copia)
    }

    /** Las traducciones de Foco no están en el Weblate de Tomato. */
    @Test
    fun `Acerca de no pide traducir Tomato`() {
        val botones = File(foss, "ui/settingsScreen/components/AboutButtons.kt").readText()
        assertTrue("weblate" !in botones)
    }

    /** El dinero va a quien hizo Tomato, no a Foco: tiene que decirlo. */
    @Test
    fun `las donaciones dicen para quien son`() {
        for (ruta in listOf(
            "ui/settingsScreen/components/AboutButtons.kt", "billing/TomatoPlusPaywallDialog.kt"
        )) {
            val pantalla = File(foss, ruta).readText()
            assertTrue("Nishant Mishra" in pantalla.substringAfter("package "), ruta)
            assertTrue("R.string.tomato_foss" !in pantalla && "R.string.bmc_desc" !in pantalla, ruta)
        }
    }
}
