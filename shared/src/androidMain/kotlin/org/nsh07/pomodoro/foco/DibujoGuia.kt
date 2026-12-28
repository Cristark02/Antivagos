package org.nsh07.pomodoro.foco

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

private val AZUL = Color(0xFF1F4A73)
private val AMARILLO = Color(0xFFFFC857)
private val LINEA = Stroke(width = 4f, cap = StrokeCap.Round)

/** El dibujo de un paso. Se mueve una vez y se queda en la imagen final; quieto si así está el móvil. */
@Composable
fun DibujoGuia(paso: Paso, modifier: Modifier = Modifier) {
    var t by remember(paso) { mutableFloatStateOf(0f) }
    LaunchedEffect(paso) { animarGuia(ValueAnimator.areAnimatorsEnabled()) { t = it } }
    val tinta = colorScheme.onSurface
    val acento = colorScheme.primary
    Canvas(modifier.fillMaxWidth().aspectRatio(320f / 180f)) {
        scale(size.width / 320f, pivot = Offset.Zero) {
            for (trazo in escena(paso, t)) pintar(trazo, if (trazo.color == Tono.ACENTO) acento else tinta)
        }
    }
}

private fun DrawScope.pintar(trazo: Trazo, color: Color) {
    val (tipo, a, b, c, d) = trazo
    val alfa = trazo.alfa
    when (tipo) {
        Tipo.CAJA -> drawRoundRect(
            color, Offset(a, b), Size(c, d), CornerRadius(minOf(8f, c / 2, d / 2)), LINEA, alfa
        )
        Tipo.PLACA -> drawRoundRect(color, Offset(a, b), Size(c, d), CornerRadius(4f), alpha = alfa)
        Tipo.LINEA -> drawLine(color, Offset(a, b), Offset(c, d), 4f, StrokeCap.Round, alpha = alfa)
        Tipo.ARCO -> drawArc(
            color, -90f, 360 * d, false, Offset(a - c, b - c), Size(2 * c, 2 * c), alfa, LINEA
        )
        Tipo.PUNTO -> drawCircle(color, c, Offset(a, b), alfa)
        Tipo.FLECHA -> drawPath(Path().apply {
            moveTo(a - 0.3f * c, b - c / 2)
            lineTo(a + 0.55f * c, b)
            lineTo(a - 0.3f * c, b + c / 2)
            close()
        }, color, alfa)
        Tipo.LOGO -> translate(a - c / 2, b - c / 2) {
            scale(c / 100, pivot = Offset.Zero) { logo(alfa) }
        }
    }
}

/** El logo de `foco/marca/`, sobre 100 x 100. */
private fun DrawScope.logo(alfa: Float) {
    drawRoundRect(AZUL, Offset(2f, 2f), Size(96f, 96f), CornerRadius(22f), alpha = alfa)
    translate(10.22f, 11f) {
        scale(0.78f, pivot = Offset.Zero) {
            drawPath(Path().apply {
                moveTo(29f, 82f)
                lineTo(29f, 42f)
                arcTo(Rect(Offset(53f, 42f), 24f), 180f, 90f, false)
                lineTo(73f, 18f)
            }, AMARILLO, alfa, Stroke(width = 18f, cap = StrokeCap.Round))
            drawCircle(AMARILLO, 13f, Offset(63f, 54f), alfa)
        }
    }
}
