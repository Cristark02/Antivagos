package org.nsh07.pomodoro.foco

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowSizeClass
import org.nsh07.pomodoro.data.Topic
import org.nsh07.pomodoro.ui.NavItem
import org.nsh07.pomodoro.ui.Screen
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerState
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2 as anchoDeVerdad

/** Lo que recibe la pantalla del temporizador. */
class DatosTemporizador(
    val estado: TimerState,
    val temas: List<Topic>,
    val tema: Topic,
    val avance: () -> Float,
    val hacer: (TimerAction) -> Unit,
    val nuevoTema: () -> Unit,
    val ajustesDelTema: () -> Unit,
    val abrirAjustes: () -> Unit,
)

/**
 * Las pantallas y piezas que en Windows se dibujan con el aspecto de Windows 11. En Android no hay
 * ninguno, y todo sale como siempre. Ver `foco/winui/` en jvmMain y `Piezas.kt`.
 */
interface Aspecto {
    @Composable
    fun Menu(entradas: List<NavItem>, elegida: Screen?, alElegir: (NavItem) -> Unit)

    @Composable
    fun Temporizador(datos: DatosTemporizador)

    @Composable
    fun Ajustes(ir: (Screen.Settings) -> Unit, borrarEstadisticas: () -> Unit)

    /** Lo de alrededor de las pantallas, junto al menú */
    @Composable
    fun marco(): Modifier

    @Composable
    fun coloresDeBoton(): ButtonColors

    @Composable
    fun Interruptor(puesto: Boolean, sePuede: Boolean, alCambiar: (Boolean) -> Unit)
}

val LocalAspecto = staticCompositionLocalOf<Aspecto?> { null }

/** En Windows los títulos van a la izquierda. */
val alineacionDelTitulo: Alignment.Horizontal
    @Composable get() = if (LocalAspecto.current == null) Alignment.CenterHorizontally else Alignment.Start

/** Como la de Compose, pero en Windows cada pantalla ocupa toda la ventana, sin partirse en dos. */
@Composable
fun currentWindowAdaptiveInfoV2(): WindowAdaptiveInfo {
    val info = anchoDeVerdad()
    if (LocalAspecto.current == null) return info
    val clase = info.windowSizeClass
    return WindowAdaptiveInfo(
        WindowSizeClass(
            minOf(clase.minWidthDp, WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND), clase.minHeightDp
        ),
        info.windowPosture
    )
}
