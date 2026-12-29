package org.nsh07.pomodoro.foco

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.POINT
import com.sun.jna.platform.win32.WinUser
import org.jetbrains.compose.resources.painterResource
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.foco.winui.LetraWin
import org.nsh07.pomodoro.foco.winui.WinClaro
import org.nsh07.pomodoro.foco.winui.WinOscuro
import org.nsh07.pomodoro.foco.winui.colorDelCirculo
import java.awt.Rectangle
import java.awt.Window
import kotlin.math.hypot

/** La cara, el tiempo y una raya por foco del ciclo, con la de ahora a medias. */
@Composable
internal fun DibujoRelojito(v: Vistazo, claro: Boolean, modifier: Modifier = Modifier) {
    val c = if (claro) WinClaro else WinOscuro
    val forma = RoundedCornerShape(6.dp)
    // Con fondo propio: la barra puede ser transparente o del color que haya elegido el usuario
    Row(
        modifier.fillMaxSize().clip(forma).background(c.fondo).border(1.dp, c.bordeControl, forma).padding(horizontal = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically
    ) {
        Image(painterResource(v.cara.dibujo), null, Modifier.size(22.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(
                v.tiempo, Modifier.height(16.dp).wrapContentHeight(unbounded = true), color = if (v.enMarcha) c.texto else c.textoSuave, maxLines = 1, softWrap = false,
                style = LetraWin.fuerte.copy(fontSize = 13.sp, lineHeight = 15.sp, fontFeatureSettings = "tnum")
            )
            val color = colorDelCirculo(v.modo, c)
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                val grosor = size.height
                val cada = size.width / v.etapas.size
                val hueco = minOf(3.dp.toPx(), cada / 3)
                val largo = (cada - hueco - grosor).coerceAtLeast(0f) // sin las puntas
                v.etapas.forEachIndexed { n, lleva ->
                    val desde = Offset(n * cada + grosor / 2, grosor / 2)
                    drawLine(c.textoApagado, desde, desde + Offset(largo, 0f), grosor, StrokeCap.Round)
                    if (lleva > 0) drawLine(color, desde, desde + Offset(largo * lleva, 0f), grosor, StrokeCap.Round)
                }
            }
        }
    }
}

private val ENCIMA = HWND(com.sun.jna.Pointer.createConstant(-1L)) // HWND_TOPMOST

/** Sin marco, siempre encima, sin quitar el foco del teclado y sin salir en Alt+Tab. */
internal class VentanaRelojito(
    private val relojito: Relojito,
    private val repositorio: StateRepository,
    private val cursor: () -> POINT = { POINT().also { User32.INSTANCE.GetCursorPos(it) } },
) : Ventanita {
    private var claro by mutableStateOf(barraClara())
    private val ventana = ComposeWindow().apply {
        title = ""
        isUndecorated = true
        isTransparent = true
        isResizable = false
        type = Window.Type.UTILITY // fuera de Alt+Tab y de la barra
        focusableWindowState = false
        isAlwaysOnTop = true
        setContent {
            val estado by repositorio.timerState.collectAsState()
            val queda by repositorio.time.collectAsState()
            Box(Modifier.fillMaxSize().raton()) { DibujoRelojito(vistazoDe(estado, queda), claro) }
        }
    }
    private var id: HWND? = null

    override fun poner(donde: Rectangle) {
        claro = barraClara()
        val mia = id ?: run {
            ventana.addNotify()
            HWND(Native.getWindowPointer(ventana)).also { id = it }
        }
        val estaba = ventana.isVisible
        val enSuSitio = cajaDe(mia) == donde
        if (!enSuSitio) colocar(mia, donde)
        if (!estaba) ventana.isVisible = true
        // La barra también quiere ir encima de todo, y se adelanta cuando se usa
        if (estaba && enSuSitio && ventanaEn(donde.x + donde.width / 2, donde.y + donde.height / 2) != mia) colocar(mia, donde)
    }

    private fun colocar(mia: HWND, r: Rectangle) {
        User32.INSTANCE.SetWindowPos(mia, ENCIMA, r.x, r.y, r.width, r.height, WinUser.SWP_NOACTIVATE)
    }

    override fun esconder() {
        ventana.isVisible = false
    }

    override fun cerrar() {
        ventana.dispose()
    }

    /** Un clic abre la app, y arrastrando se mueve. Con el ratón de Windows: la ventana se mueve a la vez. */
    private fun Modifier.raton() = pointerInput(Unit) {
        val holgura = 4.dp.toPx()
        awaitEachGesture {
            awaitFirstDown()
            val desde = cursor()
            val agarre = desde.x - (id?.let(::cajaDe)?.x ?: desde.x)
            var movido = false
            try {
                do {
                    val pulsado = awaitPointerEvent().changes.any { it.pressed }
                    val ahora = cursor()
                    if (hypot((ahora.x - desde.x).toFloat(), (ahora.y - desde.y).toFloat()) > holgura) movido = true
                    if (movido) relojito.arrastrar(ahora.x, ahora.y, agarre)
                } while (pulsado)
            } finally {
                relojito.soltar()
            }
            if (!movido) Ventana.pedir()
        }
    }
}
