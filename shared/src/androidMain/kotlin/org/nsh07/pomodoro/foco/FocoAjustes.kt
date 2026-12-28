package org.nsh07.pomodoro.foco

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes

private fun textoDe(conexion: Conexion, pcVisto: Boolean) = when (conexion) {
    Conexion.APAGADA -> "Sin conexión"
    Conexion.SIN_PERMISO -> "Falta el permiso de red local"
    Conexion.SIN_RED -> "Sin wifi"
    Conexion.CONECTADA ->
        if (pcVisto) "Conectado con tu ordenador" else "En la red, sin noticias del ordenador"
}

/** La parte de Foco en Ajustes: emparejar, estado de la conexión y permisos que faltan. */
@Composable
fun FocoAjustes() {
    if (LocalInspectionMode.current) return
    val foco = koinInject<Control>()
    val context = LocalContext.current
    val codigo by foco.codigo.collectAsStateWithLifecycle()
    val conexion by foco.conexion.collectAsStateWithLifecycle()

    // Ni los permisos ni el ordenador avisan de sus cambios: se miran cada segundo
    val (pcVisto, faltan) = produceState(false to emptyList<Permiso>(), codigo) {
        while (true) {
            value = foco.pcVisto() to Permiso.entries.filter { permiso ->
                val (nombre, desde) = when (permiso) {
                    Permiso.VPN -> return@filter false // en BloqueoAjustes
                    Permiso.RED_LOCAL -> Manifest.permission.ACCESS_LOCAL_NETWORK to 37
                    Permiso.AVISOS -> Manifest.permission.POST_NOTIFICATIONS to 33
                }
                Build.VERSION.SDK_INT >= desde && (permiso != Permiso.RED_LOCAL || codigo != null) &&
                        ContextCompat.checkSelfPermission(context, nombre) !=
                        PackageManager.PERMISSION_GRANTED
            }
            delay(1_000)
        }
    }.value

    var editando by rememberSaveable { mutableStateOf(false) }
    if (editando) DialogoCodigo(foco, codigo) { editando = false }
    DialogoBuscar(foco) {
        foco.dejarDeBuscar()
        editando = true
    }
    PantallaPrevia(Permiso.AVISOS, desdeAjustes = true)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val total = faltan.size + 1
        SegmentedListItem(
            supportingContent = {
                Text(
                    codigo?.let { "${textoDe(conexion, pcVisto)} · $it" }
                        ?: "Sin emparejar. Toca para buscarlo por la wifi"
                )
            },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = { if (codigo == null) foco.buscar() else editando = true }
        ) { Text("Sincronizar con tu ordenador") }

        faltan.forEachIndexed { i, permiso ->
            SegmentedListItem(
                supportingContent = { Text("Falta el permiso. ${permiso.siNo}") },
                shapes = segmentedListItemShapes(i + 1, total),
                colors = listItemColors,
                onClick = { foco.pedir(permiso) }
            ) { Text(permiso.titulo) }
        }
    }
}

/** Busca el ordenador por la wifi. El QR solo sale si no aparece. */
@Composable
private fun DialogoBuscar(foco: Control, escribir: () -> Unit) {
    val busqueda by foco.busqueda.collectAsStateWithLifecycle()
    val (titulo, texto) = when (busqueda ?: return) {
        Busqueda.BUSCANDO -> "Buscando tu ordenador…" to "Tiene que estar en la misma wifi."
        Busqueda.ENCONTRADO -> "Ordenador encontrado" to
                "Falta el código, para que nadie más pueda emparejarse. En tu ordenador, ejecuta «foco emparejar» y cópialo aquí."

        Busqueda.NO_ENCONTRADO -> "No encuentro tu ordenador" to
                "Comprueba que está encendido, con Foco instalado y en la misma wifi. " +
                "Algunas redes no dejan que los equipos se vean: ejecuta «foco emparejar» en él y escanea el QR con la cámara del móvil."
    }
    AlertDialog(
        onDismissRequest = foco::dejarDeBuscar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            if (busqueda == Busqueda.ENCONTRADO)
                TextButton(onClick = escribir) { Text("Escribir el código") }
            if (busqueda == Busqueda.NO_ENCONTRADO)
                TextButton(onClick = foco::buscar) { Text("Volver a buscar") }
        },
        dismissButton = {
            TextButton(onClick = foco::dejarDeBuscar) { Text("Cancelar") }
        }
    )
}

@Composable
private fun DialogoCodigo(foco: Control, actual: String?, cerrar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(actual.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Código de emparejamiento") },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = {
                    texto = it
                    error = null
                },
                placeholder = { Text("XXXX-XXXX-XXXX-XXXX") },
                supportingText = { Text(error ?: "En tu ordenador, ejecuta «foco emparejar» y cópialo.") },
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
            }) { Text("Guardar") }
        },
        dismissButton = {
            if (actual != null) TextButton(onClick = {
                foco.desemparejar()
                cerrar()
            }) { Text("Desemparejar") }
            TextButton(onClick = cerrar) { Text("Cancelar") }
        }
    )
}
