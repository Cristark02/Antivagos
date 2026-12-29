package org.nsh07.pomodoro.foco

import kotlin.io.encoding.Base64

/** Lo que hay que decir tras abrir un enlace. Con [codigo], pregunta antes de emparejar. */
data class AvisoQr(val texto: String, val codigo: String? = null)

/** Lo que lleva un QR del ordenador, ver foco/docs/arquitectura.md. */
sealed interface EnlaceFoco {
    /** Un mensaje `state`, sin comprobar */
    class Sync(val datos: ByteArray) : EnlaceFoco
    data class Pair(val codigo: String) : EnlaceFoco
}

private const val SYNC = "foco://sync?m="
internal const val PAIR = "foco://pair?c="

/** Un mensaje de 1024 bytes, que es el máximo, ocupa menos. Lo puede abrir cualquier web. */
private const val MAXIMO = 1500

private val BASE64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

/** @param datos un mensaje `state` firmado */
fun enlaceDeSincronizar(datos: ByteArray) = SYNC + BASE64.encode(datos).trimEnd('=')

/** Null si no es un enlace de Foco o está roto. */
fun leerEnlace(texto: String): EnlaceFoco? = when {
    texto.length > MAXIMO -> null
    texto.startsWith(SYNC) -> try {
        EnlaceFoco.Sync(BASE64.decode(texto.removePrefix(SYNC)))
    } catch (_: IllegalArgumentException) {
        null
    }

    texto.startsWith(PAIR) -> leerCodigo(texto.removePrefix(PAIR)).codigo?.let(EnlaceFoco::Pair)
    else -> null
}
