/**
 * Las piezas de Material con las esquinas y el tamaño de Windows si hay [LocalAspecto]. En Android
 * son las de Material, sin cambios: las pantallas solo cambian de `import`.
 */
package org.nsh07.pomodoro.foco.piezas

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.nsh07.pomodoro.foco.LocalAspecto
import androidx.compose.material3.Button as BotonMaterial
import androidx.compose.material3.FilledTonalButton as BotonTonalMaterial
import androidx.compose.material3.FilledTonalIconButton as BotonIconoMaterial
import androidx.compose.material3.FilledTonalToggleButton as BotonDobleTonalMaterial
import androidx.compose.material3.Switch as InterruptorMaterial
import androidx.compose.material3.TextButton as BotonTextoMaterial
import androidx.compose.material3.ToggleButton as BotonDobleMaterial

private val CUATRO = RoundedCornerShape(4.dp)
private val enWindows @Composable get() = LocalAspecto.current != null

@Composable
private fun formas(de: ButtonShapes) = if (enWindows) ButtonShapes(CUATRO, CUATRO) else de

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    thumbContent: (@Composable () -> Unit)? = null,
    colors: SwitchColors = SwitchDefaults.colors(),
) {
    val aspecto = LocalAspecto.current
    if (aspecto != null) aspecto.Interruptor(checked, enabled, onCheckedChange)
    else InterruptorMaterial(
        checked = checked, onCheckedChange = onCheckedChange, thumbContent = thumbContent,
        enabled = enabled, colors = colors
    )
}

@Composable
fun Button(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = BotonMaterial(
    onClick = onClick, shapes = formas(shapes), modifier = modifier, enabled = enabled,
    colors = LocalAspecto.current?.coloresDeBoton() ?: ButtonDefaults.buttonColors(), content = content
)

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = // el de Material no es ContentPadding
        if (enWindows) ButtonDefaults.ContentPadding else ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    content: @Composable RowScope.() -> Unit,
) = BotonTonalMaterial(
    onClick = onClick, shapes = formas(shapes), modifier = modifier, colors = colors,
    contentPadding = contentPadding, content = content
)

@Composable
fun TextButton(
    onClick: () -> Unit,
    shapes: ButtonShapes,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = BotonTextoMaterial(onClick = onClick, shapes = formas(shapes), modifier = modifier, content = content)

@Composable
fun FilledTonalIconButton(
    onClick: () -> Unit,
    shapes: IconButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) = BotonIconoMaterial(
    onClick = onClick, shapes = if (enWindows) IconButtonShapes(CUATRO, CUATRO) else shapes,
    modifier = modifier, enabled = enabled, colors = colors, interactionSource = interactionSource,
    content = content
)

@Composable
fun ToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buttonSize: ToggleButtonSize = ToggleButtonSize.Small,
    shapes: ToggleButtonShapes = ToggleButtonDefaults.shapesFor(buttonSize),
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(),
    content: @Composable RowScope.() -> Unit,
) = BotonDobleMaterial(
    checked = checked, onCheckedChange = onCheckedChange, modifier = modifier,
    buttonSize = buttonSize, enabled = enabled,
    shapes = if (enWindows) ToggleButtonShapes(CUATRO, CUATRO, CUATRO) else shapes, colors = colors,
    content = content
)

@Composable
fun FilledTonalToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = if (enWindows) BotonDobleTonalMaterial(
    checked = checked, onCheckedChange = onCheckedChange, modifier = modifier,
    shapes = ToggleButtonShapes(CUATRO, CUATRO, CUATRO), content = content
) else BotonDobleTonalMaterial(
    checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, content = content
)
