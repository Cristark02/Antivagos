package org.nsh07.pomodoro.foco

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.sun.jna.CallbackReference
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.COM.Unknown
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinDef.HICON
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.foco.winui.Icono
import org.nsh07.pomodoro.foco.winui.nombreDe
import org.nsh07.pomodoro.service.TimerHelper
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import org.nsh07.pomodoro.utils.logError
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.app_name
import tomato.shared.generated.resources.infinite_focus
import tomato.shared.generated.resources.paused
import tomato.shared.generated.resources.skip_to_next
import java.awt.Color
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.Window
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/** El tiempo en el icono de la barra de tareas y en su título, y dos botones al pasar el ratón. */
@Composable
internal fun IconoEnBarra(ventana: Window) {
    val repositorio = koinInject<StateRepository>()
    val ayudante = koinInject<TimerHelper>()
    LaunchedEffect(ventana) {
        val barra = IconoBarra(HWND(Native.getWindowPointer(ventana)), ayudante::onAction)
        val lado = (16 * ventana.graphicsConfiguration.defaultTransform.scaleX).roundToInt()
        combine(repositorio.timerState, repositorio.time) { estado, queda ->
            vistazoDe(estado, queda) to botonesDe(estado)
        }.distinctUntilChanged().collect { (v, botones) ->
            (ventana as? java.awt.Frame)?.title = tituloDe(v)
            val claro = barraClara()
            barra.poner(progresoDe(v), listOf(
                Boton(botones.signo, getString(botones.texto), botones.accion, true),
                Boton(Icono.SALTAR, getString(Res.string.skip_to_next), TimerAction.SkipTimer(true), botones.sePuedeSaltar),
            ).map { it.copy(lado = lado, claro = claro) })
        }
    }
}

internal fun nombreDe(v: Vistazo): StringResource = if (v.sinLimite) Res.string.infinite_focus else nombreDe(v.modo)

/** Windows lo enseña al pasar por el icono. Sin nada empezado, solo el nombre. */
internal suspend fun tituloDe(v: Vistazo): String = listOfNotNull(
    getString(nombreDe(v)).takeIf { v.activo }, v.tiempo.takeIf { v.activo },
    getString(Res.string.paused).takeIf { v.aMedias }, getString(Res.string.app_name)
).joinToString(" · ")

/** La barra puede ser clara con las apps en oscuro, y al revés. */
internal fun barraClara(): Boolean = deRegistro(
    "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "SystemUsesLightTheme", 1
) != 0

internal fun deRegistro(clave: String, valor: String, deSerie: Int): Int = try {
    Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, clave, valor)
} catch (_: Win32Exception) {
    deSerie
} catch (_: RuntimeException) { // no es un número
    deSerie
}

internal data class Boton(
    val signo: String, val texto: String, val accion: TimerAction, val sePuede: Boolean,
    val lado: Int = 16, val claro: Boolean = false,
)

/** Un signo de la letra de iconos de Windows, sin fondo. */
internal fun signoPng(signo: String, lado: Int, claro: Boolean): ByteArray {
    val imagen = BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB)
    val g = imagen.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.color = if (claro) Color.BLACK else Color.WHITE
    val letra = letrasDeIconos.map { Font(it, Font.PLAIN, 1).deriveFont(lado * 0.9f) }
        .firstOrNull { it.canDisplayUpTo(signo) < 0 } ?: g.font
    val dibujo = letra.createGlyphVector(g.fontRenderContext, signo)
    val caja = dibujo.visualBounds
    g.drawGlyphVector(dibujo, (lado / 2f - caja.centerX).toFloat(), (lado / 2f - caja.centerY).toFloat())
    g.dispose()
    return ByteArrayOutputStream().also { ImageIO.write(imagen, "png", it) }.toByteArray()
}

private val letrasDeIconos by lazy {
    val hay = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
    listOf("Segoe Fluent Icons", "Segoe MDL2 Assets").filter { it in hay }
}

