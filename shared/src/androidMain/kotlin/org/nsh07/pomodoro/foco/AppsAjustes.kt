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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_apps_elegir
import tomato.shared.generated.resources.foco_apps_hecho

internal fun abrir(context: Context, accion: String) =
    context.startActivity(Intent(accion, "package:${context.packageName}".toUri()))

/** Las explicaciones de todo lo que hace falta para bloquear: la VPN y, detrás, lo de las apps. */
@Composable
internal fun PantallasPreviasBloqueo(alVolverSin: () -> Unit) {
    val foco = koinInject<Control>()
    val distracciones = koinInject<Distracciones>()
    val ambito = rememberCoroutineScope()
    PantallaPreviaVpn {
        ambito.launch {
            withContext(Dispatchers.Default) { distracciones.faltaParaApps() }?.let(foco::pedir)
        }
    }
    PantallasPreviasApps(foco, koinInject(), alVolverSin)
}

/** Explica los dos permisos de bloquear apps, uno tras otro, y abre los ajustes de Android. */
@Composable
private fun PantallasPreviasApps(foco: Control, apps: BloqueoApps, alVolverSin: () -> Unit) {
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

@Composable
internal fun ElegirApps(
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
