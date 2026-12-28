package org.nsh07.pomodoro.foco

import androidx.compose.runtime.withFrameNanos
import org.jetbrains.compose.resources.StringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_paso_bloquear
import tomato.shared.generated.resources.foco_paso_bloquear_texto
import tomato.shared.generated.resources.foco_paso_emparejado
import tomato.shared.generated.resources.foco_paso_emparejado_texto
import tomato.shared.generated.resources.foco_paso_emparejar
import tomato.shared.generated.resources.foco_paso_emparejar_texto
import tomato.shared.generated.resources.foco_paso_empezar
import tomato.shared.generated.resources.foco_paso_empezar_texto
import tomato.shared.generated.resources.foco_paso_que_hace
import tomato.shared.generated.resources.foco_paso_que_hace_texto

data class TextosDePaso(val titulo: StringResource, val texto: StringResource)

fun textosDe(paso: Paso, emparejado: Boolean): TextosDePaso = when (paso) {
    Paso.QUE_HACE -> TextosDePaso(Res.string.foco_paso_que_hace, Res.string.foco_paso_que_hace_texto)
    Paso.EMPAREJAR ->
        if (emparejado)
            TextosDePaso(Res.string.foco_paso_emparejado, Res.string.foco_paso_emparejado_texto)
        else TextosDePaso(Res.string.foco_paso_emparejar, Res.string.foco_paso_emparejar_texto)
    Paso.EMPEZAR -> TextosDePaso(Res.string.foco_paso_empezar, Res.string.foco_paso_empezar_texto)
    Paso.BLOQUEAR -> TextosDePaso(Res.string.foco_paso_bloquear, Res.string.foco_paso_bloquear_texto)
}

enum class Tipo { CAJA, PLACA, LINEA, ARCO, PUNTO, FLECHA, LOGO }
enum class Tono { TINTA, ACENTO, MARCA }

/** Las cuatro medidas dependen del tipo: están en `principal.py`, donde se pintan en el ordenador. */
data class Trazo(
    val tipo: Tipo, val a: Float, val b: Float, val c: Float, val d: Float,
    val color: Tono, val alfa: Float
)

/** De 0 a 1 entre dos momentos, con arranque y frenada suaves. */
private fun tramo(t: Float, desde: Float, hasta: Float): Float {
    val x = ((t - desde) / (hasta - desde)).coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

/**
 * Lo que se dibuja en el momento [t] (de 0 a 1) sobre 320 x 180.
 *
 * Igual que `escena` de `foco/pc/respaldo/textos.py`: se cambian a la vez.
 */
fun escena(paso: Paso, t: Float): List<Trazo> = buildList {
    fun pon(
        tipo: Tipo, a: Number, b: Number, c: Number, d: Number,
        color: Tono = Tono.TINTA, alfa: Float = 1f
    ) {
        if (alfa > 0)
            add(Trazo(tipo, a.toFloat(), b.toFloat(), c.toFloat(), d.toFloat(), color, alfa))
    }

    fun candado(x: Int, y: Int, alfa: Float) {
        pon(Tipo.CAJA, x - 7, y - 16, 14, 18, Tono.ACENTO, alfa)
        pon(Tipo.PLACA, x - 12, y - 4, 24, 18, Tono.ACENTO, alfa)
    }

    fun anillo(x: Int, y: Int, radio: Int, valor: Float) {
        pon(Tipo.ARCO, x, y, radio, 1, alfa = 0.15f)
        if (valor > 0) pon(Tipo.ARCO, x, y, radio, valor, Tono.ACENTO)
    }

    pon(Tipo.CAJA, 30, 40, 130, 84) // el ordenador
    pon(Tipo.LINEA, 95, 124, 95, 142)
    pon(Tipo.LINEA, 70, 142, 120, 142)
    pon(Tipo.CAJA, 222, 38, 60, 106) // el móvil
    when (paso) {
        Paso.QUE_HACE -> {
            anillo(95, 82, 28, tramo(t, 0.05f, 0.35f))
            val viaje = tramo(t, 0.35f, 0.55f)
            if (viaje > 0 && viaje < 1)
                pon(Tipo.PUNTO, 128 + 94 * viaje, 82 + 9 * viaje, 5, 0, Tono.ACENTO)
            anillo(252, 91, 22, tramo(t, 0.55f, 0.8f))
            candado(95, 83, tramo(t, 0.8f, 1f))
            candado(252, 92, tramo(t, 0.8f, 1f))
        }

        Paso.EMPAREJAR -> {
            for (n in 0..4) pon(
                Tipo.PUNTO, 169 + 11 * n, 91, 2.5f, 0,
                alfa = tramo(t, 0.1f + 0.1f * n, 0.2f + 0.1f * n)
            )
            val sale = tramo(t, 0.65f, 0.9f)
            pon(Tipo.LOGO, 191, 91, 24 + 16 * sale, 0, Tono.MARCA, sale)
        }

        Paso.EMPEZAR -> {
            val valor = 0.75f * tramo(t, 0.4f, 1f)
            fun reloj(x: Int, y: Int, radio: Int, desde: Float) {
                anillo(x, y, radio, valor)
                pon(Tipo.FLECHA, x, y, 18, 0, Tono.ACENTO, 0.3f + 0.7f * tramo(t, desde, desde + 0.1f))
            }
            reloj(252, 91, 22, 0.35f)
            reloj(95, 82, 28, 0.55f)
            val dedo = tramo(t, 0f, 0.3f)
            pon(
                Tipo.PUNTO, 300 - 44 * dedo, 160 - 63 * dedo, 9, 0,
                alfa = 0.5f * (1 - tramo(t, 0.4f, 0.55f))
            )
        }

        Paso.BLOQUEAR -> {
            val cierra = tramo(t, 0.25f, 0.6f)
            val tenue = 0.5f - 0.35f * cierra
            pon(Tipo.LINEA, 30, 58, 160, 58) // una web
            pon(Tipo.PLACA, 44, 70, 44, 40, alfa = tenue)
            pon(Tipo.LINEA, 102, 76, 146, 76, alfa = tenue)
            pon(Tipo.LINEA, 102, 90, 146, 90, alfa = tenue)
            for (x in listOf(232, 256)) for (y in listOf(60, 84, 108)) // apps
                pon(Tipo.PLACA, x, y, 16, 16, alfa = tenue)
            candado(95, 92, cierra)
            candado(252, 92, cierra)
            val para = tramo(t, 0.7f, 0.95f) // el botón de parar
            pon(Tipo.ARCO, 191, 91, 16, 1, alfa = para)
            pon(Tipo.PLACA, 185, 85, 12, 12, alfa = para)
        }
    }
}

private const val DURA = 3_500_000_000f // nanosegundos

/**
 * Lleva el dibujo de 0 a 1 una sola vez y lo deja en la imagen final. Se detiene al cancelarse.
 *
 * @param animado false si el móvil tiene las animaciones quitadas: directamente la imagen final
 */
suspend fun animarGuia(animado: Boolean, poner: (Float) -> Unit) {
    if (!animado) return poner(1f)
    val inicio = withFrameNanos { it }
    var t = 0f
    poner(t)
    while (t < 1f) {
        t = withFrameNanos { ((it - inicio) / DURA).coerceAtMost(1f) }
        poner(t)
    }
}
