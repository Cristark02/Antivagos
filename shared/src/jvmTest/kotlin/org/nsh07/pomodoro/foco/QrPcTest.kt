package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.use
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.awt.Color
import java.io.File
import javax.swing.JFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** El QR para emparejar desde Windows. */
class QrPcTest {
    private val caso = Json.parseToJsonElement(File("../foco/vectors/qr.json").readText()).jsonObject
    private fun dato(nombre: String) = caso.getValue(nombre).jsonPrimitive.content

    private fun leer(imagen: Image): String {
        val mapa = Bitmap.makeFromImage(imagen)
        val puntos = IntArray(mapa.width * mapa.height) { mapa.getColor(it % mapa.width, it / mapa.width) }
        val fuente = RGBLuminanceSource(mapa.width, mapa.height, puntos)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(fuente))).text
    }

    @Test
    fun `lo que se pinta lo lee otra biblioteca y es lo mismo que en Linux`() {
        for (lado in listOf(240, 375)) ImageComposeScene(lado, lado) {
            DibujoQr(enlaceDeEmparejar(dato("key")), Modifier.fillMaxSize())
        }.use { assertEquals(dato("pair"), leer(it.render())) }
    }

    @Test
    fun `el movil entiende el enlace`() {
        assertEquals(EnlaceFoco.Pair(dato("key")), leerEnlace(enlaceDeEmparejar(dato("key"))))
    }

    @Test
    fun `se oculta solo al minuto`() = runBlocking {
        val visto = mutableListOf<Int>()
        var pasado = 0L
        cuentaAtras(esperar = { pasado += it }) { visto += it }
        assertEquals(60_000, pasado)
        assertEquals((60 downTo 0).toList(), visto)
    }

    @Test
    fun `si se cierra antes, la cuenta se para`() {
        runBlocking {
            val visto = mutableListOf<Int>()
            assertFailsWith<CancellationException> {
                cuentaAtras(esperar = { throw CancellationException() }) { visto += it }
            }
            assertEquals(listOf(60), visto)
        }
    }

    @Suppress("FunctionName")
    private interface Mirar : StdCallLibrary {
        fun GetWindowDisplayAffinity(ventana: HWND, modo: IntByReference): Boolean
    }

    @Test
    fun `mientras se ve, la ventana no se puede capturar`() {
        if (currentOS != OS.WINDOWS) return
        val user32 = Native.load("user32", Mirar::class.java)
        for (transparente in listOf(false, true)) {
            // Existe para Windows, pero no se llega a enseñar
            val ventana = JFrame().apply {
                isUndecorated = transparente
                if (transparente) background = Color(0, 0, 0, 0)
                pack()
            }
            fun modo() = IntByReference(-1)
                .also { assertTrue(user32.GetWindowDisplayAffinity(HWND(Native.getWindowPointer(ventana)), it)) }.value
            try {
                assertTrue(dejarCapturar(ventana, false))
                assertTrue(modo() != 0)
                assertTrue(dejarCapturar(ventana, true))
                assertEquals(0, modo())
            } finally {
                ventana.dispose()
            }
        }
    }

    /** Ni a la salida, ni a un fichero, ni al portapapeles. */
    @Test
    fun `el QR no sale de la ventana`() {
        val codigo = File("src/jvmMain/kotlin/org/nsh07/pomodoro/foco/QrPc.kt").readText()
        for (no in listOf("println", "Log", "File(", "ImageIO", "Clipboard", "encodeToData"))
            assertTrue(no !in codigo, no)
        assertTrue("SinCapturas()" in codigo)
    }
}
