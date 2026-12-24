package org.nsh07.pomodoro.foco

import android.content.Context
import android.net.wifi.WifiManager
import java.io.IOException
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketAddress

// Los mismos que en foco/pc/sincro/udp.go
private const val GRUPO = "239.255.70.67"
private const val PUERTO = 53570

private val DE_RED_LOCAL = listOf("wlan", "eth", "swlan", "ap")

/**
 * Multicast por la wifi (o el cable, o el punto de acceso del propio móvil), nunca por los datos.
 * Mientras está abierta mantiene el MulticastLock: sin él, Android descarta lo que llega.
 */
class RedMulticast(context: Context) : Red {
    private val interfaz = NetworkInterface.getNetworkInterfaces()?.asSequence().orEmpty()
        .filter { i ->
            i.isUp && !i.isLoopback && i.supportsMulticast() &&
                    DE_RED_LOCAL.any { i.name.startsWith(it) } &&
                    i.inetAddresses.asSequence().any { it is Inet4Address }
        }
        .minByOrNull { i -> DE_RED_LOCAL.indexOfFirst { i.name.startsWith(it) } }
        ?: throw IOException("No hay wifi ni cable")

    private val grupo = InetSocketAddress(InetAddress.getByName(GRUPO), PUERTO)

    private val cerrojo = context.applicationContext.getSystemService(WifiManager::class.java)
        .createMulticastLock("foco").apply { setReferenceCounted(false) }

    private val socket = MulticastSocket(null as SocketAddress?)

    init {
        try {
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(PUERTO))
            socket.networkInterface = interfaz
            socket.timeToLive = 1
            socket.joinGroup(grupo, interfaz)
            cerrojo.acquire()
        } catch (e: Exception) {
            socket.close()
            throw e
        }
    }

    override fun enviar(datos: ByteArray) = socket.send(DatagramPacket(datos, datos.size, grupo))

    override fun recibir(): ByteArray {
        val paquete = DatagramPacket(ByteArray(2048), 2048) // un mensaje ocupa unos 250 bytes
        socket.receive(paquete)
        return paquete.data.copyOf(paquete.length)
    }

    override fun cerrar() {
        socket.close()
        if (cerrojo.isHeld) cerrojo.release()
    }
}