@Suppress("FunctionName")
private interface Iconos32 : StdCallLibrary {
    fun CreateIconFromResourceEx(
        datos: ByteArray, largo: Int, icono: Boolean, version: Int, ancho: Int, alto: Int, modo: Int
    ): HICON?
}

private val iconos32 by lazy { Native.load("user32", Iconos32::class.java) }

/** Desde Windows Vista los iconos pueden ser PNG. */
internal fun iconoDe(png: ByteArray, lado: Int): HICON? =
    iconos32.CreateIconFromResourceEx(png, png.size, true, 0x30000, lado, lado, 0)

internal fun soltarIcono(icono: HICON) {
    User32.INSTANCE.DestroyIcon(icono)
}

/** THUMBBUTTON */
@Structure.FieldOrder("mascara", "id", "imagen", "icono", "texto", "modo")
internal open class BotonNativo : Structure() {
    @JvmField var mascara = 2 or 4 or 8 // icono, texto y modo
    @JvmField var id = 0
    @JvmField var imagen = 0
    @JvmField var icono: HICON? = null
    @JvmField var texto = CharArray(260)
    @JvmField var modo = 0
}

/** ITaskbarList3. Los números son el sitio de cada función en su tabla. */
private class ListaDeLaBarra(donde: Pointer) : Unknown(donde) {
    fun iniciar() = _invokeNativeInt(3, arrayOf(pointer))
    fun valor(v: HWND, lleva: Long, total: Long) = _invokeNativeInt(9, arrayOf(pointer, v, lleva, total))
    fun estado(v: HWND, cual: Int) = _invokeNativeInt(10, arrayOf(pointer, v, cual))
    fun crearBotones(v: HWND, b: Array<Structure>) = _invokeNativeInt(15, arrayOf(pointer, v, b.size, b[0].pointer))
    fun cambiarBotones(v: HWND, b: Array<Structure>) = _invokeNativeInt(16, arrayOf(pointer, v, b.size, b[0].pointer))
}

private const val SIN_PROGRESO = 0
private const val NORMAL = 2
private const val EN_PAUSA = 8 // amarillo

/** El botón de una ventana en la barra. Todo lo de Windows va en un hilo, porque el Explorador puede tardar. */
internal class IconoBarra(private val ventana: HWND, private val alTocar: (TimerAction) -> Unit) {
    @Volatile
    private var ultimo: Pair<Progreso, List<Boton>>? = null
    private var puesto: Pair<Progreso, List<Boton>>? = null // solo en el hilo

    init {
        avisos[Pointer.nativeValue(ventana.pointer)] = this
        engancharse(ventana)
        hilo.execute { renovar() }
    }

    fun poner(progreso: Progreso, botones: List<Boton>) {
        ultimo = progreso to botones
        hilo.execute { pintar() }
    }

    private fun pintar() = conBarra { barra ->
        val (progreso, botones) = ultimo ?: return@conBarra
        if (progreso != puesto?.first) when (progreso) {
            Progreso.Nada -> barra.estado(ventana, SIN_PROGRESO)
            is Progreso.De -> {
                barra.estado(ventana, if (progreso.pausa) EN_PAUSA else NORMAL)
                barra.valor(ventana, progreso.mil.toLong(), 1000)
            }
        }
        if (botones != puesto?.second) {
            val nativos = nativos(botones)
            // Solo se crean una vez por botón de la barra: si ya están, no hace nada
            if (puesto == null) barra.crearBotones(ventana, nativos)
            val bien = barra.cambiarBotones(ventana, nativos)
            if (bien < 0) logError("Antivagos", "botones de la barra: ${Integer.toHexString(bien)}")
        }
        puesto = ultimo.takeIf { it == progreso to botones }
    }

    /** Hay un botón nuevo en la barra: la ventana acaba de salir, o el Explorador se ha reiniciado. */
    private fun renovar() {
        puesto = null
        lista?.Release()
        lista = null
        pintar()
    }

