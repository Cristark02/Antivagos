package org.nsh07.pomodoro.foco.winui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.materialkolor.material3.rememberDynamicColorScheme
import org.nsh07.pomodoro.foco.LocalAspecto
import org.nsh07.pomodoro.foco.Marca
import org.nsh07.pomodoro.ui.theme.AppFonts
import org.nsh07.pomodoro.ui.theme.LocalAppFonts
import org.nsh07.pomodoro.ui.theme.LocalBlackTheme
import org.nsh07.pomodoro.ui.theme.LocalDarkTheme

/** Los colores de WinUI 3, con el coral de acento. */
data class ColoresWin(
    val oscuro: Boolean,
    val fondo: Color,
    val capa: Color, // el contenido, sobre el fondo
    val tarjeta: Color,
    val borde: Color,
    val texto: Color,
    val textoSuave: Color,
    val textoApagado: Color,
    val control: Color,
    val bordeControl: Color,
    val encima: Color,
    val pulsado: Color,
    val pista: Color,
    val fallo: Color,
    val textoAcento: Color, // el coral solo no se lee sobre claro
    val acento: Color = Marca.CORAL,
    val sobreAcento: Color = Color(0xFF1B1F1D),
)

val WinClaro = ColoresWin(
    oscuro = false,
    fondo = Color(0xFFF3F3F3), capa = Color(0x80FFFFFF), tarjeta = Color(0xB3FFFFFF), borde = Color(0x14000000),
    texto = Color(0xE4000000), textoSuave = Color(0x9E000000), textoApagado = Color(0x5C000000),
    control = Color(0xB3FFFFFF), bordeControl = Color(0x24000000), encima = Color(0x0A000000), pulsado = Color(0x06000000),
    pista = Color(0x14000000), fallo = Color(0xFFC42B1C), textoAcento = Color(0xFFB13A28),
)
val WinOscuro = ColoresWin(
    oscuro = true,
    fondo = Color(0xFF202020), capa = Color(0x4D3A3A3A), tarjeta = Color(0x0DFFFFFF), borde = Color(0x1A000000),
    texto = Color(0xFFFFFFFF), textoSuave = Color(0xC8FFFFFF), textoApagado = Color(0x5DFFFFFF),
    control = Color(0x0FFFFFFF), bordeControl = Color(0x18FFFFFF), encima = Color(0x0FFFFFFF), pulsado = Color(0x0AFFFFFF),
    pista = Color(0x18FFFFFF), fallo = Color(0xFFFF99A4), textoAcento = Marca.CORAL,
)

val LocalWin = staticCompositionLocalOf { WinClaro }

/** @param elegido los colores que salen del que haya elegido el usuario, o null con los de Antivagos */
fun paletaWin(oscuro: Boolean, negro: Boolean, elegido: ColorScheme?): ColoresWin {
    val base = if (!oscuro) WinClaro else if (negro) WinOscuro.copy(fondo = Color.Black, capa = Color.Black) else WinOscuro
    return if (elegido == null) base
    else base.copy(acento = elegido.primary, sobreAcento = elegido.onPrimary, textoAcento = elegido.primary)
}

/** Para las pantallas de Tomato. Los fondos van sin transparencia: hay avisos que se ponen encima de otra cosa. */
fun esquemaWin(c: ColoresWin, elegido: ColorScheme?): ColorScheme {
    val capa = c.capa.compositeOver(c.fondo)
    val tarjeta = c.tarjeta.compositeOver(capa)
    val control = c.pista.compositeOver(tarjeta)
    val suave = c.textoSuave.compositeOver(tarjeta)
    val texto = c.texto.compositeOver(tarjeta)
    return (elegido ?: if (c.oscuro) Marca.oscuro else Marca.claro).copy(
        primary = c.textoAcento, onPrimary = if (c.oscuro || elegido != null) c.sobreAcento else Color.White,
        primaryContainer = c.acento.copy(alpha = 0.2f).compositeOver(tarjeta), onPrimaryContainer = texto,
        secondary = suave, onSecondary = capa, secondaryContainer = control, onSecondaryContainer = texto,
        tertiary = suave, onTertiary = capa, tertiaryContainer = control, onTertiaryContainer = texto,
        error = c.fallo, onError = if (c.oscuro) Color.Black else Color.White,
        background = capa, onBackground = texto, surface = capa, onSurface = texto,
        surfaceVariant = control, onSurfaceVariant = suave, surfaceTint = Color.Transparent,
        outline = suave, outlineVariant = c.bordeControl.compositeOver(tarjeta),
        inverseSurface = texto, inverseOnSurface = capa, inversePrimary = c.acento,
        surfaceDim = c.fondo, surfaceBright = tarjeta, surfaceContainerLowest = tarjeta, surfaceContainerLow = capa,
        surfaceContainer = capa, surfaceContainerHigh = tarjeta, surfaceContainerHighest = control,
    )
}

/** De verdad quieto: es lo que pide quien quita las animaciones en Windows. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object SinMovimiento : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val formas = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(4.dp), medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp), extraLarge = RoundedCornerShape(8.dp),
    largeIncreased = RoundedCornerShape(8.dp), extraLargeIncreased = RoundedCornerShape(8.dp),
    extraExtraLarge = RoundedCornerShape(8.dp)
)

private val letras = LetraWin.run {
    Typography(
        displayLarge = titular, displayMedium = titular, displaySmall = titular,
        headlineLarge = titular, headlineMedium = titular, headlineSmall = subtitulo,
        titleLarge = subtitulo, titleMedium = fuerte, titleSmall = fuerte,
        bodyLarge = cuerpo, bodyMedium = nota, bodySmall = nota,
        labelLarge = cuerpo, labelMedium = nota, labelSmall = nota
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TemaWin(oscuro: Boolean, semilla: Color, negro: Boolean, contenido: @Composable () -> Unit) {
    val dinamico = rememberDynamicColorScheme(seedColor = semilla, isDark = oscuro)
    val elegido = dinamico.takeIf { semilla != Marca.VERDE && semilla != Color.White }
    val c = remember(oscuro, negro, elegido) { paletaWin(oscuro, negro, elegido) }
    CompositionLocalProvider(
        LocalWin provides c,
        LocalAspecto provides AspectoWin,
        LocalAppFonts provides AppFonts(letraTitulo, letraTexto, letraTexto),
        LocalDarkTheme provides oscuro,
        LocalBlackTheme provides negro,
    ) {
        MaterialExpressiveTheme(
            colorScheme = remember(c) { esquemaWin(c, elegido) },
            typography = letras,
            shapes = formas,
            motionScheme = if (conAnimaciones) MotionScheme.standard() else SinMovimiento,
            content = contenido
        )
    }
}
