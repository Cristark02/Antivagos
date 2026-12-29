package org.nsh07.pomodoro.foco

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.nayuki.qrcodegen.QrCode
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_pc_ocultar
import tomato.shared.generated.resources.foco_pc_qr
import tomato.shared.generated.resources.foco_pc_qr_oculta
import tomato.shared.generated.resources.foco_pc_qr_texto

/** Lo que tarda en ocultarse solo */
internal const val SEGUNDOS_QR = 60

/** Módulos en blanco alrededor: con menos, algunas cámaras no lo leen */
private const val MARGEN = 4

internal fun enlaceDeEmparejar(codigo: String) = PAIR + codigo

internal suspend fun cuentaAtras(esperar: suspend (Long) -> Unit = { delay(it) }, quedan: (Int) -> Unit) {
    for (segundos in SEGUNDOS_QR downTo 1) {
        quedan(segundos)
        esperar(1_000)
    }
    quedan(0)
}

/** Siempre negro sobre blanco, también con el tema oscuro. */
@Composable
internal fun DibujoQr(enlace: String, modifier: Modifier = Modifier) {
    val qr = remember(enlace) { QrCode.encodeText(enlace, QrCode.Ecc.MEDIUM) }
    Canvas(modifier) {
        drawRect(Color.White)
        // En píxeles enteros, para que no queden rayas entre módulos
        val lado = (size.minDimension / (qr.size + 2 * MARGEN)).toInt().toFloat()
        val borde = (size.minDimension - lado * qr.size) / 2
        for (y in 0 until qr.size) for (x in 0 until qr.size) if (qr.getModule(x, y))
            drawRect(Color.Black, Offset(borde + x * lado, borde + y * lado), Size(lado, lado))
    }
}

/** El QR lleva el código: solo sale al pedirlo, se oculta solo y no se deja capturar. */
@Composable
internal fun DialogoQr(codigo: String, cerrar: () -> Unit) {
    var quedan by remember { mutableIntStateOf(SEGUNDOS_QR) }
    LaunchedEffect(Unit) {
        cuentaAtras { quedan = it }
        cerrar()
    }
    SinCapturas()
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(stringResource(Res.string.foco_pc_qr)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DibujoQr(enlaceDeEmparejar(codigo), Modifier.size(260.dp))
                Text(stringResource(Res.string.foco_pc_qr_texto))
                Text(stringResource(Res.string.foco_pc_qr_oculta, quedan))
            }
        },
        confirmButton = {
            TextButton(onClick = cerrar) { Text(stringResource(Res.string.foco_pc_ocultar)) }
        }
    )
}
