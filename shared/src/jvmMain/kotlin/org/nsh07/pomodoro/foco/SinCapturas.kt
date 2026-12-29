package org.nsh07.pomodoro.foco

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.win32.StdCallLibrary
import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.awt.Window

@Suppress("FunctionName")
private interface Usuario32 : StdCallLibrary {
    fun SetWindowDisplayAffinity(ventana: HWND, modo: Int): Boolean
}

private val usuario32 by lazy { Native.load("user32", Usuario32::class.java) }

private const val NORMAL = 0
private const val EN_NEGRO = 1 // WDA_MONITOR, en cualquier Windows 10
private const val INVISIBLE = 0x11 // WDA_EXCLUDEFROMCAPTURE, desde la 2004

/** Devuelve si Windows lo ha aceptado. */
internal fun dejarCapturar(ventana: Window, si: Boolean): Boolean = try {
    val id = HWND(Native.getWindowPointer(ventana))
    if (si) usuario32.SetWindowDisplayAffinity(id, NORMAL)
    else usuario32.SetWindowDisplayAffinity(id, INVISIBLE) || usuario32.SetWindowDisplayAffinity(id, EN_NEGRO)
} catch (_: LinkageError) {
    false
}

/** Mientras esté en pantalla, la app no sale en capturas, grabaciones ni pantallas compartidas. */
@Composable
internal fun SinCapturas() {
    if (currentOS != OS.WINDOWS) return
    DisposableEffect(Unit) {
        val ventanas = Window.getWindows().filter { it.isDisplayable }
        ventanas.forEach { dejarCapturar(it, false) }
        onDispose { ventanas.filter { it.isDisplayable }.forEach { dejarCapturar(it, true) } }
    }
}
