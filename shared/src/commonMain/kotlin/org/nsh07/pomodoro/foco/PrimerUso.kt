package org.nsh07.pomodoro.foco

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Paso { QUE_HACE, EMPAREJAR, EMPEZAR, BLOQUEAR }

interface AlmacenPrimerUso {
    var primerUsoVisto: Boolean
}

/**
 * La guía rápida: los pasos que salen la primera vez que se abre la app. Todos se pueden saltar, y ninguno pide nada
 * por sí solo: los permisos se piden al tocar el botón de su paso.
 *
 * @param yaConfigurado si ya se ha emparejado o activado el bloqueo: entonces no hace falta
 */
class PrimerUso(private val almacen: AlmacenPrimerUso, yaConfigurado: () -> Boolean) {
    private val _paso = MutableStateFlow<Paso?>(null)

    /** El paso que hay que enseñar, o null si toca la app de siempre */
    val paso: StateFlow<Paso?> = _paso.asStateFlow()

    init {
        if (!almacen.primerUsoVisto) if (yaConfigurado()) saltar() else repetir()
    }

    fun siguiente() = mover(1)
    fun anterior() = mover(-1)

    fun saltar() {
        almacen.primerUsoVisto = true
        _paso.value = null
    }

    fun repetir() {
        _paso.value = Paso.entries.first()
    }

    private fun mover(cuanto: Int) {
        val actual = _paso.value ?: return
        val otro = Paso.entries.getOrNull(actual.ordinal + cuanto)
        if (otro == null) saltar() else _paso.value = otro
    }
}
