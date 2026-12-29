package org.nsh07.pomodoro.foco

import java.awt.Rectangle
import kotlin.math.abs
import kotlin.math.roundToInt

/** Un trozo libre de la barra, en píxeles de la pantalla. */
data class Hueco(val desde: Int, val hasta: Int)

/** Una barra de tareas: hay una por pantalla. Todo en píxeles de verdad, sin escalar. */
data class Barra(
    val pantalla: String,
    val monitor: Rectangle,
    val caja: Rectangle,
    val escala: Float,
    val huecos: List<Hueco>,
    /** Hay algo encima: un juego o un vídeo a pantalla completa */
    val tapada: Boolean = false,
) {
    /** Si se oculta sola, asoma un par de píxeles o está a medio salir. */
    val seVe: Boolean get() = !tapada && caja.intersection(monitor).let { it.width > 0 && it.height * 10 >= caja.height * 9 }
}

/** Dónde lo ha dejado el usuario: en qué pantalla y a qué altura de la barra, de 0 a 1. */
data class Sitio(val pantalla: String, val parte: Float) {
    fun escrito() = "$parte|$pantalla"

    companion object {
        fun leer(texto: String?): Sitio? {
            val parte = texto?.substringBefore('|')?.toFloatOrNull()?.takeUnless { it.isNaN() } ?: return null
            val pantalla = texto.substringAfter('|', "").ifEmpty { return null }
            return Sitio(pantalla, parte.coerceIn(0f, 1f))
        }
    }
}

private const val ANCHO = 112
private const val ALTO = 40
private const val MARGEN = 4
private const val WIDGETS = 170

/** El reloj de las otras pantallas no es una ventana y no se puede medir. */
private const val RELOJ_SIN_MEDIR = 180

/**
 * Lo que queda libre en una barra. Lo que no se puede medir se deja aparte, por si está.
 *
 * @param once en Windows 10 los iconos dicen ocupar todo lo que podrían, y no se sabe dónde acaban
 * @param centrada los iconos en el centro, como viene Windows 11
 */
fun huecosDe(
    caja: Rectangle, escala: Float, inicio: Rectangle?, iconos: Rectangle?, bandeja: Rectangle?,
    once: Boolean, centrada: Boolean, widgets: Boolean,
): List<Hueco> {
    val conWidgets = if (widgets) (WIDGETS * escala).roundToInt() else 0
    val fin = (bandeja?.x ?: (caja.x + caja.width - (RELOJ_SIN_MEDIR * escala).roundToInt())) -
            if (centrada) 0 else conWidgets // con los iconos a la izquierda, van junto a la bandeja
    val acaban = when {
        iconos == null -> caja.x + caja.width / 2
        once -> iconos.x + iconos.width
        else -> iconos.x + iconos.width / 2
    }
    val izquierda = (inicio ?: iconos)?.takeIf { once && centrada }?.let { Hueco(caja.x + conWidgets, it.x) }
    return listOfNotNull(izquierda, Hueco(acaban, fin)).filter { it.desde < it.hasta }
}

/** El sitio más cercano a [x] en el que cabe entero, o null. */
private fun colocar(barra: Barra, x: Int): Rectangle? {
    if (!barra.seVe || barra.caja.width <= barra.caja.height) return null // de lado no cabe
    fun px(dp: Int) = (dp * barra.escala).roundToInt()
    val ancho = px(ANCHO)
    val alto = minOf(barra.caja.height - px(MARGEN), px(ALTO))
    val sitio = barra.huecos.filter { it.hasta - it.desde >= ancho + 2 * px(MARGEN) }
        .map { x.coerceIn(it.desde + px(MARGEN), it.hasta - px(MARGEN) - ancho) }
        .minByOrNull { abs(it - x) } ?: return null
    return Rectangle(sitio, barra.caja.y + (barra.caja.height - alto) / 2, ancho, alto)
}

/** Dónde poner el relojito ahora, o null si no debe verse. La primera barra es la principal. */
fun dondeVa(barras: List<Barra>, sitio: Sitio?): Rectangle? {
    val barra = barras.firstOrNull { it.pantalla == sitio?.pantalla } ?: barras.firstOrNull() ?: return null
    return colocar(barra, barra.caja.x + ((sitio?.parte ?: 1f) * barra.caja.width).roundToInt())
}

/** Con el ratón en [x], [y], y cogido a [agarre] píxeles de su borde. */
fun alArrastrar(barras: List<Barra>, x: Int, y: Int, agarre: Int): Pair<Sitio, Rectangle>? {
    fun lejos(m: Rectangle) = maxOf(m.x - x, x - m.x - m.width + 1, 0) + maxOf(m.y - y, y - m.y - m.height + 1, 0)
    val barra = barras.filter { it.seVe }.minByOrNull { lejos(it.monitor) } ?: return null
    val donde = colocar(barra, x - agarre) ?: return null
    return Sitio(barra.pantalla, (donde.x - barra.caja.x).toFloat() / barra.caja.width) to donde
}
