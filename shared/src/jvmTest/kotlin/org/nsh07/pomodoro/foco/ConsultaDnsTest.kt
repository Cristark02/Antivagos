package org.nsh07.pomodoro.foco

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MOVIL6 = "fd00:6f63:6f::1"
private const val DNS6 = "fd00:6f63:6f::2"

class ConsultaDnsTest {
    private val v4 = paquete(mensajeDns("www.TikTok.com"))
    private val v6 = paquete(mensajeDns("www.tiktok.com", tipo = TIPO_AAAA), MOVIL6, DNS6)

    @Test
    fun `saca el dominio de una consulta por IPv4 y por IPv6`() {
        assertEquals("www.tiktok.com", leerConsulta(v4)?.dominio) // siempre en minúsculas
        assertEquals("www.tiktok.com", leerConsulta(v6)?.dominio)
        assertEquals("", leerConsulta(paquete(mensajeDns("")))?.dominio) // la raíz
    }

    @Test
    fun `solo mira el largo indicado, no lo que sobra en el buffer`() {
        assertEquals("www.tiktok.com", leerConsulta(v4 + ByteArray(500) { 9 }, v4.size)?.dominio)
        assertNull(leerConsulta(v4, v4.size - 1))
    }

    @Test
    fun `lo que no es una consulta DNS se ignora`() {
        val dns = mensajeDns("tiktok.com")
        assertNull(leerConsulta(paquete(dns, puertoA = 853)))
        assertNull(leerConsulta(v4.copyOf().also { it[9] = 6 })) // TCP
        assertNull(leerConsulta(v6.copyOf().also { it[6] = 6 }))
        assertNull(leerConsulta(v4.copyOf().also { it[6] = 0x20 })) // un fragmento
        assertNull(leerConsulta(paquete(dns.copyOf().also { it[2] = 0x81.toByte() }))) // respuesta
        assertNull(leerConsulta(paquete(dns.copyOf().also { it[5] = 0 }))) // sin pregunta
        assertNull(leerConsulta(paquete(dns.copyOf().also { it[12] = 0xc0.toByte() }))) // puntero
        assertNull(leerConsulta(ByteArray(0)))
    }

    @Test
    fun `a un dominio bloqueado se contesta que no existe`() {
        for ((pregunta, cabecera) in listOf(v4 to 20, v6 to 40)) {
            val r = assertNotNull(leerConsulta(pregunta)).noExiste()

            // Direcciones y puertos, al revés
            val direccion = if (cabecera == 20) 4 else 16
            val desde = if (cabecera == 20) 12 else 8
            assertContentEquals(
                pregunta.copyOfRange(desde, desde + direccion),
                r.copyOfRange(desde + direccion, desde + 2 * direccion)
            )
            assertContentEquals(
                pregunta.copyOfRange(desde + direccion, desde + 2 * direccion),
                r.copyOfRange(desde, desde + direccion)
            )
            assertEquals(53, r.corto(cabecera))
            assertEquals(40_000, r.corto(cabecera + 2))

            // Largos y sumas
            assertEquals(r.size - cabecera, r.corto(cabecera + 4))
            assertEquals(0, sumaUdp(r))
            if (cabecera == 20) {
                assertEquals(r.size, r.corto(2))
                assertEquals(0, suma(r.copyOf(20)))
            } else assertEquals(r.size - 40, r.corto(4))

            val dns = contenido(r)
            assertEquals(0x1234, dns.corto(0))
            assertEquals(0x8183, dns.corto(2)) // respuesta, RD, RA y NXDOMAIN
            assertEquals(listOf(1, 0, 0, 0), listOf(4, 6, 8, 10).map { dns.corto(it) })
            // La misma pregunta, sin el EDNS
            val original = contenido(pregunta)
            assertContentEquals(original.copyOfRange(12, original.size - 11), dns.copyOfRange(12, dns.size))
        }
    }

    @Test
    fun `las sumas salen bien con cualquier contenido`() {
        val azar = Random(6)
        for (p in listOf(v4, v6)) repeat(500) {
            val r = leerConsulta(p)!!.respuesta(azar.nextBytes(azar.nextInt(1, 1400)))
            assertEquals(0, sumaUdp(r))
            // En UDP, 0 quiere decir «sin suma»
            assertTrue(r.corto(if (p === v4) 26 else 46) != 0)
        }
    }

    @Test
    fun `bloquea el dominio y lo que cuelga de el`() {
        val lista = setOf("tiktok.com", "x.com")
        for (si in listOf("tiktok.com", "a.tiktok.com", "a.b.tiktok.com", "x.com"))
            assertTrue(estaBloqueado(si, lista), si)
        for (no in listOf("notiktok.com", "netflix.com", "tiktok.com.es", "com", "", "tiktok.co"))
            assertFalse(estaBloqueado(no, lista), no)
        assertFalse(estaBloqueado("tiktok.com", emptySet()))
    }

    @Test
    fun `un paquete roto o al azar nunca falla`() {
        val azar = Random(2026)
        repeat(1000) { i ->
            val base = if (azar.nextBoolean()) v4 else v6
            val p = when (i % 4) {
                0 -> azar.nextBytes(azar.nextInt(0, 200))
                1 -> base.copyOf(azar.nextInt(0, base.size)) // cortado
                2 -> base.copyOf().also { p -> // con bytes cambiados
                    repeat(azar.nextInt(1, 6)) { p[azar.nextInt(p.size)] = azar.nextInt().toByte() }
                }

                // Bien envuelto pero con un DNS al azar, para llegar hasta el nombre
                else -> paquete(
                    byteArrayOf(0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) + azar.nextBytes(azar.nextInt(0, 300))
                )
            }
            leerConsulta(p)?.noExiste()
            // Y con el largo que dice el paquete cortado dentro de un buffer mayor
            leerConsulta(p + ByteArray(300), p.size)?.noExiste()
        }
    }
}
