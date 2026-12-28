package org.nsh07.pomodoro.foco

import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_codigo_largo
import tomato.shared.generated.resources.foco_codigo_raro
import tomato.shared.generated.resources.foco_codigo_vacio

/** El código de emparejamiento tecleado: o vale ([codigo]) o dice por qué no ([error]). */
data class Codigo(val codigo: String?, val error: String?)

/**
 * La clave del HMAC es el texto tal cual lo crea install.sh: 16 letras base32 en grupos de cuatro.
 * Se admite teclearlo en minúsculas, sin guiones o con espacios.
 */
fun leerCodigo(texto: String): Codigo {
    val letras = texto.filterNot { it == '-' || it.isWhitespace() }.uppercase()
    val rara = letras.firstOrNull { it !in 'A'..'Z' && it !in '2'..'7' }
    val error = when {
        letras.isEmpty() -> texto(Res.string.foco_codigo_vacio)
        rara != null -> texto(Res.string.foco_codigo_raro, rara)
        letras.length != 16 -> texto(Res.string.foco_codigo_largo, letras.length)
        else -> return Codigo(letras.chunked(4).joinToString("-"), null)
    }
    return Codigo(null, error)
}
