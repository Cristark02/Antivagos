package org.nsh07.pomodoro.foco

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject

/**
 * Lo que sale tras abrir un QR, se esté en la pantalla que se esté: la explicación o la pregunta, y
 * el permiso de red local que hace falta al emparejar.
 */
@Composable
fun PantallaQr() {
    val foco = koinInject<Control>()
    val aviso by foco.avisoQr.collectAsStateWithLifecycle()
    PantallaPrevia(Permiso.RED_LOCAL, desdeAjustes = true)

    val (texto, codigo) = aviso ?: return
    AlertDialog(
        onDismissRequest = foco::cerrarQr,
        title = {
            Text(if (codigo != null) "¿Emparejar con este ordenador?" else "Sincronizar con QR")
        },
        text = { Text(if (codigo != null) "Código: $codigo\n\n$texto" else texto) },
        confirmButton = {
            TextButton(onClick = foco::aceptarQr) {
                Text(if (codigo != null) "Emparejar" else "Entendido")
            }
        },
        dismissButton = {
            if (codigo != null) TextButton(onClick = foco::cerrarQr) { Text("Cancelar") }
        }
    )
}
