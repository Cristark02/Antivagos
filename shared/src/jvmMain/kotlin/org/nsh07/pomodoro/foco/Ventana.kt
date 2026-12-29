package org.nsh07.pomodoro.foco

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.awt.Window

/** Enseñar la ventana cuando se vuelve a abrir la app, aunque esté en la bandeja o detrás de otra. */
object Ventana {
    private val _pedida = MutableStateFlow(0)

    /** Cuántas veces se ha pedido */
    val pedida: StateFlow<Int> = _pedida.asStateFlow()

    fun pedir() = _pedida.update { it + 1 }

    private val _saliendo = MutableStateFlow(false)

    /** Hay que preguntar antes de salir: se está bloqueando */
    val saliendo: StateFlow<Boolean> = _saliendo.asStateFlow()

    fun preguntarSalir(si: Boolean) {
        _saliendo.value = si
        if (si) pedir()
    }

    /** Windows no deja ponerse delante sin más a un programa que no se está usando. */
    fun traerDelante(ventana: Window) {
        val encima = ventana.isAlwaysOnTop
        ventana.isAlwaysOnTop = true
        ventana.toFront()
        ventana.requestFocus()
        ventana.isAlwaysOnTop = encima
    }
}
