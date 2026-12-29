package org.nsh07.pomodoro.foco.winui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window

@Suppress("FunctionName")
private interface Dwm : StdCallLibrary {
    fun DwmSetWindowAttribute(ventana: HWND, atributo: Int, valor: IntByReference, largo: Int): Int
}

private val dwm by lazy { Native.load("dwmapi", Dwm::class.java) }

private const val MODO_OSCURO = 20
private const val COLOR = 35 // solo Windows 11: en el 10 no hace nada

/**
 * La barra de título es la de Windows, del color del fondo. Sin Mica: Compose tapa el fondo de la
 * ventana, y con él solo se vería en la barra.
 */
internal fun pintarBarra(ventana: Window, c: ColoresWin) = try {
    val id = HWND(Native.getWindowPointer(ventana))
    val gris = (c.fondo.red * 255).toInt() // los tres iguales: da lo mismo el orden
    dwm.DwmSetWindowAttribute(id, MODO_OSCURO, IntByReference(if (c.oscuro) 1 else 0), 4)
    dwm.DwmSetWindowAttribute(id, COLOR, IntByReference(gris * 0x010101), 4)
    Unit
} catch (_: LinkageError) {
    // Se queda la barra de siempre
}

@Composable
internal fun BarraWin(ventana: Window) {
    val c = LocalWin.current
    LaunchedEffect(ventana, c) { pintarBarra(ventana, c) }
}

@Suppress("FunctionName")
private interface Usuario : StdCallLibrary {
    fun SystemParametersInfoW(accion: Int, dato: Int, valor: IntByReference, avisar: Int): Boolean
}

private const val ANIMACIONES = 0x1042

/** Lo de Configuración, Accesibilidad, Efectos visuales. Se mira al abrir. */
internal val conAnimaciones by lazy {
    try {
        val valor = IntByReference(1)
        Native.load("user32", Usuario::class.java).SystemParametersInfoW(ANIMACIONES, 0, valor, 0)
        valor.value != 0
    } catch (_: LinkageError) {
        true
    }
}
