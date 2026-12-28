package org.nsh07.pomodoro.foco

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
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
import tomato.shared.generated.resources.foco_apps_bloquear
import tomato.shared.generated.resources.foco_apps_elegir
import tomato.shared.generated.resources.foco_apps_hecho
import tomato.shared.generated.resources.foco_apps_ninguna
import tomato.shared.generated.resources.foco_apps_restringido
import tomato.shared.generated.resources.foco_apps_restringido_texto

private fun abrir(context: Context, accion: String) =
    context.startActivity(Intent(accion, "package:${context.packageName}".toUri()))

/** Explica los dos permisos de bloquear apps, uno tras otro, y abre los ajustes de Android. */
@Composable
internal fun PantallasPreviasApps(foco: Control, apps: BloqueoApps, alVolverSin: () -> Unit) {
    val context = LocalContext.current
    val ambito = rememberCoroutineScope()
    var pedido by rememberSaveable { mutableStateOf<Permiso?>(null) }
    val pedir = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        ambito.launch {
            val falta = withContext(Dispatchers.Default) { apps.comprobar(); apps.falta() }
            if (falta != null) if (falta == pedido) alVolverSin() else foco.pedir(falta)
        }
    }
    for (permiso in listOf(Permiso.USO, Permiso.ENCIMA)) Explicacion(permiso, foco) {
        pedido = permiso
        val accion = if (permiso == Permiso.USO) Settings.ACTION_USAGE_ACCESS_SETTINGS
        else Settings.ACTION_MANAGE_OVERLAY_PERMISSION
        try {
            pedir.launch(Intent(accion, "package:${context.packageName}".toUri()))
        } catch (_: ActivityNotFoundException) {
            pedir.launch(Intent(accion)) // algunos móviles solo tienen la lista de todas las apps
        }
    }
}

/** La parte de Ajustes para bloquear apps: encenderlo, permisos que faltan y cuáles. */
@Composable
fun AppsAjustes() {
    if (LocalInspectionMode.current) return
    val foco = koinInject<Control>()
    val apps = koinInject<BloqueoApps>()
    val context = LocalContext.current
    val ambito = rememberCoroutineScope()
    val situacion by apps.situacion.collectAsStateWithLifecycle()
    val elegidas by apps.elegidas.collectAsStateWithLifecycle()
    val fijo by apps.fijo.collectAsStateWithLifecycle()
    val activado = situacion != SituacionApps.APAGADO
    var volvioSin by rememberSaveable { mutableStateOf(false) }
    var eligiendo by rememberSaveable { mutableStateOf(false) }
    // Leer las instaladas tarda: fuera del hilo de la pantalla
    val todas by produceState(emptyList<App>(), activado, eligiendo) {
        if (activado) value = withContext(Dispatchers.Default) { apps.paraElegir() }
    }

    LifecycleResumeEffect(Unit) {
        ambito.launch(Dispatchers.Default) { apps.comprobar() }
        onPauseOrDispose {}
    }
    LaunchedEffect(situacion) { if (!situacion.faltaAlgo) volvioSin = false }
    PantallasPreviasApps(foco, apps) { volvioSin = true }
    if (eligiendo) ElegirApps(apps, todas, elegidas, fijo) { eligiendo = false }

    fun activar(si: Boolean) {
        ambito.launch {
            withContext(Dispatchers.Default) { apps.activar(si) }?.let(foco::pedir)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val ayuda = volvioSin && situacion.faltaAlgo
        val total = 1 + (if (ayuda) 1 else 0) + (if (activado) 1 else 0)
        SegmentedListItem(
            supportingContent = { Text(stringResource(textoDeLasApps(situacion))) },
            trailingContent = {
                Switch(checked = activado, enabled = !fijo, onCheckedChange = ::activar)
            },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = {
                if (situacion.faltaAlgo) apps.falta()?.let(foco::pedir)
                else if (!fijo) activar(!activado)
            }
        ) { Text(stringResource(Res.string.foco_apps_bloquear)) }

        if (ayuda) SegmentedListItem(
            supportingContent = { Text(stringResource(Res.string.foco_apps_restringido_texto)) },
            shapes = segmentedListItemShapes(1, total),
            colors = listItemColors,
            onClick = { abrir(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }
        ) { Text(stringResource(Res.string.foco_apps_restringido)) }

        if (activado) SegmentedListItem(
            supportingContent = {
                Text(
                    todas.filter { it.paquete in elegidas }.joinToString { it.nombre }
                        .ifEmpty { stringResource(Res.string.foco_apps_ninguna) }
                )
            },
            shapes = segmentedListItemShapes(total - 1, total),
            colors = listItemColors,
            onClick = { eligiendo = true }
        ) { Text(stringResource(Res.string.foco_apps_elegir)) }
    }
}

@Composable
private fun ElegirApps(
    apps: BloqueoApps, todas: List<App>, elegidas: Set<String>, fijo: Boolean, cerrar: () -> Unit
) {
    val ambito = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(Res.string.foco_apps_elegir)) },
        text = {
            LazyColumn {
                items(todas, key = { it.paquete }) { app ->
                    val si = app.paquete in elegidas
                    val sePuede = !(si && fijo)
                    fun cambiar() {
                        ambito.launch(Dispatchers.Default) { apps.elegir(app.paquete, !si) }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = sePuede, onClick = ::cambiar)
                            .padding(vertical = 4.dp)
                    ) {
                        Icono(app.paquete)
                        Text(app.nombre, modifier = Modifier.weight(1f))
                        Checkbox(checked = si, enabled = sePuede, onCheckedChange = { cambiar() })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = cerrar) { Text(stringResource(Res.string.foco_apps_hecho)) }
        }
    )
}

@Composable
private fun Icono(paquete: String) {
    val context = LocalContext.current
    val icono by produceState<ImageBitmap?>(null, paquete) {
        value = withContext(Dispatchers.IO) {
            try {
                context.packageManager.getApplicationIcon(paquete).toBitmap(96, 96).asImageBitmap()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
    val dibujo = icono
    if (dibujo != null) Image(dibujo, contentDescription = null, Modifier.size(36.dp))
    else Column(Modifier.size(36.dp)) {}
}
