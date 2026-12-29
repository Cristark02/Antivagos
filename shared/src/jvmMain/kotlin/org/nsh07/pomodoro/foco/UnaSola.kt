package org.nsh07.pomodoro.foco

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import kotlin.concurrent.thread

/**
 * Una sola copia de la app por usuario: dos serían dos equipos con el mismo id. La que manda tiene
 * un fichero bloqueado, que el sistema suelta aunque se cierre de golpe. Las demás le avisan por un
 * socket para que enseñe su ventana.
 */
class UnaSola(private val carpeta: File) : Closeable {
    private var cerrojo: FileChannel? = null
    private var oyente: ServerSocketChannel? = null
    private val direccion by lazy { UnixDomainSocketAddress.of(File(carpeta, "ventana.sock").path) }

    /** Dice si esta es la primera. Si no lo es, ya la ha avisado y hay que salir. */
    fun abrir(alAvisar: () -> Unit): Boolean {
        val primera = try {
            carpeta.mkdirs()
            val canal = FileChannel.open(File(carpeta, "abierta.lock").toPath(), CREATE, WRITE)
            val mio = try {
                canal.tryLock() != null
            } catch (_: OverlappingFileLockException) {
                false
            }
            if (mio) cerrojo = canal else canal.close()
            mio
        } catch (_: IOException) {
            return true // sin poder saberlo, mejor abrir
        }
        if (primera) escuchar(alAvisar) else avisar()
        return primera
    }

    private fun escuchar(alAvisar: () -> Unit) {
        val servidor = try {
            File(carpeta, "ventana.sock").delete()
            ServerSocketChannel.open(StandardProtocolFamily.UNIX).also {
                oyente = it
                it.bind(direccion)
            }
        } catch (_: Exception) { // sin sockets Unix, o una ruta larga: las demás solo se cierran
            return
        }
        thread(isDaemon = true, name = "una-sola") {
            try {
                while (true) {
                    servidor.accept().close()
                    alAvisar()
                }
            } catch (_: IOException) {
                // Se ha cerrado
            }
        }
    }

    private fun avisar() {
        repeat(20) { // la otra puede estar arrancando
            try {
                SocketChannel.open(direccion).close()
                return
            } catch (_: Exception) {
                Thread.sleep(100)
            }
        }
    }

    override fun close() {
        oyente?.close()
        cerrojo?.close()
    }
}