    private fun tocado(id: Int) {
        ultimo?.second?.getOrNull(id)?.takeIf { it.sePuede }?.let { alTocar(it.accion) }
    }

    private fun nativos(botones: List<Boton>): Array<Structure> {
        val todos = BotonNativo().toArray(botones.size)
        botones.forEachIndexed { n, boton ->
            (todos[n] as BotonNativo).apply {
                mascara = 2 or 4 or 8
                id = n
                icono = dibujos.getOrPut(Triple(boton.signo, boton.lado, boton.claro)) {
                    iconoDe(signoPng(boton.signo, boton.lado, boton.claro), boton.lado)
                }
                boton.texto.take(259).toCharArray(texto)
                modo = if (boton.sePuede) 0 else 1
                write()
            }
        }
        return todos
    }

    companion object {
        private val hilo = Executors.newSingleThreadExecutor { Thread(it, "barra-de-tareas").apply { isDaemon = true } }
        private val dibujos = HashMap<Triple<String, Int, Boolean>, HICON?>()
        private var lista: ListaDeLaBarra? = null
        private val avisos = ConcurrentHashMap<Long, IconoBarra>()
        private val anteriores = ConcurrentHashMap<Long, Pointer>()
        private val botonCreado by lazy { User32.INSTANCE.RegisterWindowMessage("TaskbarButtonCreated") }

        /** Sin barra, o si Windows no la da, la app sigue igual. */
        private fun conBarra(hacer: (ListaDeLaBarra) -> Unit) {
            try {
                val barra = lista ?: abrir() ?: return
                lista = barra
                hacer(barra)
            } catch (e: LinkageError) {
                logError("Antivagos", "barra de tareas: $e")
            } catch (e: Exception) {
                logError("Antivagos", "barra de tareas: $e")
            }
        }

        private fun abrir(): ListaDeLaBarra? {
            Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED)
            val donde = PointerByReference()
            val bien = Ole32.INSTANCE.CoCreateInstance(
                Guid.GUID("{56FDF344-FD6D-11d0-958A-006097C9A090}"), null, 1,
                Guid.GUID("{EA1AFB91-9E28-4B86-90E9-9E9F8A5EEFAF}"), donde
            )
            if (bien.toInt() < 0) return null
            return ListaDeLaBarra(donde.value).takeIf { it.iniciar() >= 0 }
        }

        /** Uno para todas: Windows lo llama mientras la ventana exista, y no se puede perder. */
        private val mensajes = object : WinUser.WindowProc {
            override fun callback(v: HWND, mensaje: Int, w: WPARAM, l: LPARAM): LRESULT {
                val clave = Pointer.nativeValue(v.pointer)
                val anterior = anteriores[clave] ?: return User32.INSTANCE.DefWindowProc(v, mensaje, w, l)
                when (mensaje) {
                    botonCreado -> avisos[clave]?.let { hilo.execute(it::renovar) }
                    ORDEN -> if ((w.toLong() shr 16).toInt() and 0xFFFF == BOTON_PULSADO) {
                        avisos[clave]?.tocado(w.toLong().toInt() and 0xFFFF)
                        return LRESULT(0)
                    }
                    DESTRUIDA -> {
                        avisos.remove(clave)
                        anteriores.remove(clave)
                    }
                }
                return User32.INSTANCE.CallWindowProc(anterior, v, mensaje, w, l)
            }
        }
        private const val ORDEN = 0x111
        private const val BOTON_PULSADO = 0x1800
        private const val DESTRUIDA = 0x82

        private fun engancharse(ventana: HWND) {
            val clave = Pointer.nativeValue(ventana.pointer)
            if (anteriores.containsKey(clave)) return
            anteriores[clave] = User32.INSTANCE.GetWindowLongPtr(ventana, WinUser.GWL_WNDPROC).toPointer()
            User32.INSTANCE.SetWindowLongPtr(
                ventana, WinUser.GWL_WNDPROC, CallbackReference.getFunctionPointer(mensajes)
            )
        }
    }
}
