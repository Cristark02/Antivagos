package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.nsh07.pomodoro.service.TimerManager

/**
 * Milisegundos en un reloj que no salta y que también cuenta el tiempo dormido o hibernado. En
 * Windows, nanoTime lo hace: es QueryPerformanceCounter. Lo comprueba AguanteTest.
 */
internal fun relojQueNoDuerme(): Long = System.nanoTime() / 1_000_000

/**
 * Foco en el ordenador: lo que en Android hacen los servicios. Mantiene la red abierta mientras
 * haya código, y el bloqueo según el temporizador, haya código o no.
 *
 * @param salida por dónde se sale a la red, o null sin ella. Si cambia, se vuelve a abrir
 * @param alAplicar al arrancar y tras cada estado remoto aplicado
 */
internal class Escritorio(
    private val timer: TimerManager,
    almacen: Almacen,
    abrir: () -> Red,
    private val salida: () -> Any?,
    private val guardia: Guardia,
    val servicios: ServiciosPc,
    private val alAplicar: suspend () -> Unit,
    private val ambito: CoroutineScope,
    private val cadaVigilancia: Long = 5_000,
    private val ahora: () -> Long = ::relojQueNoDuerme,
) {
    private var escucha: Job? = null
    private var arrancado = false

    val situacion get() = guardia.situacion

    val control = Control(
        timer = timer,
        almacen = almacen,
        concedido = { true }, // Windows no los pide
        abrir = abrir,
        escuchar = ::escuchar,
        alAplicar = alAplicar,
        ahora = ahora,
        ambito = ambito,
    )

    @Synchronized
    fun arrancar() {
        if (arrancado) return
        arrancado = true
        control.arrancar()
        control.alAbrir()
        ambito.launch { recuperar() }
        ambito.launch { bloquear() }
        ambito.launch { vigilarRed() }
        ambito.launch { cerrarLoBloqueado() }
    }

    @Synchronized
    private fun escuchar(si: Boolean) {
        if (!si) escucha?.cancel()
        else if (escucha?.isActive != true) {
            val anterior = escucha // puede estar aún cerrando
            escucha = ambito.launch {
                anterior?.join()
                control.servirRed()
            }
        }
    }

    /** Un foco a medias de antes de reiniciar vuelve a contar solo, haya código o no. */
    private suspend fun recuperar() {
        timer.awaitRestore()
        alAplicar()
    }

    private suspend fun bloquear() {
        timer.awaitRestore()
        while (true) {
            guardia.revisar(timer.syncState())
            delay(500)
        }
    }

    /** Como en Linux, también lo que se abra durante el foco. */
    private suspend fun cerrarLoBloqueado() {
        timer.awaitRestore()
        while (true) {
            servicios.leer() // el servicio puede llegar o cambiar después
            cerrarProgramas(servicios.porCerrar(timer.syncState()))
            delay(2_000)
        }
    }

    /** El multicast solo se oye por la interfaz que había al abrirlo. */
    private suspend fun vigilarRed() {
        var antes = salida()
        var visto = ahora()
        while (true) {
            delay(cadaVigilancia)
            val esta = salida()
            val suspendido = ahora() - visto > cadaVigilancia + SIESTA
            visto = ahora()
            if (esta != antes || suspendido || esta != null && control.conexion.value == Conexion.SIN_RED)
                control.cambioDeRed(esta != null)
            antes = esta
        }
    }

    private companion object {
        /** Más retraso que este entre dos repasos es que el PC ha dormido. Si no, solo saluda de más */
        const val SIESTA = 2_000L
    }
}
