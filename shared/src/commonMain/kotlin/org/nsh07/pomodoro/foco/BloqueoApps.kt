package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.nsh07.pomodoro.service.TimerManager
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_apps_apagado
import tomato.shared.generated.resources.foco_apps_bloqueando
import tomato.shared.generated.resources.foco_apps_listo
import tomato.shared.generated.resources.foco_apps_sin_encima
import tomato.shared.generated.resources.foco_apps_sin_uso
import tomato.shared.generated.resources.foco_estado_apps_bloqueando
import tomato.shared.generated.resources.foco_estado_apps_falta
import tomato.shared.generated.resources.foco_estado_apps_listo
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Una app instalada que se puede abrir. */
data class App(val paquete: String, val nombre: String)

interface AlmacenApps {
    var appsActivado: Boolean

    /** Los paquetes elegidos, o null si no se ha tocado la lista */
    var apps: Set<String>?
}

enum class SituacionApps { APAGADO, SIN_USO, SIN_ENCIMA, LISTO, BLOQUEANDO }

val SituacionApps.faltaAlgo get() = this == SituacionApps.SIN_USO || this == SituacionApps.SIN_ENCIMA

fun textoDeLasApps(situacion: SituacionApps): StringResource = when (situacion) {
    SituacionApps.APAGADO -> Res.string.foco_apps_apagado
    SituacionApps.SIN_USO -> Res.string.foco_apps_sin_uso
    SituacionApps.SIN_ENCIMA -> Res.string.foco_apps_sin_encima
    SituacionApps.LISTO -> Res.string.foco_apps_listo
    SituacionApps.BLOQUEANDO -> Res.string.foco_apps_bloqueando
}

/** @param falta si se ha pedido bloquear y no se puede */
data class LineaDeEstado(val texto: StringResource, val falta: Boolean)

/** Lo que se dice bajo el temporizador: siempre algo, y las apps solo si añaden algo. */
fun lineasDeEstado(webs: Situacion, apps: SituacionApps): List<LineaDeEstado> = buildList {
    if (webs != Situacion.APAGADO || apps == SituacionApps.APAGADO)
        add(LineaDeEstado(estadoCorto(webs), webs.faltaAlgo))
    if (apps.faltaAlgo) add(LineaDeEstado(Res.string.foco_estado_apps_falta, true))
    else if (apps != SituacionApps.APAGADO && (webs == Situacion.APAGADO || webs.faltaAlgo)) add(
        LineaDeEstado(
            if (apps == SituacionApps.BLOQUEANDO) Res.string.foco_estado_apps_bloqueando
            else Res.string.foco_estado_apps_listo,
            false
        )
    )
}

/**
 * Decide qué apps hay que tapar y cuándo, con la misma regla que [Bloqueo] pero sin depender de la
 * VPN: vale una cosa sin la otra. Quien las tapa sigue a [tapar].
 *
 * @param instaladas puede tardar: no se llama con la función apagada
 * @param protegidas teléfono, mensajes, ajustes, inicio y Foco: nunca se tapan
 * @param redes las marcadas en [Bloqueo]: sus apps se tapan siempre, y aquí solo se guardan las
 * demás. Con null, la lista de apps va por su cuenta
 */
