package org.nsh07.pomodoro.foco

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_buscando
import tomato.shared.generated.resources.foco_buscando_texto
import tomato.shared.generated.resources.foco_cancelar
import tomato.shared.generated.resources.foco_codigo_ayuda
import tomato.shared.generated.resources.foco_codigo_titulo
import tomato.shared.generated.resources.foco_conectado
import tomato.shared.generated.resources.foco_desemparejar
import tomato.shared.generated.resources.foco_encontrado
import tomato.shared.generated.resources.foco_encontrado_texto
import tomato.shared.generated.resources.foco_escribir_codigo
import tomato.shared.generated.resources.foco_falta_permiso
import tomato.shared.generated.resources.foco_guardar
import tomato.shared.generated.resources.foco_leer_qr
import tomato.shared.generated.resources.foco_no_encontrado
import tomato.shared.generated.resources.foco_no_encontrado_texto
import tomato.shared.generated.resources.foco_sin_camara
import tomato.shared.generated.resources.foco_sin_conexion
import tomato.shared.generated.resources.foco_sin_emparejar
import tomato.shared.generated.resources.foco_sin_noticias
import tomato.shared.generated.resources.foco_sin_permiso_red
import tomato.shared.generated.resources.foco_sin_wifi
import tomato.shared.generated.resources.foco_sincronizar
import tomato.shared.generated.resources.foco_volver_a_buscar

private fun textoDe(conexion: Conexion, pcVisto: Boolean) = when (conexion) {
    Conexion.APAGADA -> Res.string.foco_sin_conexion
    Conexion.SIN_PERMISO -> Res.string.foco_sin_permiso_red
    Conexion.SIN_RED -> Res.string.foco_sin_wifi
    Conexion.CONECTADA ->
        if (pcVisto) Res.string.foco_conectado else Res.string.foco_sin_noticias
}

/** La parte de Foco en Ajustes: emparejar, estado de la conexión y permisos que faltan. */
@Composable
fun FocoAjustes() {
    if (LocalInspectionMode.current) return
    val foco = koinInject<Control>()
    val codigo by foco.codigo.collectAsStateWithLifecycle()
    val conexion by foco.conexion.collectAsStateWithLifecycle()

    // El ordenador no avisa de sus cambios: se mira cada segundo
    val pcVisto by produceState(false, codigo) {
        while (true) {
            value = foco.pcVisto()
            delay(1_000)
        }
    }
    val faltan = permisosQueFaltan(emparejado = codigo != null)

    var editando by rememberSaveable { mutableStateOf(false) }
    if (editando) DialogoCodigo(foco, codigo) { editando = false }
    DialogosEmparejar(foco)
    PantallaPrevia(Permiso.AVISOS, desdeAjustes = true)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val total = faltan.size + 1
        SegmentedListItem(
            supportingContent = {
                Text(
                    codigo?.let { "${stringResource(textoDe(conexion, pcVisto))} · $it" }
                        ?: stringResource(Res.string.foco_sin_emparejar)
                )
            },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = { if (codigo == null) foco.buscar() else editando = true }
        ) { Text(stringResource(Res.string.foco_sincronizar)) }

        faltan.forEachIndexed { i, permiso ->
            SegmentedListItem(
                supportingContent = { Text(stringResource(Res.string.foco_falta_permiso, permiso.siNo)) },
                shapes = segmentedListItemShapes(i + 1, total),
                colors = listItemColors,
                onClick = { foco.pedir(permiso) }
            ) { Text(permiso.titulo) }
        }
    }
}

