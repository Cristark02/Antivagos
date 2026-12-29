package org.nsh07.pomodoro.foco

import android.animation.ValueAnimator
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.painterResource

/** El tomate. Es decoración: lo que pasa va siempre escrito al lado. */
@Composable
fun Personaje(cara: Cara, lado: Dp, modifier: Modifier = Modifier) = Crossfade(
    targetState = cara,
    modifier = modifier.size(lado),
    animationSpec = if (ValueAnimator.areAnimatorsEnabled()) tween(400) else snap()
) { Image(painterResource(it.dibujo), contentDescription = null, Modifier.size(lado)) }
