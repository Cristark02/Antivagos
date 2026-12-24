package org.nsh07.pomodoro.foco

import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.nio.ByteBuffer

// Paquetes escritos aparte del código que se prueba: si los dos se equivocaran igual, no se vería.

const val TIPO_A = 1
const val TIPO_AAAA = 28

/** Una consulta DNS como las del sistema, con su registro EDNS al final. */
fun mensajeDns(dominio: String, id: Int = 0x1234, tipo: Int = TIPO_A): ByteArray {
    val s = ByteArrayOutputStream()
    fun corto(v: Int) { s.write(v shr 8); s.write(v and 0xff) }
    corto(id)
    corto(0x0100) // RD
    corto(1); corto(0); corto(0); corto(1)
    if (dominio.isNotEmpty()) dominio.split(".").forEach {
        s.write(it.length)
        s.write(it.toByteArray())
    }
    s.write(0)
    corto(tipo); corto(1)
    s.write(byteArrayOf(0, 0, 41, 0x10, 0, 0, 0, 0, 0, 0, 0))
    return s.toByteArray()
}

fun paquete(
    datos: ByteArray, de: String = "192.0.2.1", a: String = "192.0.2.2",
    puertoDe: Int = 40_000, puertoA: Int = 53,
): ByteArray {
    val origen = InetAddress.getByName(de).address
    val destino = InetAddress.getByName(a).address
    val largoUdp = 8 + datos.size
    val b: ByteBuffer
    if (origen.size == 4) {
        b = ByteBuffer.allocate(20 + largoUdp)
        b.put(0x45).put(0).putShort((20 + largoUdp).toShort())
        b.putShort(7).putShort(0).put(64).put(17).putShort(0).put(origen).put(destino)
        b.putShort(10, suma(b.array().copyOf(20)).toShort())
    } else {
        b = ByteBuffer.allocate(40 + largoUdp)
        b.putInt(0x60000000).putShort(largoUdp.toShort()).put(17).put(64).put(origen).put(destino)
    }
    val udp = b.position()
    b.putShort(puertoDe.toShort()).putShort(puertoA.toShort()).putShort(largoUdp.toShort())
    b.putShort(0).put(datos)
    b.putShort(udp + 6, sumaUdp(b.array()).toShort())
    return b.array()
}

/** La suma de Internet (RFC 1071): con el checksum bien puesto, da 0. */
fun suma(datos: ByteArray): Int {
    var total = 0L
    for (i in datos.indices) {
        val v = datos[i].toLong() and 0xff
        total += if (i % 2 == 0) v shl 8 else v
    }
    while (total > 0xffff) total = (total and 0xffff) + (total shr 16)
    return total.toInt().inv() and 0xffff
}

/** La del UDP de un paquete, con su pseudocabecera. */
fun sumaUdp(p: ByteArray): Int {
    val v4 = p[0].toInt() shr 4 == 4
    val udp = p.copyOfRange(if (v4) 20 else 40, p.size)
    val direcciones = if (v4) p.copyOfRange(12, 20) else p.copyOfRange(8, 40)
    val resto = byteArrayOf(0, 17, (udp.size shr 8).toByte(), udp.size.toByte())
    return suma(direcciones + resto + udp)
}

/** Lo que lleva dentro el UDP. */
fun contenido(p: ByteArray) = p.copyOfRange(if (p[0].toInt() shr 4 == 4) 28 else 48, p.size)

fun ByteArray.corto(i: Int) = (this[i].toInt() and 0xff shl 8) or (this[i + 1].toInt() and 0xff)
