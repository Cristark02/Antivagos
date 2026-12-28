package org.nsh07.pomodoro.foco

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
actual fun EstadoBloqueo(abrirAjustes: () -> Unit) {
    if (LocalInspectionMode.current) return
    val bloqueo = koinInject<Bloqueo>()
    val situacion by bloqueo.situacion.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        onPauseOrDispose {}
    }
    TextButton(
        onClick = abrirAjustes,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (situacion.faltaAlgo) colorScheme.error
            else colorScheme.onSurfaceVariant
        )
    ) { Text(stringResource(estadoCorto(situacion))) }
}
