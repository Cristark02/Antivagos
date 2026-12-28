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
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_bloquear
import tomato.shared.generated.resources.foco_bloqueo_apagado
import tomato.shared.generated.resources.foco_bloqueo_bloqueando
import tomato.shared.generated.resources.foco_bloqueo_fallo
import tomato.shared.generated.resources.foco_bloqueo_listo
import tomato.shared.generated.resources.foco_bloqueo_otra_vpn
import tomato.shared.generated.resources.foco_bloqueo_retirada
import tomato.shared.generated.resources.foco_bloqueo_sin_permiso
import tomato.shared.generated.resources.foco_dns_privado
import tomato.shared.generated.resources.foco_dns_privado_texto

private fun textoDe(situacion: Situacion) = when (situacion) {
    Situacion.APAGADO -> Res.string.foco_bloqueo_apagado
    Situacion.LISTO -> Res.string.foco_bloqueo_listo
    Situacion.BLOQUEANDO -> Res.string.foco_bloqueo_bloqueando
    Situacion.SIN_PERMISO -> Res.string.foco_bloqueo_sin_permiso
    Situacion.OTRA_VPN -> Res.string.foco_bloqueo_otra_vpn
    Situacion.RETIRADA -> Res.string.foco_bloqueo_retirada
    Situacion.FALLO -> Res.string.foco_bloqueo_fallo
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
            supportingContent = { Text(stringResource(textoDe(situacion))) },
            trailingContent = {
                Switch(checked = activado, enabled = !fijo, onCheckedChange = ::activar)
            },
            shapes = segmentedListItemShapes(0, total),
            colors = listItemColors,
            onClick = {
                if (situacion == Situacion.SIN_PERMISO) foco.pedir(Permiso.VPN)
                else if (!fijo) activar(!activado)
            }
        ) { Text(stringResource(Res.string.foco_bloquear)) }

        if (avisoDns) SegmentedListItem(
            supportingContent = {
                Text(stringResource(Res.string.foco_dns_privado_texto))
            },
            shapes = segmentedListItemShapes(1, total),
            colors = listItemColors,
            onClick = {}
        ) { Text(stringResource(Res.string.foco_dns_privado)) }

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
