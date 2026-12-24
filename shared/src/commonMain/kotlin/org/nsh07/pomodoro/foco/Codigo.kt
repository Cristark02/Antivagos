package org.nsh07.pomodoro.foco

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
        letras.isEmpty() -> "Escribe el código que muestra tu ordenador."
        rara != null -> "El código no puede llevar «$rara»: solo letras sin tilde ni eñe y " +
                "cifras del 2 al 7 (no usa 0, 1, 8 ni 9)."

        letras.length != 16 -> "El código tiene 16 caracteres y has escrito ${letras.length}."
        else -> return Codigo(letras.chunked(4).joinToString("-"), null)
    }
    return Codigo(null, error)
}
