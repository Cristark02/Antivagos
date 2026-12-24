package org.nsh07.pomodoro.foco

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un DNS de verdad en este equipo, que contesta lo que diga [contestar]. */
private class ServidorDns(private val contestar: (ByteArray) -> List<ByteArray>) {
    private val socket = DatagramSocket(0, InetAddress.getLoopbackAddress())
    val direccion get() = socket.localSocketAddress as InetSocketAddress
    val recibidos = CopyOnWriteArrayList<ByteArray>()

    init {
        thread(isDaemon = true) {
            try {
                while (true) {
                    val p = DatagramPacket(ByteArray(4096), 4096)
                    socket.receive(p)
                    val pregunta = p.data.copyOf(p.length)
                    recibidos += pregunta
                    contestar(pregunta).forEach {
                        socket.send(DatagramPacket(it, it.size, p.socketAddress))
                    }
                }
            } catch (_: IOException) {
            }
        }
    }

    fun cerrar() = socket.close()
}

class FiltroDnsTest {
    private val abiertos = mutableListOf<ServidorDns>()
    private val azar = Random(6)

    @AfterTest
    fun cerrar() = abiertos.forEach { it.cerrar() }

    private fun servidor(contestar: (ByteArray) -> List<ByteArray>) =
        ServidorDns(contestar).also { abiertos += it }

    private fun respuestaA(pregunta: ByteArray, largo: Int = 1400) =
        pregunta.copyOf(2) + byteArrayOf(0x81.toByte(), 0x80.toByte()) + azar.nextBytes(largo)

    private fun filtro(
        vararg servidores: ServidorDns, plazo: Int = 2_000,
        preparar: (DatagramSocket) -> Boolean = { true },
    ) = FiltroDns(setOf("tiktok.com"), Reenviador({ servidores.map { it.direccion } }, preparar, plazo))

    @Test
    fun `lo permitido va al DNS de la red y la respuesta vuelve intacta`() {
        lateinit var respuesta: ByteArray
        val dns = servidor { listOf(respuestaA(it).also { r -> respuesta = r }) }
        val pregunta = mensajeDns("es.wikipedia.org")

        val vuelta = assertNotNull(filtro(dns).atender(paquete(pregunta)))

        assertContentEquals(pregunta, dns.recibidos.single())
        assertContentEquals(respuesta, contenido(vuelta))
        assertEquals(0, sumaUdp(vuelta))
        assertEquals(40_000, vuelta.corto(22))
    }

    @Test
    fun `lo bloqueado no sale del movil`() {
        val dns = servidor { listOf(respuestaA(it)) }
        val vuelta = assertNotNull(filtro(dns).atender(paquete(mensajeDns("v16.tiktok.com"))))
        assertEquals(3, contenido(vuelta)[3].toInt() and 0xf)
        assertEquals(0, dns.recibidos.size)
    }

    @Test
    fun `cada socket se protege antes de enviar, y sin proteger no se envia`() {
        val dns = servidor { listOf(respuestaA(it)) }
        val vistos = mutableListOf<Int>()
        val filtro = filtro(dns, preparar = {
            assertFalse(it.isConnected) // Android no deja elegir la red de uno ya conectado
            vistos += dns.recibidos.size
            true
        })
        repeat(2) { assertNotNull(filtro.atender(paquete(mensajeDns("wikipedia.org")))) }
        assertEquals(listOf(0, 1), vistos)

        assertNull(filtro(dns, preparar = { false }).atender(paquete(mensajeDns("wikipedia.org"))))
        assertNull(
            filtro(dns, preparar = { throw IOException("no") })
                .atender(paquete(mensajeDns("wikipedia.org")))
        )
        assertEquals(2, dns.recibidos.size)
    }

    @Test
    fun `una respuesta con otro ID se descarta`() {
        lateinit var buena: ByteArray
        val dns = servidor {
            buena = respuestaA(it)
            listOf(buena.copyOf().also { r -> r[0] = 99 }, ByteArray(1), buena)
        }
        val vuelta = filtro(dns).atender(paquete(mensajeDns("wikipedia.org")))
        assertContentEquals(buena, contenido(assertNotNull(vuelta)))
    }

    @Test
    fun `si un DNS no contesta se prueba el siguiente, y sin ninguno no se espera siempre`() {
        val mudo = servidor { emptyList() }
        val bueno = servidor { listOf(respuestaA(it)) }
        val pregunta = paquete(mensajeDns("wikipedia.org"))
        assertNotNull(filtro(mudo, bueno, plazo = 100).atender(pregunta))
        assertNull(filtro(mudo, plazo = 100).atender(pregunta))
        assertNull(filtro().atender(pregunta))
    }

    @Test
    fun `lo que no es DNS se ignora sin fallar`() {
        val filtro = filtro()
        repeat(200) { assertNull(filtro.atender(azar.nextBytes(it))) }
    }

    @Test
    fun `tras 100 consultas no queda rastro de ningun dominio`() {
        val dns = servidor { listOf(respuestaA(it)) }
        val mudo = servidor { emptyList() }
        val filtros = listOf(
            filtro(dns), filtro(mudo, plazo = 5), filtro(dns, preparar = { throw IOException("no") })
        )
        val salida = ByteArrayOutputStream()
        val antes = System.out to System.err
        val aqui = File(".").canonicalFile
        val inicio = System.currentTimeMillis() - 1_000
        PrintStream(salida, true).let { System.setOut(it); System.setErr(it) }
        try {
            repeat(100) {
                val dominio = "secreto$it." + if (it % 4 == 0) "tiktok.com" else "ejemplo.org"
                val p = paquete(mensajeDns(dominio))
                val consulta = leerConsulta(p)
                println("$consulta ${filtros[it % 3]}") // ni si alguien los escribe por error
                filtros[it % 3].atender(p)
            }
        } finally {
            System.setOut(antes.first)
            System.setErr(antes.second)
        }
        assertTrue(salida.size() > 0)
        assertFalse("secreto" in salida.toString())

        val escritos = listOf(aqui, File(System.getProperty("java.io.tmpdir"))).flatMap { raiz ->
            raiz.walkTopDown().maxDepth(3).onEnter { it.canRead() && it.name != "build" }
                .filter { it.isFile && it.canRead() && it.lastModified() >= inicio && it.length() < 1_000_000 }
        }
        assertEquals(emptyList(), escritos.filter { "secreto" in it.readText(Charsets.ISO_8859_1) })
    }

    @Test
    fun `el codigo que ve los dominios no escribe registros ni ficheros`() {
        val fuentes = listOf(
            "src/commonMain/kotlin/org/nsh07/pomodoro/foco/ConsultaDns.kt",
            "src/commonMain/kotlin/org/nsh07/pomodoro/foco/FiltroDns.kt",
            "../androidApp/src/main/java/org/nsh07/pomodoro/foco/BloqueoVpnService.kt",
        )
        val prohibido = Regex("""\bLog\.|println|printStackTrace|\bFile\(|[pP]references|Room""")
        for (f in fuentes) assertNull(prohibido.find(File(f).readText())?.value, f)
    }
}
