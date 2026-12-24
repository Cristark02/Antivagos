package org.nsh07.pomodoro.foco

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Lo que viaja por la red. El formato está en foco/docs/arquitectura.md y es el mismo que el de
 * foco/pc/sincro/mensaje.go. Un campo ausente (null) se firma distinto que un cero.
 */
data class Mensaje(
    val type: String,
    val rev: Long? = null,
    val device: String,
    val mode: String? = null,
    val status: String? = null,
    val elapsedMs: Long? = null,
    val durationMs: Long? = null,
) {
    fun canonico(): String =
        listOf(type, rev, device, mode, status, elapsedMs, durationMs).joinToString("|") {
            it?.toString() ?: ""
        }

    /** El mensaje en JSON con su MAC. */
    fun firmar(clave: String): ByteArray = buildJsonObject {
        put("type", type)
        rev?.let { put("rev", it) }
        put("device", device)
        mode?.let { put("mode", it) }
        status?.let { put("status", it) }
        elapsedMs?.let { put("elapsed_ms", it) }
        durationMs?.let { put("duration_ms", it) }
        put("mac", mac(clave))
    }.toString().encodeToByteArray()

    private fun mac(clave: String): String = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(clave.encodeToByteArray(), "HmacSHA256"))
        doFinal(canonico().encodeToByteArray()).toHexString()
    }

    private fun completo(): Boolean {
        fun natural(n: Long?) = n != null && n >= 0
        // Una barra en device haría ambigua la cadena firmada
        if (device.isEmpty() || '|' in device) return false
        return when (type) {
            HELLO -> true
            ACK -> natural(rev)
            STATE -> mode in MODOS && status in ESTADOS &&
                    natural(rev) && natural(elapsedMs) && natural(durationMs)

            else -> false
        }
    }

    companion object {
        const val STATE = "state"
        const val HELLO = "hello"
        const val ACK = "ack"

        /**
         * Un mensaje ocupa unos 250 bytes. Sin tope, uno muy anidado desbordaría la pila del lector
         * de JSON antes de llegar a comprobar el MAC.
         */
        private const val MAXIMO = 1024

        private val MODOS = setOf("focus", "short_break", "long_break")
        private val ESTADOS = setOf("stopped", "running", "paused")
        private val ENTERO = Regex("-?(0|[1-9][0-9]*)")

        /** Lee un mensaje. Devuelve null si está roto, incompleto o mal firmado. */
        fun abrir(datos: ByteArray, clave: String): Mensaje? = if (datos.size > MAXIMO) null else try {
            val json = Json.parseToJsonElement(datos.decodeToString()) as? JsonObject
            json?.leer()?.takeIf {
                val mac = json.texto("mac").orEmpty()
                MessageDigest.isEqual(mac.encodeToByteArray(), it.mac(clave).encodeToByteArray()) &&
                        it.completo()
            }
        } catch (_: SerializationException) {
            null
        }

        private fun JsonObject.leer() = Mensaje(
            type = texto("type").orEmpty(),
            rev = entero("rev"),
            device = texto("device").orEmpty(),
            mode = texto("mode"),
            status = texto("status"),
            elapsedMs = entero("elapsed_ms"),
            durationMs = entero("duration_ms"),
        )

        private fun JsonObject.texto(campo: String): String? = when (val v = this[campo]) {
            null, JsonNull -> null
            is JsonPrimitive if v.isString -> v.content
            else -> throw SerializationException("$campo no es un texto")
        }

        // La biblioteca aceptaría también "7" entre comillas; Go no
        private fun JsonObject.entero(campo: String): Long? = when (val v = this[campo]) {
            null, JsonNull -> null
            is JsonPrimitive if !v.isString && ENTERO.matches(v.content) ->
                v.content.toLongOrNull() ?: throw SerializationException("$campo no cabe")

            else -> throw SerializationException("$campo no es un entero")
        }
    }
}
