package org.nsh07.pomodoro.foco

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Un servicio de foco/blocklist.json, la lista que comparten el PC y el móvil. */
@Serializable
data class Servicio(
    val id: String,
    val enabled: Boolean = true,
    val domains: List<String> = emptyList(),
    val android: List<String> = emptyList(),
    @SerialName("windows_exe") val windowsExe: List<String> = emptyList(),
) {
    val nombre: String
        get() = when (id) {
            "tiktok" -> "TikTok"
            "youtube" -> "YouTube"
            else -> id.replaceFirstChar { it.uppercase() }
        }
}

@Serializable
private data class Lista(val version: Int, val services: List<Servicio>)

private val json = Json { ignoreUnknownKeys = true }

fun leerLista(texto: String): List<Servicio> {
    val lista = json.decodeFromString<Lista>(texto)
    require(lista.version == 1) { "versión ${lista.version} desconocida" }
    return lista.services
}
