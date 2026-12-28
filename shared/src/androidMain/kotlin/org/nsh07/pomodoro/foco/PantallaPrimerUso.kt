package org.nsh07.pomodoro.foco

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_paso
import tomato.shared.generated.resources.foco_paso_avisos_boton
import tomato.shared.generated.resources.foco_paso_avisos_hecho
import tomato.shared.generated.resources.foco_paso_bloquear
import tomato.shared.generated.resources.foco_paso_bloquear_boton
import tomato.shared.generated.resources.foco_paso_bloquear_texto
import tomato.shared.generated.resources.foco_paso_emparejar
import tomato.shared.generated.resources.foco_paso_emparejar_boton
import tomato.shared.generated.resources.foco_paso_emparejar_hecho
import tomato.shared.generated.resources.foco_paso_emparejar_texto
import tomato.shared.generated.resources.foco_paso_empezar
import tomato.shared.generated.resources.foco_paso_saltar
import tomato.shared.generated.resources.foco_paso_siguiente
import tomato.shared.generated.resources.foco_repetir
import tomato.shared.generated.resources.foco_repetir_texto

/** Los tres pasos del primer uso, en lugar de la app mientras duran. */
@Composable
fun PantallaPrimerUso(primerUso: PrimerUso, paso: Paso) {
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
                    Text(
                        stringResource(Res.string.foco_paso, paso.ordinal + 1, Paso.entries.size),
                        style = typography.labelLarge,
                        color = colorScheme.primary
                    )
                    when (paso) {
                        Paso.EMPAREJAR -> PasoEmparejar()
                        Paso.BLOQUEAR -> PasoBloquear()
                        Paso.AVISOS -> PasoAvisos()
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
                            if (ultimo) Res.string.foco_paso_empezar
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
private fun Contenido(
    titulo: String, texto: String, estado: String?, boton: String?, alPulsar: () -> Unit
) {
    Text(titulo, style = typography.headlineMedium)
    Text(texto, style = typography.bodyLarge, color = colorScheme.onSurfaceVariant)
    if (estado != null) Text(estado, style = typography.bodyLarge, color = colorScheme.primary)
    if (boton != null) FilledTonalButton(onClick = alPulsar) { Text(boton) }
}

@Composable
private fun PasoEmparejar() {
    val foco = koinInject<Control>()
    val codigo by foco.codigo.collectAsStateWithLifecycle()
    DialogosEmparejar(foco)
    Contenido(
        stringResource(Res.string.foco_paso_emparejar),
        stringResource(Res.string.foco_paso_emparejar_texto),
        estado = if (codigo != null) stringResource(Res.string.foco_paso_emparejar_hecho) else null,
        boton = if (codigo == null) stringResource(Res.string.foco_paso_emparejar_boton) else null,
        alPulsar = foco::buscar
    )
}

@Composable
private fun PasoBloquear() {
    val foco = koinInject<Control>()
    val bloqueo = koinInject<Bloqueo>()
    val situacion by bloqueo.situacion.collectAsStateWithLifecycle()
    val respuesta by bloqueo.respuestaVpn.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        onPauseOrDispose {}
    }
    PantallaPreviaVpn()
    Contenido(
        stringResource(Res.string.foco_paso_bloquear),
        stringResource(Res.string.foco_paso_bloquear_texto),
        estado = if (situacion == Situacion.APAGADO) null
        else stringResource(textoDelBloqueo(situacion, respuesta)),
        boton = if (situacion == Situacion.APAGADO || situacion == Situacion.SIN_PERMISO)
            stringResource(Res.string.foco_paso_bloquear_boton) else null,
        alPulsar = {
            if (situacion == Situacion.SIN_PERMISO || bloqueo.activar(true)) foco.pedir(Permiso.VPN)
        }
    )
}

@Composable
private fun PasoAvisos() {
    val foco = koinInject<Control>()
    val falta = Permiso.AVISOS in permisosQueFaltan(emparejado = false)
    PantallaPrevia(Permiso.AVISOS, desdeAjustes = true)
    Contenido(
        Permiso.AVISOS.titulo,
        Permiso.AVISOS.texto,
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
