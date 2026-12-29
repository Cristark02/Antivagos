package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_estado_bloqueando
import tomato.shared.generated.resources.foco_estado_listo
import tomato.shared.generated.resources.foco_pc_fallo
import tomato.shared.generated.resources.foco_pc_restos
import tomato.shared.generated.resources.foco_pc_sin_servicio

internal val SituacionPc.texto: StringResource
    get() = when (this) {
        SituacionPc.LISTO -> Res.string.foco_estado_listo
        SituacionPc.BLOQUEANDO -> Res.string.foco_estado_bloqueando
        SituacionPc.SIN_SERVICIO -> Res.string.foco_pc_sin_servicio
        SituacionPc.FALLO -> Res.string.foco_pc_fallo
        SituacionPc.RESTOS -> Res.string.foco_pc_restos
    }

@Composable
actual fun EstadoBloqueo(abrirAjustes: () -> Unit) {
    val foco = koinInject<Escritorio>()
    val situacion by foco.situacion.collectAsState()
    val lista by foco.servicios.lista.collectAsState()
    val falta = situacion != SituacionPc.LISTO && situacion != SituacionPc.BLOQUEANDO
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(
            onClick = abrirAjustes,
            colors = ButtonDefaults.textButtonColors(
                contentColor = if (falta) colorScheme.error else colorScheme.onSurfaceVariant
            )
        ) { Text(stringResource(textoDelBloqueoPc(situacion, lista))) }
        TextButton(
            onClick = abrirAjustes,
            colors = ButtonDefaults.textButtonColors(contentColor = colorScheme.onSurfaceVariant)
        ) { Text(stringResource(textoDeConexion(foco.control))) }
    }
}
