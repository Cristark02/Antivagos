package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.nsh07.pomodoro.service.TimerManager
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** La misma regla que bloqueo.DebeBloquear en el PC: en foco, también en pausa. */
fun debeBloquear(e: Estado) = e.mode == TimerMode.FOCUS && e.status != Status.STOPPED

interface AlmacenBloqueo {
    var activado: Boolean

    /** Los id elegidos, o null si no se ha tocado la lista */
    var servicios: Set<String>?
}

enum class Situacion {
    APAGADO, SIN_PERMISO, OTRA_VPN,

    /** El usuario u otra app han quitado la VPN a medio foco */
    RETIRADA, FALLO, LISTO, BLOQUEANDO
}

/**
 * Decide cuándo hay que bloquear. Nada de aquí afecta al temporizador: si algo falta, no se bloquea
 * y [situacion] dice por qué. Quien filtra sigue a [dominios].
 *
 * @param otraVpn si hay una VPN que no es la de Foco
 * @param permitido si Android deja usar la VPN. Preguntarlo puede desconectar otra VPN, así que
 * solo se hace si no la hay
 * @param encender arranca el servicio que filtra; false si Android no deja
 */
class Bloqueo(
    private val timer: TimerManager,
    val lista: List<Servicio>,
    private val almacen: AlmacenBloqueo,
    private val otraVpn: () -> Boolean,
    private val permitido: () -> Boolean,
    private val encender: () -> Boolean,
) {
    private val cerrojo = ReentrantLock()

    /** Hasta que acabe este foco: no se insiste a quien ha quitado la VPN */
    private var noInsistir = false

    private val _dominios = MutableStateFlow<Set<String>?>(null)

    /** Lo que hay que bloquear ahora, o null si la VPN tiene que estar apagada */
    val dominios: StateFlow<Set<String>?> = _dominios.asStateFlow()

    private val _situacion =
        MutableStateFlow(if (almacen.activado) Situacion.LISTO else Situacion.APAGADO)
    val situacion: StateFlow<Situacion> = _situacion.asStateFlow()

    private val _elegidos = MutableStateFlow(
        almacen.servicios ?: lista.filter { it.enabled }.map { it.id }.toSet()
    )
    val elegidos: StateFlow<Set<String>> = _elegidos.asStateFlow()

    private val _fijo = MutableStateFlow(false)

    /** Durante el foco no se puede quitar el bloqueo ni cambiar los servicios */
    val fijo: StateFlow<Boolean> = _fijo.asStateFlow()

    /** Sigue al temporizador hasta que se cancele el ámbito. */
    fun arrancar(ambito: CoroutineScope) = ambito.launch {
        timer.awaitRestore()
        timer.guardados.collect { revisar() }
    }

    /** Pone el bloqueo como toque según el temporizador. */
    fun revisar(): Unit = cerrojo.withLock {
        val foco = debeBloquear(timer.syncState())
        _fijo.value = foco && almacen.activado
        if (!foco) noInsistir = false

        val quiero = lista.filter { it.id in _elegidos.value }.flatMap { it.domains }.toSet()
        if (!foco || !almacen.activado || quiero.isEmpty()) {
            _dominios.value = null
            // Sin foco se conserva el aviso de que falta algo
            if (!almacen.activado) _situacion.value = Situacion.APAGADO
            else if (_situacion.value !in FALTA_ALGO) _situacion.value = Situacion.LISTO
            return
        }
        if (_dominios.value != null || noInsistir || !sePuede()) return

        // Antes de encender: el servicio, si no ve nada que bloquear, se para
        _dominios.value = quiero
        if (encender()) _situacion.value = Situacion.BLOQUEANDO
        else {
            _dominios.value = null
            _situacion.value = Situacion.FALLO // se vuelve a probar en la siguiente
        }
    }

    /** Para Ajustes: mira si falta algo, sin encender nada. */
    fun comprobar(): Unit = cerrojo.withLock {
        if (!almacen.activado || _dominios.value != null || noInsistir) return
        if (sePuede()) _situacion.value = Situacion.LISTO
    }

    private fun sePuede(): Boolean {
        val falta = when {
            otraVpn() -> Situacion.OTRA_VPN
            !permitido() -> Situacion.SIN_PERMISO
            else -> return true
        }
        _situacion.value = falta
        return false
    }

    /** Devuelve true si hay que explicar y pedir el permiso de VPN. */
    fun activar(si: Boolean): Boolean = cerrojo.withLock {
        if (!si && debeBloquear(timer.syncState())) return false
        almacen.activado = si
        _situacion.value = if (si) Situacion.LISTO else Situacion.APAGADO
        if (si) respuesta() else revisar()
        return _situacion.value == Situacion.SIN_PERMISO
    }

    fun elegir(id: String, si: Boolean): Unit = cerrojo.withLock {
        if (almacen.activado && debeBloquear(timer.syncState())) return
        _elegidos.value = if (si) _elegidos.value + id else _elegidos.value - id
        almacen.servicios = _elegidos.value
        revisar()
    }

    /** Android ya ha preguntado por el permiso, haya dicho lo que haya dicho el usuario. */
    fun respuesta(): Unit = cerrojo.withLock {
        noInsistir = false
        comprobar()
        revisar()
    }

    /** La VPN ha dejado de funcionar sin que lo pida Foco. */
    fun retirada(): Unit = cerrojo.withLock { quitar(Situacion.RETIRADA) }

    /** Android no ha dejado abrir la VPN. */
    fun fallo(): Unit = cerrojo.withLock { quitar(Situacion.FALLO) }

    private fun quitar(motivo: Situacion) {
        if (_dominios.value == null) return
        noInsistir = true
        _dominios.value = null
        _situacion.value = motivo
    }

    private companion object {
        val FALTA_ALGO = setOf(Situacion.SIN_PERMISO, Situacion.OTRA_VPN)
    }
}
