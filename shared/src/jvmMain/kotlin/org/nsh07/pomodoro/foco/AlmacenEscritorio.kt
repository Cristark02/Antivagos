package org.nsh07.pomodoro.foco

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.Properties

private const val BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

/** Como el que crea foco/pc/config.go. Solo si lo pide el usuario. */
internal fun codigoNuevo(): String {
    val azar = SecureRandom()
    return List(16) { BASE32[azar.nextInt(BASE32.length)] }.joinToString("").chunked(4).joinToString("-")
}

/** Lo de Foco en un fichero de la carpeta del usuario. El código es un secreto: no va en errores. */
internal class AlmacenEscritorio(private val fichero: File) : Almacen {
    private val datos = Properties()

    init {
        try {
            if (fichero.isFile) fichero.reader().use(datos::load)
        } catch (_: Exception) { // roto: como si no estuviera
            datos.clear()
        }
    }

    override var codigo: String?
        get() = leer("codigo")
        set(value) = guardar("codigo", value)

    override val id: String = leer("id")
        ?: "pc-%08x".format(SecureRandom().nextInt()).also { nuevo ->
            try {
                guardar("id", nuevo)
            } catch (_: IOException) {
                // Vale para esta vez
            }
        }

    override var rev: Long
        get() = leer("rev")?.toLongOrNull() ?: 0
        set(value) = try {
            guardar("rev", value.toString())
        } catch (_: IOException) {
            // Se vuelve a guardar en el siguiente cambio
        }

    /** Windows no pide permisos. */
    override var avisosExplicados = true

    @Synchronized
    private fun leer(clave: String): String? = datos.getProperty(clave)

    @Synchronized
    private fun guardar(clave: String, valor: String?) {
        val antes = datos.getProperty(clave)
        if (valor == null) datos.remove(clave) else datos.setProperty(clave, valor)
        try {
            Files.createDirectories(fichero.absoluteFile.parentFile.toPath())
            // De golpe: un corte no lo deja a medias
            val nuevo = File("${fichero.path}.nuevo")
            nuevo.writer().use { datos.store(it, null) }
            Files.move(nuevo.toPath(), fichero.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            if (antes == null) datos.remove(clave) else datos.setProperty(clave, antes)
            throw e
        }
    }
}
