package org.nsh07.pomodoro.foco

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_cancelar
import tomato.shared.generated.resources.foco_entendido
import tomato.shared.generated.resources.foco_qr_codigo
import tomato.shared.generated.resources.foco_qr_emparejar
import tomato.shared.generated.resources.foco_qr_emparejar_titulo
import tomato.shared.generated.resources.foco_qr_titulo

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
            Text(
                stringResource(
                    if (codigo != null) Res.string.foco_qr_emparejar_titulo
                    else Res.string.foco_qr_titulo
                )
            )
        },
        text = {
            Text(
                if (codigo != null) stringResource(Res.string.foco_qr_codigo, codigo, texto)
                else texto
            )
        },
        confirmButton = {
            TextButton(onClick = foco::aceptarQr) {
                Text(
                    stringResource(
                        if (codigo != null) Res.string.foco_qr_emparejar
                        else Res.string.foco_entendido
                    )
                )
            }
        },
        dismissButton = {
            if (codigo != null) TextButton(onClick = foco::cerrarQr) {
                Text(stringResource(Res.string.foco_cancelar))
            }
        }
    )
}
