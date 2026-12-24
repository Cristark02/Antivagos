package org.nsh07.pomodoro.foco

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

/**
 * Pregunta a los DNS de la red, en claro y por UDP.
 *
 * @param servidores los de la red en uso ahora mismo
 * @param preparar deja el socket fuera de la VPN antes de usarlo; false si no se puede, y entonces
 * no se envía nada: volvería a entrar por la VPN
 * @param plazo lo que se espera a cada servidor, en milisegundos
 */
class Reenviador(
    private val servidores: () -> List<InetSocketAddress>,
    private val preparar: (DatagramSocket) -> Boolean,
    private val plazo: Int = 2_500,
) {
    /** La respuesta tal cual, o null si nadie contesta: quien preguntó ya reintenta. */
    fun preguntar(mensaje: ByteArray): ByteArray? =
        servidores().take(2).firstNotNullOfOrNull { servidor ->
            try {
                DatagramSocket().use { preguntar(it, servidor, mensaje) }
            } catch (_: Exception) {
                null
            }
        }

    private fun preguntar(
        socket: DatagramSocket, servidor: InetSocketAddress, mensaje: ByteArray
    ): ByteArray? {
        if (!preparar(socket)) return null
        socket.connect(servidor) // solo se oye a ese servidor
        socket.send(DatagramPacket(mensaje, mensaje.size))
        val limite = System.nanoTime() + plazo * 1_000_000L
        val buffer = ByteArray(65_535)
        while (true) {
            val queda = (limite - System.nanoTime()) / 1_000_000
            if (queda <= 0) return null
            socket.soTimeout = queda.toInt()
            val p = DatagramPacket(buffer, buffer.size)
            socket.receive(p)
            if (p.length >= 2 && buffer[0] == mensaje[0] && buffer[1] == mensaje[1])
                return buffer.copyOf(p.length)
        }
    }
}

/**
 * Decide qué se contesta a cada paquete que entra en la VPN. Los dominios no se guardan ni se
 * escriben en ningún sitio, tampoco al fallar.
 */
class FiltroDns(private val bloqueados: Set<String>, private val reenviador: Reenviador) {
    /** El paquete de vuelta, o null si no hay. Espera a la red si el dominio está permitido. */
    fun atender(paquete: ByteArray): ByteArray? {
        val consulta = leerConsulta(paquete) ?: return null
        if (estaBloqueado(consulta.dominio, bloqueados)) return consulta.noExiste()
        return reenviador.preguntar(consulta.mensaje)?.let(consulta::respuesta)
    }
}
