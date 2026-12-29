package org.nsh07.pomodoro.foco

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_apps_elegir
import tomato.shared.generated.resources.foco_apps_ninguna
import tomato.shared.generated.resources.foco_apps_no
import tomato.shared.generated.resources.foco_apps_restringido
import tomato.shared.generated.resources.foco_apps_restringido_texto
import tomato.shared.generated.resources.foco_bloquear
import tomato.shared.generated.resources.foco_dns_privado
import tomato.shared.generated.resources.foco_dns_privado_texto
import tomato.shared.generated.resources.foco_webs_no

/** Con un DNS privado puesto a mano, las consultas van cifradas y Foco no las ve. */
private fun hayDnsPrivado(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 28) return false
    val conectividad = context.getSystemService(ConnectivityManager::class.java)
    return conectividad.getLinkProperties(conectividad.activeNetwork)?.privateDnsServerName != null
}

/** La parte de Ajustes para el bloqueo: encenderlo, qué lo impide, qué redes y qué otras apps. */
@Composable
fun BloqueoAjustes() {
    if (LocalInspectionMode.current) return
    val foco = koinInject<Control>()
    val bloqueo = koinInject<Bloqueo>()
    val apps = koinInject<BloqueoApps>()
    val distracciones = koinInject<Distracciones>()
    val context = LocalContext.current
    val ambito = rememberCoroutineScope()
    val webs by bloqueo.situacion.collectAsStateWithLifecycle()
    val respuesta by bloqueo.respuestaVpn.collectAsStateWithLifecycle()
    val situacionApps by apps.situacion.collectAsStateWithLifecycle()
    val redes by bloqueo.elegidos.collectAsStateWithLifecycle()
    val elegidas by apps.elegidas.collectAsStateWithLifecycle()
    val websFijas by bloqueo.fijo.collectAsStateWithLifecycle()
    val appsFijas by apps.fijo.collectAsStateWithLifecycle()
    val fijo = websFijas || appsFijas
    val conApps = situacionApps != SituacionApps.APAGADO
    val activado = webs != Situacion.APAGADO || conApps
    val resumen = resumen(webs, respuesta, situacionApps)
    var dnsPrivado by remember { mutableStateOf(false) }
    var volvioSin by rememberSaveable { mutableStateOf(false) }
    var eligiendo by rememberSaveable { mutableStateOf(false) }
    // Leer las instaladas tarda: fuera del hilo de la pantalla
    val otras by produceState(emptyList<App>(), conApps, eligiendo, redes) {
        if (conApps) value = withContext(Dispatchers.Default) { apps.otras() }
    }

    // Al volver a la pantalla y no más a menudo, ver Bloqueo.permitido
    LifecycleResumeEffect(Unit) {
        bloqueo.comprobar()
        dnsPrivado = hayDnsPrivado(context)
        ambito.launch(Dispatchers.Default) { apps.comprobar() }
        onPauseOrDispose {}
    }
    LaunchedEffect(situacionApps) { if (!situacionApps.faltaAlgo) volvioSin = false }
    PantallasPreviasBloqueo { volvioSin = true }
    if (eligiendo) ElegirApps(apps, otras, elegidas, appsFijas) { eligiendo = false }

    fun activar(si: Boolean) {
        ambito.launch {
            withContext(Dispatchers.Default) { distracciones.activar(si) }?.let(foco::pedir)
        }
    }

    fun elegirRed(id: String, si: Boolean) {
        ambito.launch(Dispatchers.Default) { distracciones.elegirRed(id, si) }
    }

    /** Un aviso, o lo que sea que se arregla o se elige al tocarlo */
    @Composable
    fun Fila(titulo: StringResource, texto: String, i: Int, total: Int, alTocar: () -> Unit) =
        SegmentedListItem(
            supportingContent = { Text(texto) },
            shapes = segmentedListItemShapes(i, total),
            colors = listItemColors,
            onClick = alTocar
        ) { Text(stringResource(titulo)) }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val avisoDns = webs != Situacion.APAGADO && dnsPrivado
        val ayuda = volvioSin && situacionApps.faltaAlgo
        val total = 1 + listOf(resumen.webs != null, avisoDns, resumen.apps != null, ayuda, conApps)
            .count { it } + (if (activado) bloqueo.lista.size else 0)
        var i = 0
        SegmentedListItem(
            supportingContent = { Text(stringResource(resumen.general)) },
            trailingContent = {
                Switch(checked = activado, enabled = !fijo, onCheckedChange = ::activar)
            },
            shapes = segmentedListItemShapes(i++, total),
            colors = listItemColors,
            onClick = { if (!fijo) activar(!activado) }
        ) { Text(stringResource(Res.string.foco_bloquear)) }

        resumen.webs?.let {
            Fila(Res.string.foco_webs_no, stringResource(it), i++, total) {
                if (webs == Situacion.SIN_PERMISO) foco.pedir(Permiso.VPN)
                else if (webs == Situacion.APAGADO) activar(true)
            }
        }
        if (avisoDns) Fila(
            Res.string.foco_dns_privado, stringResource(Res.string.foco_dns_privado_texto), i++, total
        ) {}
        resumen.apps?.let {
            Fila(Res.string.foco_apps_no, stringResource(it), i++, total) {
                if (situacionApps.faltaAlgo) apps.falta()?.let(foco::pedir) else activar(true)
            }
        }
        if (ayuda) Fila(
            Res.string.foco_apps_restringido,
            stringResource(Res.string.foco_apps_restringido_texto), i++, total
        ) { abrir(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }

        if (activado) bloqueo.lista.forEach { red ->
            val si = red.id in redes
            SegmentedListItem(
                trailingContent = {
                    Switch(
                        checked = si, enabled = !fijo,
                        onCheckedChange = { elegirRed(red.id, it) }
                    )
                },
                shapes = segmentedListItemShapes(i++, total),
                colors = listItemColors,
                enabled = !fijo,
                onClick = { elegirRed(red.id, !si) }
            ) { Text(red.nombre) }
        }

        if (conApps) Fila(
            Res.string.foco_apps_elegir,
            otras.filter { it.paquete in elegidas }.joinToString { it.nombre }
                .ifEmpty { stringResource(Res.string.foco_apps_ninguna) },
            i++, total
        ) { eligiendo = true }
    }
}
