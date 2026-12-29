package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.ui.theme.CustomColors.listItemColors
import org.nsh07.pomodoro.ui.theme.TomatoShapeDefaults.segmentedListItemShapes
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_bloquear
import tomato.shared.generated.resources.foco_bloqueo_nada
import tomato.shared.generated.resources.foco_pc_cierra
import tomato.shared.generated.resources.foco_pc_no_cambia
import tomato.shared.generated.resources.foco_pc_solo_anadir
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Un servicio de la lista y si se bloquea. */
data class ServicioPc(val id: String, val nombre: String, val activo: Boolean, val programas: List<String>)

/**
 * Qué se bloquea en Windows. Como en Linux, lo elegido lo guarda el servicio, que no deja quitar
 * nada durante un foco; leerlo no pide administrador.
 *
 * @param carpeta la del servicio, con la lista y lo elegido
 * @param pedir manda una orden al servicio. Lanza IOException si no está
 */
internal class ServiciosPc(private val carpeta: File, private val pedir: suspend (String) -> String) {
    private val _lista = MutableStateFlow<List<ServicioPc>>(emptyList())

    /** Vacía si no está el servicio */
    val lista: StateFlow<List<ServicioPc>> = _lista.asStateFlow()

    /** Con Files y no con File: así el servicio puede reemplazar el fichero mientras se lee. */
    private fun texto(nombre: String) = Files.readAllBytes(File(carpeta, nombre).toPath()).decodeToString()

    fun leer() {
        val elegidos = try {
            Json.decodeFromString<Map<String, Boolean>>(texto("elegidos.json"))
        } catch (_: IOException) {
            emptyMap()
        } catch (_: SerializationException) { // el servicio también usa entonces lo de serie
            emptyMap()
        }
        _lista.value = try {
            leerLista(texto("blocklist.json"))
                .map { ServicioPc(it.id, it.nombre, elegidos[it.id] ?: it.enabled, it.windowsExe) }
        } catch (_: IOException) {
            emptyList()
        } catch (_: IllegalArgumentException) { // también las de leer el JSON
            emptyList()
        }
    }

    /** Devuelve si se ha podido. */
    suspend fun elegir(id: String, si: Boolean): Boolean {
        val bien = try {
            pedir("service $id ${if (si) "on" else "off"}") == "ok"
        } catch (_: IOException) {
            false
        }
        leer() // queda como esté de verdad
        return bien
    }

    /** Los programas que no pueden estar abiertos ahora. */
    fun porCerrar(e: Estado): Set<String> =
        if (debeBloquear(e)) lista.value.filter { it.activo }.flatMap { it.programas }.toSet() else emptySet()
}

/** Cierra los del usuario con uno de estos nombres. Los de otros no se dejan, y no se insiste. */
internal fun cerrarProgramas(nombres: Set<String>) {
    if (nombres.isEmpty()) return
    ProcessHandle.allProcesses().filter { proceso ->
        val programa = proceso.info().command().orElse("").substringAfterLast('\\')
        nombres.any { it.equals(programa, ignoreCase = true) }
    }.forEach { it.destroy() }
}

/** Sin nada elegido, decir que bloquea sería mentira. */
internal fun textoDelBloqueoPc(situacion: SituacionPc, lista: List<ServicioPc>): StringResource {
    val vaBien = situacion == SituacionPc.LISTO || situacion == SituacionPc.BLOQUEANDO
    return if (vaBien && lista.isNotEmpty() && lista.none { it.activo }) Res.string.foco_bloqueo_nada
    else situacion.texto
}

/** Un interruptor por servicio. Durante un foco se puede añadir, pero no quitar. */
@Composable
internal fun BloqueoAjustesPc() {
    val foco = koinInject<Escritorio>()
    val situacion by foco.situacion.collectAsState()
    val lista by foco.servicios.lista.collectAsState()
    val ambito = rememberCoroutineScope()
    var fallo by remember { mutableStateOf(false) }
    val bloqueando = situacion == SituacionPc.BLOQUEANDO
    val hayServicio = situacion != SituacionPc.SIN_SERVICIO && situacion != SituacionPc.RESTOS

    fun elegir(servicio: ServicioPc) {
        ambito.launch { fallo = !foco.servicios.elegir(servicio.id, !servicio.activo) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val total = lista.size + 1
        ListItem( // solo informa
            headlineContent = { Text(stringResource(Res.string.foco_bloquear)) },
            supportingContent = {
                Column {
                    Text(stringResource(textoDelBloqueoPc(situacion, lista)))
                    if (bloqueando) Text(stringResource(Res.string.foco_pc_solo_anadir))
                    if (fallo) Text(stringResource(Res.string.foco_pc_no_cambia))
                }
            },
            colors = listItemColors,
            modifier = Modifier.clip(segmentedListItemShapes(0, total).shape)
        )
        lista.forEachIndexed { i, servicio ->
            val sePuede = hayServicio && !(bloqueando && servicio.activo)
            SegmentedListItem(
                supportingContent = if (servicio.programas.isEmpty()) null else {
                    { Text(stringResource(Res.string.foco_pc_cierra)) }
                },
                trailingContent = {
                    Switch(checked = servicio.activo, enabled = sePuede, onCheckedChange = { elegir(servicio) })
                },
                shapes = segmentedListItemShapes(i + 1, total),
                colors = listItemColors,
                enabled = sePuede,
                onClick = { elegir(servicio) }
            ) { Text(servicio.nombre) }
        }
    }
}
