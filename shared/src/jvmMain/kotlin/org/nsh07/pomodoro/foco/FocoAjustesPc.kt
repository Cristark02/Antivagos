package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_bloquear
import tomato.shared.generated.resources.foco_cancelar
import tomato.shared.generated.resources.foco_codigo_titulo
import tomato.shared.generated.resources.foco_desemparejar
import tomato.shared.generated.resources.foco_guardar
import tomato.shared.generated.resources.foco_pc_ayuda
import tomato.shared.generated.resources.foco_pc_conectado
import tomato.shared.generated.resources.foco_pc_crear
import tomato.shared.generated.resources.foco_pc_crear_texto
import tomato.shared.generated.resources.foco_pc_ocultar
import tomato.shared.generated.resources.foco_pc_qr
import tomato.shared.generated.resources.foco_pc_qr_fila
import tomato.shared.generated.resources.foco_pc_sin_codigo
import tomato.shared.generated.resources.foco_pc_sin_guardar
import tomato.shared.generated.resources.foco_pc_sin_noticias
import tomato.shared.generated.resources.foco_pc_sin_red
import tomato.shared.generated.resources.foco_pc_titulo
import tomato.shared.generated.resources.foco_pc_usar
import tomato.shared.generated.resources.foco_pc_ver
import java.io.IOException

@Composable
internal fun textoDeConexion(foco: Control): StringResource {
    val codigo by foco.codigo.collectAsState()
    val conexion by foco.conexion.collectAsState()
    // Los otros equipos no avisan de que están: se mira cada segundo
    val visto by produceState(foco.pcVisto(), codigo) {
        while (true) {
            value = foco.pcVisto()
            delay(1_000)
        }
    }
    return when {
        codigo == null -> Res.string.foco_pc_sin_codigo
        conexion != Conexion.CONECTADA -> Res.string.foco_pc_sin_red
        visto -> Res.string.foco_pc_conectado
        else -> Res.string.foco_pc_sin_noticias
    }
}

/** Emparejar y ver cómo está todo. El código no se enseña si no se pide. */
@Composable
internal fun FocoAjustesPc() {
    val foco = koinInject<Escritorio>()
    val codigo by foco.control.codigo.collectAsState()
    val situacion by foco.situacion.collectAsState()
    var escribiendo by remember { mutableStateOf(false) }
    var creando by remember { mutableStateOf(false) }
    if (escribiendo) DialogoCodigoPc(foco.control, codigo) { escribiendo = false }
    var conQr by remember { mutableStateOf(false) }
    codigo?.let { if (conQr) DialogoQr(it) { conQr = false } }
    if (creando) DialogoCrear({ creando = false }) {
        creando = false
        // Se enseña al momento: hay que copiarlo en los otros equipos
        if (guardar(foco.control, codigoNuevo()) == null) escribiendo = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val sinCodigo = codigo == null
        val total = if (sinCodigo) 4 else 3
        SegmentedListItem(
            supportingContent = { Text(stringResource(textoDeConexion(foco.control))) },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = { escribiendo = true }
        ) { Text(stringResource(Res.string.foco_pc_titulo)) }
        if (sinCodigo) {
            SegmentedListItem(
                shapes = segmentedListItemShapes(1, total),
                colors = listItemColors,
                onClick = { escribiendo = true }
            ) { Text(stringResource(Res.string.foco_pc_usar)) }
            SegmentedListItem(
                shapes = segmentedListItemShapes(2, total),
                colors = listItemColors,
                onClick = { creando = true }
            ) { Text(stringResource(Res.string.foco_pc_crear)) }
        } else SegmentedListItem(
            supportingContent = { Text(stringResource(Res.string.foco_pc_qr_fila)) },
            shapes = segmentedListItemShapes(1, total),
            colors = listItemColors,
            onClick = { conQr = true }
        ) { Text(stringResource(Res.string.foco_pc_qr)) }
        // Solo informa: elegir qué se bloquea llega en el bloque 21
        ListItem(
            headlineContent = { Text(stringResource(Res.string.foco_bloquear)) },
            supportingContent = { Text(stringResource(situacion.texto)) },
            colors = listItemColors,
            modifier = Modifier.clip(segmentedListItemShapes(total - 1, total).shape)
        )
    }
}

/** Devuelve qué está mal, o null. */
private fun guardar(foco: Control, texto: String): String? = try {
    foco.emparejar(texto)
} catch (_: IOException) {
    texto(Res.string.foco_pc_sin_guardar)
}

@Composable
private fun DialogoCrear(cerrar: () -> Unit, crear: () -> Unit) = AlertDialog(
    onDismissRequest = cerrar,
    title = { Text(stringResource(Res.string.foco_pc_crear)) },
    text = { Text(stringResource(Res.string.foco_pc_crear_texto)) },
    confirmButton = {
        TextButton(onClick = crear) { Text(stringResource(Res.string.foco_pc_crear)) }
    },
    dismissButton = {
        TextButton(onClick = cerrar) { Text(stringResource(Res.string.foco_cancelar)) }
    }
)

@Composable
private fun DialogoCodigoPc(foco: Control, actual: String?, cerrar: () -> Unit) {
    var texto by remember { mutableStateOf(actual.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var ver by remember { mutableStateOf(false) }

    if (ver) SinCapturas()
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
                supportingText = { Text(error ?: stringResource(Res.string.foco_pc_ayuda)) },
                isError = error != null,
                singleLine = true,
                visualTransformation =
                    if (ver) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(onClick = { ver = !ver }) {
                        Text(stringResource(if (ver) Res.string.foco_pc_ocultar else Res.string.foco_pc_ver))
                    }
                }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                error = guardar(foco, texto)
                if (error == null) cerrar()
            }) { Text(stringResource(Res.string.foco_guardar)) }
        },
        dismissButton = {
            if (actual != null) TextButton(onClick = {
                try {
                    foco.desemparejar()
                    cerrar()
                } catch (_: IOException) {
                    error = texto(Res.string.foco_pc_sin_guardar)
                }
            }) { Text(stringResource(Res.string.foco_desemparejar)) }
            TextButton(onClick = cerrar) { Text(stringResource(Res.string.foco_cancelar)) }
        }
    )
}