class BloqueoApps(
    private val timer: TimerManager,
    private val lista: List<Servicio>,
    private val almacen: AlmacenApps,
    private val instaladas: () -> List<App>,
    private val protegidas: () -> Set<String>,
    private val concedido: (Permiso) -> Boolean,
    private val redes: () -> Set<String>? = { null },
) {
    private val cerrojo = ReentrantLock()

    private val _tapar = MutableStateFlow<Set<String>?>(null)

    /** Los paquetes que hay que tapar ahora, o null si no hay que mirar nada */
    val tapar: StateFlow<Set<String>?> = _tapar.asStateFlow()

    private val _situacion = MutableStateFlow(
        if (almacen.appsActivado) SituacionApps.LISTO else SituacionApps.APAGADO
    )
    val situacion: StateFlow<SituacionApps> = _situacion.asStateFlow()

    private val _elegidas = MutableStateFlow(emptySet<String>())
    val elegidas: StateFlow<Set<String>> = _elegidas.asStateFlow()

    private val _fijo = MutableStateFlow(false)

    /** Durante el foco se pueden añadir apps, pero no quitarlas ni apagar la función */
    val fijo: StateFlow<Boolean> = _fijo.asStateFlow()

    /** Sigue al temporizador hasta que se cancele el ámbito. */
    fun arrancar(ambito: CoroutineScope) = ambito.launch {
        timer.awaitRestore()
        timer.guardados.collect { revisar() }
    }

    private fun enFoco() = debeBloquear(timer.syncState())

    /** El primer permiso que falta, o null si están los dos. */
    fun falta(): Permiso? = listOf(Permiso.USO, Permiso.ENCIMA).firstOrNull { !concedido(it) }

    /** Pone el bloqueo como toque según el temporizador, los permisos y lo elegido. */
    fun revisar(): Unit = cerrojo.withLock {
        val foco = enFoco()
        val activado = almacen.appsActivado
        _fijo.value = foco && activado
        val falta = if (activado) falta() else null
        if (!foco || !activado || falta != null) _tapar.value = null
        else {
            // Al empezar: puede haber apps nuevas
            if (_tapar.value == null) actualizar()
            _tapar.value = _elegidas.value.ifEmpty { null }
        }
        _situacion.value = when {
            !activado -> SituacionApps.APAGADO
            falta == Permiso.USO -> SituacionApps.SIN_USO
            falta != null -> SituacionApps.SIN_ENCIMA
            _tapar.value != null -> SituacionApps.BLOQUEANDO
            else -> SituacionApps.LISTO
        }
    }

    /** Android no avisa de sus permisos: se mira al volver a la app y mientras se bloquea. */
    fun comprobar() = revisar()

    private fun actualizar(): List<App> {
        val prohibidas = protegidas()
        val todas = instaladas().filter { it.paquete !in prohibidas }
        val marcadas = redes()?.let { marcadas ->
            deRedes(todas, marcadas) + almacen.apps.orEmpty()
        } ?: almacen.apps ?: deRedes(todas, lista.filter { it.enabled }.map { it.id }.toSet())
        _elegidas.value = marcadas - prohibidas
        return todas
    }

    /** También por el nombre: las versiones modificadas suelen cambiar solo el del paquete. */
    private fun red(app: App) = lista.firstOrNull {
        app.paquete in it.android || app.nombre.equals(it.nombre, ignoreCase = true)
    }?.id

    private fun deRedes(todas: List<App>, ids: Set<String>) =
        todas.filter { red(it) in ids }.map { it.paquete }.toSet()

    /** Las que se pueden elegir, con las marcadas primero. Puede tardar. */
    fun paraElegir(): List<App> = cerrojo.withLock {
        val todas = actualizar()
        todas.sortedWith(
            compareByDescending<App> { it.paquete in _elegidas.value }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.nombre }
        )
    }

    /**
     * Las que no van con ninguna red. También la app de una red sin marcar si ya estaba elegida:
     * antes se elegían por separado, y tiene que poder quitarse. Puede tardar.
     */
    fun otras(): List<App> = cerrojo.withLock {
        val marcadas = redes().orEmpty()
        paraElegir().filter { app ->
            red(app).let { it == null || (it !in marcadas && app.paquete in _elegidas.value) }
        }
    }

    /** Se ha marcado o quitado una red en [Bloqueo]. */
    internal fun redCambiada(id: String, si: Boolean): Unit = cerrojo.withLock {
        val guardadas = almacen.apps
        if (!si && guardadas != null) {
            val suyas = lista.filter { it.id == id }.flatMap { it.android } +
                    if (almacen.appsActivado) deRedes(instaladas(), setOf(id)) else emptySet()
            almacen.apps = guardadas - suyas.toSet()
        }
        if (almacen.appsActivado) actualizar()
        revisar()
    }

    /** Devuelve el permiso que hay que explicar y pedir, si falta alguno. */
    fun activar(si: Boolean): Permiso? = cerrojo.withLock {
        if (!si && enFoco()) return null
        almacen.appsActivado = si
        revisar()
        return if (si) falta() else null
    }

    fun elegir(paquete: String, si: Boolean): Unit = cerrojo.withLock {
        if (!si && almacen.appsActivado && enFoco()) return
        if (paquete in protegidas()) return
        if (redes() == null) {
            if (_elegidas.value.isEmpty()) actualizar() // aún no se ha leído lo guardado
            _elegidas.value = if (si) _elegidas.value + paquete else _elegidas.value - paquete
            almacen.apps = _elegidas.value
        } else {
            val guardadas = almacen.apps.orEmpty()
            almacen.apps = if (si) guardadas + paquete else guardadas - paquete
            actualizar()
        }
        revisar()
    }
}
