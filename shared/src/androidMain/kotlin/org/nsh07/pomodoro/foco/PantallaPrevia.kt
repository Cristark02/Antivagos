package org.nsh07.pomodoro.foco

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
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
import org.koin.compose.koinInject

private fun nombre(permiso: Permiso) = when (permiso) {
    Permiso.RED_LOCAL -> @SuppressLint("InlinedApi") Manifest.permission.ACCESS_LOCAL_NETWORK
    Permiso.AVISOS -> @SuppressLint("InlinedApi") Manifest.permission.POST_NOTIFICATIONS
}

/**
 * La explicación previa a pedir [permiso], cuando toca enseñarla.
 *
 * @param desdeAjustes si Android ya no deja preguntar, abre sus ajustes para la app
 */
@Composable
fun PantallaPrevia(permiso: Permiso, desdeAjustes: Boolean = false) {
    val foco = koinInject<Control>()
    val pantalla by foco.pantalla.collectAsStateWithLifecycle()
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

    if (pantalla != permiso) return
    AlertDialog(
        onDismissRequest = foco::rechazar,
        title = { Text(permiso.titulo) },
        text = {
            val siNo = permiso.siNo.replaceFirstChar { it.lowercase() }
            Text("${permiso.texto}\n\nSi dices que no: $siNo.")
        },
        confirmButton = {
            TextButton(onClick = { if (foco.aceptar() != null) pedir.launch(nombre(permiso)) }) {
                Text("Continuar")
            }
        },
        dismissButton = { TextButton(onClick = foco::rechazar) { Text("Ahora no") } }
    )
}
