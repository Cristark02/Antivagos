package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.utils.OS
import org.nsh07.pomodoro.utils.currentOS
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.StandardProtocolFamily
import java.net.StandardSocketOptions
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel

// Los mismos que en foco/pc/sincro/udp.go
private const val GRUPO = "239.255.70.67"
private const val PUERTO = 53570

/** Lo que hace falta saber de una interfaz de red para elegirla. */
internal data class Interfaz(val nombre: String, val activa: Boolean, val direcciones: List<InetAddress>)

/** La que tiene la dirección [salida]. La primera no vale: puede ser de una VPN o de Hyper-V. */
internal fun elegirInterfaz(todas: List<Interfaz>, salida: InetAddress?): Interfaz? =
    if (salida == null || salida.isLoopbackAddress) null
    else todas.firstOrNull { it.activa && salida in it.direcciones }

/** La dirección con la que este equipo sale a la red, o null si no hay. No envía nada. */
internal fun direccionDeSalida(): InetAddress? = try {
    DatagramChannel.open(StandardProtocolFamily.INET).use {
        // Una dirección reservada para documentación: sigue la ruta por defecto
        it.connect(InetSocketAddress(InetAddress.getByName("192.0.2.1"), 9))
        (it.localAddress as InetSocketAddress).address.takeUnless { a -> a.isAnyLocalAddress }
    }
} catch (_: IOException) {
    null
}

internal fun abrirRedEscritorio(): Red {
    val reales = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
    val salida = direccionDeSalida()
    val elegida = elegirInterfaz(
        reales.map { Interfaz(it.name, it.isUp, it.inetAddresses.toList()) }, salida
    ) ?: throw IOException("No hay red")
    return ConRespuesta(RedEscritorio(reales.first { it.name == elegida.nombre }, salida!!))
}

/** Multicast por una sola interfaz, como RedMulticast en Android. */
internal class RedEscritorio(
    interfaz: NetworkInterface, direccion: InetAddress, puerto: Int = PUERTO,
) : Red {
    private val grupo = InetSocketAddress(InetAddress.getByName(GRUPO), puerto)
    private val canal = DatagramChannel.open(StandardProtocolFamily.INET)

    init {
        try {
            require(direccion is Inet4Address)
            canal.setOption(StandardSocketOptions.SO_REUSEADDR, true)
            canal.setOption(StandardSocketOptions.IP_MULTICAST_IF, interfaz)
            canal.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true)
            canal.setOption(StandardSocketOptions.IP_MULTICAST_TTL, 1)
            // En Windows basta con escuchar en esa red. Linux así no recibiría el multicast
            canal.bind(
                if (currentOS == OS.WINDOWS) InetSocketAddress(direccion, puerto)
                else InetSocketAddress(puerto)
            )
            canal.join(grupo.address, interfaz)
        } catch (e: Exception) {
            canal.close()
            throw e
        }
    }

    override fun enviar(datos: ByteArray) {
        canal.send(ByteBuffer.wrap(datos), grupo)
    }

    override fun recibir(): ByteArray {
        val bufer = ByteBuffer.allocate(2048) // un mensaje ocupa unos 250 bytes
        canal.receive(bufer)
        return bufer.array().copyOf(bufer.position())
    }

    override fun cerrar() = canal.close()
}

/**
 * Contesta al móvil que busca un ordenador, como `Nodo.Recibir` en Go. Va aquí y no en [Nodo] para
 * que un móvil no conteste.
 */
internal class ConRespuesta(private val red: Red) : Red by red {
    override fun recibir(): ByteArray {
        while (true) {
            val datos = red.recibir()
            if (datos.decodeToString() != BUSCA) return datos
            try {
                red.enviar(AQUI.encodeToByteArray())
            } catch (_: IOException) {
                // Volverá a preguntar
            }
        }
    }
}
