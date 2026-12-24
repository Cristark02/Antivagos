package org.nsh07.pomodoro.foco

private const val UDP = 17
private const val PUERTO_DNS = 53
private const val CABECERA_DNS = 12

private fun ByteArray.byte(i: Int) = this[i].toInt() and 0xff
private fun ByteArray.corto(i: Int) = (byte(i) shl 8) or byte(i + 1)
private fun ByteArray.ponerCorto(i: Int, v: Int) {
    this[i] = (v shr 8).toByte()
    this[i + 1] = v.toByte()
}

/**
 * Una consulta DNS sacada de un paquete IP. No es una data class a propósito: su toString no debe
 * enseñar el dominio.
 */
class ConsultaDns internal constructor(
    /** En minúsculas y sin punto final; vacío, la raíz */
    val dominio: String,
    /** El mensaje DNS tal cual llegó */
    val mensaje: ByteArray,
    private val finPregunta: Int,
    private val origen: ByteArray,
    private val destino: ByteArray,
    private val puerto: Int,
) {
    /** El paquete IP que devuelve [dns] a quien preguntó. */
    fun respuesta(dns: ByteArray): ByteArray {
        val v4 = origen.size == 4
        val cabecera = if (v4) 20 else 40
        val largoUdp = 8 + dns.size
        val p = ByteArray(cabecera + largoUdp)
        if (v4) {
            p[0] = 0x45
            p.ponerCorto(2, p.size)
            p[6] = 0x40 // no fragmentar
            p[8] = 64
            p[9] = UDP.toByte()
        } else {
            p[0] = 0x60
            p.ponerCorto(4, largoUdp)
            p[6] = UDP.toByte()
            p[7] = 64
        }
        val direcciones = if (v4) 12 else 8
        destino.copyInto(p, direcciones)
        origen.copyInto(p, direcciones + destino.size)
        if (v4) p.ponerCorto(10, sumar(p, 0, 20).inv())

        p.ponerCorto(cabecera, PUERTO_DNS)
        p.ponerCorto(cabecera + 2, puerto)
        p.ponerCorto(cabecera + 4, largoUdp)
        dns.copyInto(p, cabecera + 8)
        // Las direcciones van justo antes del UDP: se suman con él como pseudocabecera
        val suma = sumar(p, direcciones, p.size, UDP + largoUdp).inv() and 0xffff
        p.ponerCorto(cabecera + 6, if (suma == 0) 0xffff else suma)
        return p
    }

    /** El paquete que contesta que el dominio no existe (NXDOMAIN). */
    fun noExiste(): ByteArray {
        val dns = mensaje.copyOf(finPregunta)
        // Se conservan el ID, el opcode y RD
        dns[2] = (dns.byte(2) and 0x79 or 0x80).toByte()
        dns[3] = 0x83.toByte() // RA y NXDOMAIN
        dns.fill(0, 6, CABECERA_DNS)
        return respuesta(dns)
    }

    /** La suma en complemento a uno de RFC 1071, sin invertir. */
    private fun sumar(p: ByteArray, desde: Int, hasta: Int, inicial: Int = 0): Int {
        var total = inicial
        for (i in desde until hasta) total += if ((i - desde) % 2 == 0) p.byte(i) shl 8 else p.byte(i)
        while (total > 0xffff) total = (total and 0xffff) + (total ushr 16)
        return total
    }
}

/** La consulta DNS que lleva un paquete, o null si no es una consulta normal y entera por UDP. */
fun leerConsulta(paquete: ByteArray, largo: Int = paquete.size): ConsultaDns? {
    if (largo < 1 || largo > paquete.size) return null
    val udp: Int
    val fin: Int
    val direcciones: IntRange
    when (paquete.byte(0) shr 4) {
        4 -> {
            if (largo < 20) return null
            udp = (paquete.byte(0) and 0xf) * 4
            fin = paquete.corto(2)
            val fragmento = paquete.corto(6) and 0x3fff != 0
            if (udp < 20 || fragmento || paquete.byte(9) != UDP) return null
            direcciones = 12 until 20
        }

        6 -> {
            if (largo < 40) return null
            udp = 40
            fin = 40 + paquete.corto(4)
            if (paquete.byte(6) != UDP) return null // el sistema no usa cabeceras extra para esto
            direcciones = 8 until 40
        }

        else -> return null
    }
    val dns = udp + 8
    if (fin > largo || dns + CABECERA_DNS > fin) return null
    if (paquete.corto(udp + 2) != PUERTO_DNS || paquete.corto(udp + 4) != fin - udp) return null
    if (paquete.byte(dns + 2) and 0x80 != 0 || paquete.corto(dns + 4) != 1) return null

    val dominio = StringBuilder()
    var i = dns + CABECERA_DNS
    while (true) {
        if (i >= fin) return null
        val etiqueta = paquete.byte(i++)
        if (etiqueta == 0) break
        if (etiqueta > 63 || i + etiqueta > fin) return null
        if (dominio.isNotEmpty()) dominio.append('.')
        repeat(etiqueta) { dominio.append(paquete.byte(i++).toChar()) }
        if (dominio.length > 253) return null
    }
    i += 4 // tipo y clase
    if (i > fin) return null

    val mitad = direcciones.first + direcciones.count() / 2
    return ConsultaDns(
        dominio = dominio.toString().lowercase(),
        mensaje = paquete.copyOfRange(dns, fin),
        finPregunta = i - dns,
        origen = paquete.copyOfRange(direcciones.first, mitad),
        destino = paquete.copyOfRange(mitad, direcciones.last + 1),
        puerto = paquete.corto(udp),
    )
}

/** Si [dominio] es uno de [lista] o cuelga de él. */
fun estaBloqueado(dominio: String, lista: Set<String>): Boolean {
    var resto = dominio
    while (resto !in lista) {
        val punto = resto.indexOf('.')
        if (punto < 0) return false
        resto = resto.substring(punto + 1)
    }
    return true
}
