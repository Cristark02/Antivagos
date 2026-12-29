package org.nsh07.pomodoro.foco

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_ahora_no
import tomato.shared.generated.resources.foco_continuar
import tomato.shared.generated.resources.foco_si_dices_que_no

private fun nombre(permiso: Permiso) = when (permiso) {
    Permiso.VPN, Permiso.USO, Permiso.ENCIMA -> error("se pide con su propia pantalla de Android")
    Permiso.RED_LOCAL -> @SuppressLint("InlinedApi") Manifest.permission.ACCESS_LOCAL_NETWORK
    Permiso.AVISOS -> @SuppressLint("InlinedApi") Manifest.permission.POST_NOTIFICATIONS
}

/**
 * La explicación previa a pedir [permiso], si Android lo pregunta en un aviso, cuando toca enseñarla.
 *
 * @param desdeAjustes si Android ya no deja preguntar, abre sus ajustes para la app
 */
@Composable
fun PantallaPrevia(permiso: Permiso, desdeAjustes: Boolean = false) {
    val foco = koinInject<Control>()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { si ->
        foco.respuesta(permiso, si)
        if (!si && desdeAjustes &&
            activity?.shouldShowRequestPermissionRationale(nombre(permiso)) == false
        ) context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()
            )
        )
    }

    Explicacion(permiso, foco) { pedir.launch(nombre(permiso)) }
}

/**
 * Como [PantallaPrevia], para la VPN: Android la pide con su propia pantalla.
 *
 * @param alAcabar con la respuesta ya dada, sea la que sea
 */
@Composable
internal fun PantallaPreviaVpn(alAcabar: () -> Unit) {
    val foco = koinInject<Control>()
    val bloqueo = koinInject<Bloqueo>()
    val context = LocalContext.current
    val pedir = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        bloqueo.respuesta()
        alAcabar()
    }

    Explicacion(Permiso.VPN, foco, alRechazar = { bloqueo.rechazada(); alAcabar() }) {
        val intent = VpnService.prepare(context)
        if (intent != null) pedir.launch(intent)
        else {
            bloqueo.respuesta()
            alAcabar()
        }
    }
}

@Composable
internal fun Explicacion(
    permiso: Permiso, foco: Control, alRechazar: () -> Unit = {}, pedir: () -> Unit
) {
    val pantalla by foco.pantalla.collectAsStateWithLifecycle()
    if (pantalla != permiso) return
    val rechazar = {
        foco.rechazar()
        alRechazar()
    }
    AlertDialog(
        onDismissRequest = rechazar,
        title = { Text(permiso.titulo) },
        text = {
            val siNo = permiso.siNo.replaceFirstChar { it.lowercase() }
            Text(stringResource(Res.string.foco_si_dices_que_no, permiso.texto, siNo))
        },
        confirmButton = {
            TextButton(onClick = { if (foco.aceptar() != null) pedir() }) {
                Text(stringResource(Res.string.foco_continuar))
            }
        },
        dismissButton = {
            TextButton(onClick = rechazar) { Text(stringResource(Res.string.foco_ahora_no)) }
        }
    )
}
