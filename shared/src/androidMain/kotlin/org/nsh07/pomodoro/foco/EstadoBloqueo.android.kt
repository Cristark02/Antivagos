package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.data.StateRepository

@Composable
actual fun EstadoBloqueo(abrirAjustes: () -> Unit) {
    if (LocalInspectionMode.current) return
    val bloqueo = koinInject<Bloqueo>()
    val apps = koinInject<BloqueoApps>()
    val ambito = rememberCoroutineScope()
    val situacion by bloqueo.situacion.collectAsStateWithLifecycle()
    val situacionApps by apps.situacion.collectAsStateWithLifecycle()
    val sesion by koinInject<StateRepository>().timerState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        ambito.launch(Dispatchers.Default) { apps.comprobar() }
        onPauseOrDispose {}
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Personaje(caraDe(sesion), 64.dp)
        lineasDeEstado(situacion, situacionApps).forEach { linea ->
            TextButton(
                onClick = abrirAjustes,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (linea.falta) colorScheme.error
                    else colorScheme.onSurfaceVariant
                )
            ) { Text(stringResource(linea.texto)) }
        }
    }
}
