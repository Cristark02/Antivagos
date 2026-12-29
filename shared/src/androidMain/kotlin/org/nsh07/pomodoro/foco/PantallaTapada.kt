package org.nsh07.pomodoro.foco

import android.content.pm.PackageManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.ui.theme.TomatoTheme
import org.nsh07.pomodoro.utils.millisecondsToStr
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_tapada_boton
import tomato.shared.generated.resources.foco_tapada_pausa
import tomato.shared.generated.resources.foco_tapada_quedan
import tomato.shared.generated.resources.foco_tapada_texto
import tomato.shared.generated.resources.foco_tapada_titulo

/** Lo que se pone delante de una app elegida durante el foco, con el tema que tenga Foco. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PantallaTapada(estado: StateRepository, tapada: StateFlow<String?>, alInicio: () -> Unit) {
    val ajustes by estado.settingsState.collectAsStateWithLifecycle()
    TomatoTheme(
        darkTheme = when (ajustes.theme) {
            "dark" -> true
            "light" -> false
            else -> isSystemInDarkTheme()
        },
        seedColor = ajustes.colorScheme,
        blackTheme = ajustes.blackTheme
    ) {
        val paquete by tapada.collectAsStateWithLifecycle()
        val entrada = remember { Animatable(0.8f) }
        val muelle = motionScheme.slowSpatialSpec<Float>()
        LaunchedEffect(Unit) { entrada.animateTo(1f, muelle) }

        Surface(color = colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .graphicsLayer {
                            scaleX = entrada.value
                            scaleY = entrada.value
                        }
                ) {
                    val sesion by estado.timerState.collectAsStateWithLifecycle()
                    Personaje(caraDe(sesion), 112.dp)
                    LaApp(paquete)
                    CuentaAtras(estado)
                }
                Button(
                    onClick = alInicio,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                ) {
                    Text(
                        stringResource(Res.string.foco_tapada_boton),
                        style = typography.titleMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CuentaAtras(estado: StateRepository) {
    val sesion by estado.timerState.collectAsStateWithLifecycle()
    if (sesion.infiniteFocus) return // no hay nada que contar
    val quedan by estado.time.collectAsStateWithLifecycle()
    val grosor = with(LocalDensity.current) { 14.dp.toPx() }
    val trazo = remember(grosor) { Stroke(grosor, cap = StrokeCap.Round) }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(max = 260.dp)) {
        CircularWavyProgressIndicator(
            progress = {
                if (sesion.totalTime <= 0) 0f
                else (1f - quedan.toFloat() / sesion.totalTime).coerceIn(0f, 1f)
            },
            color = colorDelAnillo,
            trackColor = colorScheme.secondaryContainer,
            stroke = trazo,
            trackStroke = trazo,
            amplitude = { if (sesion.timerRunning) 1f else 0f }, // en pausa se alisa
            wavelength = 48.dp,
            gapSize = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                millisecondsToStr(quedan.coerceAtLeast(0)),
                style = typography.displayLarge,
                color = colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                stringResource(
                    if (sesion.timerRunning) Res.string.foco_tapada_quedan
                    else Res.string.foco_tapada_pausa
                ),
                style = typography.titleMedium,
                color = colorScheme.primary
            )
        }
    }
}

/** Cuántas veces se ha tapado algo: cada una lleva su frase. */
private var veces = 0

/** El icono de la app en una galleta que gira despacio, y qué pasa con ella. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LaApp(paquete: String?) {
    val paquetes = LocalContext.current.packageManager
    val (nombre, icono) = remember(paquete) {
        try {
            val app = paquetes.getApplicationInfo(paquete.orEmpty(), 0)
            app.loadLabel(paquetes).toString() to
                    app.loadIcon(paquetes).toBitmap(144, 144).asImageBitmap()
        } catch (_: PackageManager.NameNotFoundException) {
            null to null
        }
    }
    val frase = remember(paquete) { fraseDe(veces++) }
    val giro by rememberInfiniteTransition().animateFloat(
        0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing))
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icono != null) Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(96.dp)
                    .graphicsLayer { rotationZ = giro }
                    .background(
                        colorScheme.tertiaryContainer, MaterialShapes.Cookie12Sided.toShape()
                    )
            )
            Image(icono, contentDescription = null, Modifier.size(48.dp))
        }
        Text(
            if (nombre != null) stringResource(frase, nombre)
            else stringResource(Res.string.foco_tapada_titulo),
            style = typography.headlineLarge,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (nombre != null) Text(
            stringResource(Res.string.foco_tapada_texto, nombre),
            style = typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
