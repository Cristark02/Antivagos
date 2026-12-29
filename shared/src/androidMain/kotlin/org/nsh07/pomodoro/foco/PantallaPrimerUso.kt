package org.nsh07.pomodoro.foco

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_apps_no
import tomato.shared.generated.resources.foco_apps_restringido_texto
import tomato.shared.generated.resources.foco_paso
import tomato.shared.generated.resources.foco_paso_avisos_boton
import tomato.shared.generated.resources.foco_paso_avisos_hecho
import tomato.shared.generated.resources.foco_paso_bloquear_boton
import tomato.shared.generated.resources.foco_paso_emparejar_boton
import tomato.shared.generated.resources.foco_paso_listo
import tomato.shared.generated.resources.foco_paso_saltar
import tomato.shared.generated.resources.foco_paso_siguiente
import tomato.shared.generated.resources.foco_repetir
import tomato.shared.generated.resources.foco_repetir_texto
import tomato.shared.generated.resources.foco_webs_no

/** La guía rápida, en lugar de la app mientras duran. */
@Composable
fun PantallaPrimerUso(primerUso: PrimerUso, paso: Paso) {
    val foco = koinInject<Control>()
    val codigo by foco.codigo.collectAsStateWithLifecycle()
    BackHandler(onBack = primerUso::anterior)
    Surface(color = colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            // Con el desplazamiento de cada paso por separado
            key(paso) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    DibujoGuia(paso, ValueAnimator.areAnimatorsEnabled())
                    Text(
                        stringResource(Res.string.foco_paso, paso.ordinal + 1, Paso.entries.size),
                        style = typography.labelLarge,
                        color = colorScheme.primary
                    )
                    val textos = textosDe(paso, emparejado = codigo != null)
                    Text(stringResource(textos.titulo), style = typography.headlineMedium)
                    Text(
                        stringResource(textos.texto),
                        style = typography.bodyLarge,
                        color = colorScheme.onSurfaceVariant
                    )
                    when (paso) {
                        Paso.QUE_HACE -> {}
                        Paso.EMPAREJAR -> Emparejar(foco, codigo != null)
                        Paso.EMPEZAR -> Avisos(foco)
                        Paso.BLOQUEAR -> Bloquear(foco)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                val ultimo = paso == Paso.entries.last()
                if (!ultimo) TextButton(onClick = primerUso::saltar) {
                    Text(stringResource(Res.string.foco_paso_saltar))
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = primerUso::siguiente) {
                    Text(
                        stringResource(
                            if (ultimo) Res.string.foco_paso_listo
                            else Res.string.foco_paso_siguiente
                        )
                    )
                }
            }
        }
    }
}

/** @param estado cómo ha quedado, si ya se puede decir
 *  @param boton null si ya no hay nada que hacer */
@Composable
private fun Accion(estado: String?, boton: String?, alPulsar: () -> Unit) {
    if (estado != null) Text(estado, style = typography.bodyLarge, color = colorScheme.primary)
    if (boton != null) FilledTonalButton(onClick = alPulsar) { Text(boton) }
}

@Composable
private fun Emparejar(foco: Control, emparejado: Boolean) {
    DialogosEmparejar(foco)
    if (!emparejado)
        Accion(null, stringResource(Res.string.foco_paso_emparejar_boton), foco::buscar)
}

@Composable
private fun Bloquear(foco: Control) {
    val bloqueo = koinInject<Bloqueo>()
    val apps = koinInject<BloqueoApps>()
    val distracciones = koinInject<Distracciones>()
    val ambito = rememberCoroutineScope()
    val webs by bloqueo.situacion.collectAsStateWithLifecycle()
    val respuesta by bloqueo.respuestaVpn.collectAsStateWithLifecycle()
    val situacionApps by apps.situacion.collectAsStateWithLifecycle()
    var volvioSin by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        ambito.launch(Dispatchers.Default) { apps.comprobar() }
        onPauseOrDispose {}
    }
    LaunchedEffect(situacionApps) { if (!situacionApps.faltaAlgo) volvioSin = false }
    PantallasPreviasBloqueo { volvioSin = true }

    val resumen = resumen(webs, respuesta, situacionApps)
    val apagado = webs == Situacion.APAGADO && situacionApps == SituacionApps.APAGADO
    val textos = if (apagado) emptyList() else listOfNotNull(
        stringResource(resumen.general),
        resumen.webs?.let { stringResource(Res.string.foco_webs_no) + ". " + stringResource(it) },
        resumen.apps?.let { stringResource(Res.string.foco_apps_no) + ". " + stringResource(it) },
        if (volvioSin && situacionApps.faltaAlgo) stringResource(Res.string.foco_apps_restringido_texto)
        else null,
    )
    Accion(
        estado = textos.joinToString("\n\n").ifEmpty { null },
        boton = if (apagado || resumen.webs != null || resumen.apps != null)
            stringResource(Res.string.foco_paso_bloquear_boton) else null,
        alPulsar = {
            if (webs == Situacion.SIN_PERMISO) foco.pedir(Permiso.VPN)
            else ambito.launch {
                withContext(Dispatchers.Default) { distracciones.activar(true) }?.let(foco::pedir)
            }
        }
    )
}

@Composable
private fun Avisos(foco: Control) {
    val falta = Permiso.AVISOS in permisosQueFaltan(emparejado = false)
    PantallaPrevia(Permiso.AVISOS, desdeAjustes = true)
    Accion(
        estado = if (falta) null else stringResource(Res.string.foco_paso_avisos_hecho),
        boton = if (falta) stringResource(Res.string.foco_paso_avisos_boton) else null,
        alPulsar = { foco.pedir(Permiso.AVISOS) }
    )
}

/** En Ajustes, para volver a ver los pasos. */
@Composable
fun RepetirPrimerUso() {
    if (LocalInspectionMode.current) return
    val primerUso = koinInject<PrimerUso>()
    SegmentedListItem(
        supportingContent = { Text(stringResource(Res.string.foco_repetir_texto)) },
        shapes = segmentedListItemShapes(0, 1),
        colors = listItemColors,
        onClick = primerUso::repetir
    ) { Text(stringResource(Res.string.foco_repetir)) }
}
