package org.nsh07.pomodoro.foco

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes

private fun textoDe(situacion: Situacion) = when (situacion) {
    Situacion.APAGADO -> "Apagado"
    Situacion.LISTO -> "Se activa solo durante el foco"
    Situacion.BLOQUEANDO -> "Bloqueando. No se puede cambiar hasta que acabe el foco"
    Situacion.SIN_PERMISO ->
        "Falta el permiso de VPN. ${Permiso.VPN.siNo}. Toca para concederlo"

    Situacion.OTRA_VPN -> "Hay otra VPN activa y Android solo permite una: Foco no bloqueará"
    Situacion.RETIRADA -> "Se ha desconectado la VPN: sin bloqueo hasta el próximo foco"
    Situacion.FALLO -> "Android no ha dejado abrir la VPN: ahora no se bloquea"
}

/** Con un DNS privado puesto a mano, las consultas van cifradas y Foco no las ve. */
private fun hayDnsPrivado(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 28) return false
    val conectividad = context.getSystemService(ConnectivityManager::class.java)
    return conectividad.getLinkProperties(conectividad.activeNetwork)?.privateDnsServerName != null
}

/** La parte de Ajustes para el bloqueo: encenderlo, qué bloquea y qué lo impide. */
@Composable
fun BloqueoAjustes() {
    if (LocalInspectionMode.current) return
    val foco = koinInject<Control>()
    val bloqueo = koinInject<Bloqueo>()
    val context = LocalContext.current
    val situacion by bloqueo.situacion.collectAsStateWithLifecycle()
    val elegidos by bloqueo.elegidos.collectAsStateWithLifecycle()
    val fijo by bloqueo.fijo.collectAsStateWithLifecycle()
    var dnsPrivado by remember { mutableStateOf(false) }

    // Al volver a la pantalla y no más a menudo, ver Bloqueo.permitido
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        dnsPrivado = hayDnsPrivado(context)
        onPauseOrDispose {}
    }
    PantallaPreviaVpn()

    val activado = situacion != Situacion.APAGADO
    fun activar(si: Boolean) {
        if (bloqueo.activar(si)) foco.pedir(Permiso.VPN)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val avisoDns = activado && dnsPrivado
        val total = 1 + (if (avisoDns) 1 else 0) + (if (activado) bloqueo.lista.size else 0)
        SegmentedListItem(
            supportingContent = { Text(textoDe(situacion)) },
            trailingContent = {
                Switch(checked = activado, enabled = !fijo, onCheckedChange = ::activar)
            },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = {
                if (situacion == Situacion.SIN_PERMISO) foco.pedir(Permiso.VPN)
                else if (!fijo) activar(!activado)
            }
        ) { Text("Bloquear redes sociales") }

        if (avisoDns) SegmentedListItem(
            supportingContent = {
                Text("Mientras esté puesto, el bloqueo puede no funcionar. Se cambia en Ajustes de Android → Red → DNS privado → Automático")
            },
            shapes = segmentedListItemShapes(1, total),
            colors = listItemColors,
            onClick = {}
        ) { Text("Tienes un DNS privado") }

        if (activado) bloqueo.lista.forEachIndexed { i, servicio ->
            val si = servicio.id in elegidos
            SegmentedListItem(
                trailingContent = {
                    Switch(
                        checked = si, enabled = !fijo,
                        onCheckedChange = { bloqueo.elegir(servicio.id, it) }
                    )
                },
                shapes = segmentedListItemShapes(total - bloqueo.lista.size + i, total),
                colors = listItemColors,
                enabled = !fijo,
                onClick = { bloqueo.elegir(servicio.id, !si) }
            ) { Text(servicio.nombre) }
        }
    }
}
