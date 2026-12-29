package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La red de verdad, pero solo dentro de este equipo y en un puerto cualquiera. */
class RedEscritorioTest {
    private val puerto = DatagramSocket(0).use { it.localPort }
    private val redes = CopyOnWriteArrayList<Red>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun abrir(): Red {
        val local = InetAddress.getByName("127.0.0.1")
        return RedEscritorio(NetworkInterface.getByInetAddress(local), local, puerto).also { redes += it }
    }

    @AfterTest
    fun parar() = runBlocking {
        ambito.coroutineContext.job.cancelAndJoin()
        redes.forEach { it.cerrar() }
    }

    private fun vector(fichero: String) =
        Json.parseToJsonElement(File("../foco/vectors/$fichero").readText()).jsonObject

    private fun oir(red: Red) = CopyOnWriteArrayList<ByteArray>().also { oidos ->
        thread(isDaemon = true) { runCatching { while (true) oidos += red.recibir() } }
    }

    @Test
    fun `los mensajes comunes llegan enteros`() = runBlocking {
        val casos = vector("messages.json").getValue("cases").jsonArray
            .map { it.jsonObject.getValue("message").jsonPrimitive.content.encodeToByteArray() }
            .filter { it.size in 1..1024 }
        assertTrue(casos.size >= 15)
        val emisor = abrir()
        val oidos = oir(abrir())
        for ((i, caso) in casos.withIndex()) {
            emisor.enviar(caso)
            hasta("caso $i") { oidos.size > i }
            assertContentEquals(caso, oidos[i])
        }
    }

    @Test
    fun `contesta a quien busca un ordenador, y solo a eso`() = runBlocking {
        val casos = vector("find.json")
        val busca = casos.getValue("find").jsonPrimitive.content
        val aqui = casos.getValue("here").jsonPrimitive.content
        val movil = abrir()
        val oidosMovil = oir(movil)
        val oidosPc = oir(ConRespuesta(abrir()))

        movil.enviar("""{"type":"find","device":"x"}""".encodeToByteArray())
        movil.enviar(busca.encodeToByteArray())
        movil.enviar("fin".encodeToByteArray())
        hasta("fin") { oidosPc.any { it.decodeToString() == "fin" } }
        hasta("here") { oidosMovil.any { it.decodeToString() == aqui } }
        assertEquals(1, oidosMovil.count { it.decodeToString() == aqui })
        assertTrue(oidosPc.none { it.decodeToString() == busca }, "find no llega al nodo")
    }

    private inner class Equipo(id: String) {
        val cambios = CopyOnWriteArrayList<Estado>()
        val enviados = CopyOnWriteArrayList<Mensaje>()
        val enlace = Enlace({ ConRespuesta(abrir()) }) { true }
        val nodo = Nodo(id, CLAVE, {
            enviados += Mensaje.abrir(it, CLAVE)!!
            enlace.enviar(it)
        }, { System.nanoTime() / 1_000_000 }) { cambios += it }

        init {
            ambito.launch { enlace.servir(nodo::hola, nodo::recibir) }
        }
    }

    @Test
    fun `dos nodos se siguen en los dos sentidos y sin eco`() = runBlocking {
        val a = Equipo("movil-1")
        val b = Equipo("pc-1")
        hasta("conectados") { listOf(a, b).all { it.enlace.conexion.value == Conexion.CONECTADA } }
        var rev = 0L
        for ((de, otro) in listOf(a to b, b to a)) for (e in listOf(
            foco(Status.RUNNING, 0), foco(Status.PAUSED, MINUTO),
            foco(Status.RUNNING, MINUTO), PARADO
        )) {
            val antes = otro.enviados.count { it.type == Mensaje.STATE }
            de.nodo.cambio(e)
            rev++
            hasta("$e") { otro.nodo.rev() == rev && otro.cambios.lastOrNull()?.status == e.status }
            hasta("ack") { de.nodo.peerVisto() }
            assertEquals(rev, de.nodo.rev())
            assertEquals(antes, otro.enviados.count { it.type == Mensaje.STATE }, "hay eco")
        }
        assertEquals(4, a.cambios.size)
        assertEquals(4, b.cambios.size)
    }

    private fun interfaz(nombre: String, ip: String, activa: Boolean = true) =
        Interfaz(nombre, activa, listOf(InetAddress.getByName(ip)))

    @Test
    fun `usa la interfaz por la que se sale a la red`() {
        val todas = listOf(
            interfaz("Loopback", "127.0.0.1"),
            interfaz("vEthernet (Default Switch) Hyper-V", "172.28.0.1"),
            interfaz("TAP-ProtonVPN", "10.5.0.2"),
            interfaz("Wi-Fi", "192.168.1.30", activa = false),
            interfaz("Ethernet", "192.168.1.20"),
        )
        assertEquals("Ethernet", elegirInterfaz(todas, InetAddress.getByName("192.168.1.20"))?.nombre)
        assertNull(elegirInterfaz(todas, InetAddress.getByName("192.168.1.30")), "apagada")
        assertNull(elegirInterfaz(todas, InetAddress.getByName("127.0.0.1")), "la local no es una red")
        assertNull(elegirInterfaz(todas, null), "sin salida no se elige una al azar")
    }
}
