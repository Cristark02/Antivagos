package org.nsh07.pomodoro.foco

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import java.awt.Rectangle

/** La ventanita. La de verdad, en VentanaRelojito.kt. */
interface Ventanita {
    /** La enseña ahí. Se repite a menudo, por si algo la ha movido o tapado */
    fun poner(donde: Rectangle)
    fun esconder()
    fun cerrar()
}

/**
 * El relojito sobre la barra de tareas. Windows 11 no deja meter nada dentro: es una ventana aparte
 * que sigue a la barra, así que se mira a menudo dónde está. Apagado no hay ventana ni se mira nada.
 */
internal class Relojito(
    private val almacen: AlmacenEscritorio,
    private val barras: () -> List<Barra>,
    private val crear: (Relojito) -> Ventanita,
) {
    private val _puesto = MutableStateFlow(almacen.relojito)
    val puesto: StateFlow<Boolean> = _puesto.asStateFlow()

    private var ventana: Ventanita? = null
    private var sitio = almacen.sitioRelojito
    private var arrastrando = false

    fun poner(si: Boolean) {
        almacen.relojito = si
        _puesto.value = si
    }

    suspend fun servir(cada: Long = 250): Nothing = puesto.collectLatest { si ->
        if (!si) return@collectLatest
        try {
            while (true) {
                seguirALaBarra()
                delay(cada)
            }
        } finally {
            cerrar()
        }
    }

    @Synchronized
    private fun seguirALaBarra() {
        if (arrastrando) return
        val donde = dondeVa(barras(), sitio)
        if (donde == null) ventana?.esconder()
        else (ventana ?: crear(this).also { ventana = it }).poner(donde)
    }

    @Synchronized
    private fun cerrar() {
        arrastrando = false
        ventana?.cerrar()
        ventana = null
    }

    /** Con el ratón en [x], [y], y cogido a [agarre] píxeles de su borde. */
    @Synchronized
    fun arrastrar(x: Int, y: Int, agarre: Int) {
        val (nuevo, donde) = alArrastrar(barras(), x, y, agarre) ?: return
        arrastrando = true
        sitio = nuevo
        ventana?.poner(donde)
    }

    @Synchronized
    fun soltar() {
        if (arrastrando) almacen.sitioRelojito = sitio
        arrastrando = false
    }
}
