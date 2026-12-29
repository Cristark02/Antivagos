package org.nsh07.pomodoro.foco

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.Properties
import kotlin.reflect.KProperty

private const val BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

/** Como el que crea foco/pc/config.go. Solo si lo pide el usuario. */
internal fun codigoNuevo(): String {
    val azar = SecureRandom()
    return List(16) { BASE32[azar.nextInt(BASE32.length)] }.joinToString("").chunked(4).joinToString("-")
}

/** Lo de Foco en un fichero de la carpeta del usuario. El código es un secreto: no va en errores. */
internal class AlmacenEscritorio(private val fichero: File) : Almacen, AlmacenPrimerUso {
    private val datos = Properties()

    init {
        try {
            if (fichero.isFile) datos.load(leerInsistiendo().reader())
        } catch (_: Exception) { // roto: como si no estuviera
            datos.clear()
        }
    }

    /** Si otro programa lo tiene cogido un momento, darlo por roto borraría el emparejamiento. */
    private fun leerInsistiendo(): String {
        repeat(20) {
            try {
                return fichero.readText()
            } catch (_: IOException) {
                Thread.sleep(100)
            }
        }
        return fichero.readText()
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

    override var primerUsoVisto by Apuntado("guia")

    /** Si ya se ha dicho que al cerrar la ventana se queda en la bandeja */
    var bandejaExplicada by Apuntado("bandeja")

    /** «No volver a avisar» de que el móvil no contesta */
    var sinAvisoQr by Apuntado("sin_aviso_qr")

    /** El relojito sobre la barra de tareas: apagado mientras no se pida */
    var relojito by Apuntado("relojito")

    /** Dónde lo ha dejado el usuario, o null */
    var sitioRelojito: Sitio?
        get() = Sitio.leer(leer("relojito_sitio"))
        set(value) = try {
            guardar("relojito_sitio", value?.escrito())
        } catch (_: IOException) {
            // Vale hasta que se cierre la app
        }

    /** Algo que se apunta una vez. Si no se puede guardar, vale hasta que se cierre la app. */
    private inner class Apuntado(private val clave: String) {
        private var ahora: Boolean? = null
        operator fun getValue(yo: Any?, propiedad: KProperty<*>) = ahora ?: (leer(clave) == "si")
        operator fun setValue(yo: Any?, propiedad: KProperty<*>, valor: Boolean) {
            ahora = valor
            try {
                guardar(clave, if (valor) "si" else null)
            } catch (_: IOException) {
                // Se repetirá la próxima vez
            }
        }
    }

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
