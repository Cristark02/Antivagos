package org.nsh07.pomodoro.foco

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.POINT
import com.sun.jna.platform.win32.WinDef.RECT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import java.awt.Rectangle

@Suppress("FunctionName")
private interface Pantalla32 : StdCallLibrary {
    fun GetDpiForWindow(ventana: HWND): Int
    fun WindowFromPoint(punto: POINT.ByValue): HWND?
}

private val pantalla32 by lazy { Native.load("user32", Pantalla32::class.java) }
private val user32 get() = User32.INSTANCE

private const val RAIZ = 2
private const val AVANZADO = "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Advanced"
private val once = System.getProperty("os.name").endsWith("11")

internal fun cajaDe(ventana: HWND): Rectangle? {
    val r = RECT()
    return if (user32.GetWindowRect(ventana, r)) r.toRectangle() else null
}

/** La ventana entera que recibiría un clic ahí. */
internal fun ventanaEn(x: Int, y: Int): HWND? =
    pantalla32.WindowFromPoint(POINT.ByValue(x, y))?.let { user32.GetAncestor(it, RAIZ) }

/** Las barras de tareas de ahora mismo, primero la principal. Ninguna si el Explorador no está. */
internal fun leerBarras(): List<Barra> = try {
    val centrada = once && deRegistro(AVANZADO, "TaskbarAl", 1) == 1
    val widgets = once && deRegistro(AVANZADO, "TaskbarDa", 1) == 1
    val otras = generateSequence(user32.FindWindowEx(null, null, "Shell_SecondaryTrayWnd", null)) {
        user32.FindWindowEx(null, it, "Shell_SecondaryTrayWnd", null)
    }
    (sequenceOf(user32.FindWindow("Shell_TrayWnd", null)) + otras)
        .mapNotNull { leerBarra(it ?: return@mapNotNull null, centrada, widgets) }.toList()
} catch (_: LinkageError) { // un Windows 10 muy antiguo
    emptyList()
}

internal fun leerBarra(barra: HWND, centrada: Boolean, widgets: Boolean): Barra? {
    fun hija(madre: HWND?, clase: String) = madre?.let { user32.FindWindowEx(it, null, clase, null) }
    val caja = cajaDe(barra)?.takeIf { user32.IsWindowVisible(barra) } ?: return null
    val monitor = WinUser.MONITORINFOEX()
    val cual = user32.MonitorFromWindow(barra, WinUser.MONITOR_DEFAULTTONEAREST)
    if (!user32.GetMonitorInfo(cual, monitor).booleanValue()) return null
    val iconos = hija(hija(barra, "ReBarWindow32"), "MSTaskSwWClass") ?: hija(hija(barra, "WorkerW"), "MSTaskListWClass")
    val escala = pantalla32.GetDpiForWindow(barra) / 96f
    // En varios puntos: el propio relojito, un globo o un menú tapan alguno, pero no todos
    val libre = (1..9 step 2).any { ventanaEn(caja.x + caja.width * it / 10, caja.y + caja.height / 2) == barra }
    return Barra(
        Native.toString(monitor.szDevice), monitor.rcMonitor.toRectangle(), caja, escala,
        huecosDe(
            caja, escala, hija(barra, "Start")?.let(::cajaDe), iconos?.let(::cajaDe),
            hija(barra, "TrayNotifyWnd")?.let(::cajaDe), once, centrada, widgets
        ),
        tapada = !libre
    )
}