/** Los permisos sin conceder, salvo los que llevan [Bloqueo] y [BloqueoApps]. Android no avisa: se miran. */
@Composable
internal fun permisosQueFaltan(emparejado: Boolean): List<Permiso> {
    val context = LocalContext.current
    fun faltan() = Permiso.entries.filter { permiso ->
        val (nombre, desde) = when (permiso) {
            Permiso.VPN, Permiso.USO, Permiso.ENCIMA -> return@filter false
            Permiso.RED_LOCAL -> Manifest.permission.ACCESS_LOCAL_NETWORK to 37
            Permiso.AVISOS -> Manifest.permission.POST_NOTIFICATIONS to 33
        }
        Build.VERSION.SDK_INT >= desde && (permiso != Permiso.RED_LOCAL || emparejado) &&
                ContextCompat.checkSelfPermission(context, nombre) !=
                PackageManager.PERMISSION_GRANTED
    }
    return produceState(faltan(), emparejado) {
        while (true) {
            value = faltan()
            delay(1_000)
        }
    }.value
}

/** Los que salen tras [Control.buscar], hasta quedar emparejado. */
@Composable
internal fun DialogosEmparejar(foco: Control) {
    var escribiendo by rememberSaveable { mutableStateOf(false) }
    if (escribiendo) DialogoCodigo(foco, null) { escribiendo = false }
    DialogoBuscar(foco) {
        foco.dejarDeBuscar()
        escribiendo = true
    }
}

/** Busca el ordenador por la wifi. Si aparece, se confirma con el QR o con el código. */
@Composable
private fun DialogoBuscar(foco: Control, escribir: () -> Unit) {
    val busqueda by foco.busqueda.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var sinCamara by remember(busqueda) { mutableStateOf(false) }
    val (titulo, texto) = when (busqueda ?: return) {
        Busqueda.BUSCANDO -> Res.string.foco_buscando to Res.string.foco_buscando_texto
        Busqueda.ENCONTRADO -> Res.string.foco_encontrado to Res.string.foco_encontrado_texto
        Busqueda.NO_ENCONTRADO ->
            Res.string.foco_no_encontrado to Res.string.foco_no_encontrado_texto
    }
    AlertDialog(
        onDismissRequest = foco::dejarDeBuscar,
        title = { Text(stringResource(titulo)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(texto))
                if (busqueda == Busqueda.ENCONTRADO) {
                    if (sinCamara) Text(stringResource(Res.string.foco_sin_camara))
                    // Los dos iguales: vale tanto uno como otro
                    FilledTonalButton(
                        onClick = { sinCamara = !abrirCamara(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(Res.string.foco_leer_qr)) }
                    FilledTonalButton(onClick = escribir, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.foco_escribir_codigo))
                    }
                }
            }
        },
        confirmButton = {
            if (busqueda == Busqueda.NO_ENCONTRADO) TextButton(onClick = foco::buscar) {
                Text(stringResource(Res.string.foco_volver_a_buscar))
            }
        },
        dismissButton = {
            TextButton(onClick = foco::dejarDeBuscar) {
                Text(stringResource(Res.string.foco_cancelar))
            }
        }
    )
}

/** La cámara del móvil, que es quien lee el QR: Foco no pide ese permiso. */
private fun abrirCamara(context: Context) = try {
    context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    true
} catch (_: ActivityNotFoundException) {
    false
}

@Composable
private fun DialogoCodigo(foco: Control, actual: String?, cerrar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(actual.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(Res.string.foco_codigo_titulo)) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = {
                    texto = it
                    error = null
                },
                placeholder = { Text("XXXX-XXXX-XXXX-XXXX") },
                supportingText = { Text(error ?: stringResource(Res.string.foco_codigo_ayuda)) },
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false
                )
            )
        },
        confirmButton = {
            TextButton(onClick = {
                error = foco.emparejar(texto)
                if (error == null) cerrar()
            }) { Text(stringResource(Res.string.foco_guardar)) }
        },
        dismissButton = {
            if (actual != null) TextButton(onClick = {
                foco.desemparejar()
                cerrar()
            }) { Text(stringResource(Res.string.foco_desemparejar)) }
            TextButton(onClick = cerrar) { Text(stringResource(Res.string.foco_cancelar)) }
        }
    )
}
