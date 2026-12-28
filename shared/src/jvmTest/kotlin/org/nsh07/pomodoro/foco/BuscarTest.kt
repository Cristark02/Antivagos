package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Emparejar: primero la red local, luego buscar el ordenador, y el QR solo si no aparece. */
class BuscarTest {
    private val casos =
        Json.parseToJsonElement(File("../foco/vectors/find.json").readText()).jsonObject
    private val busca = casos.getValue("find").jsonPrimitive.content
    private val aqui = casos.getValue("here").jsonPrimitive.content

    private val concedidos = mutableSetOf<Permiso>()
    private val redes = CopyOnWriteArrayList<RedFalsa>()
    private val escuchar = CopyOnWriteArrayList<Boolean>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var sinWifi = false

    private val almacen = object : Almacen {
        override var codigo: String? = null
        override val id = "movil-1"
        override var rev = 0L
        override var avisosExplicados = true
    }
    private val control = Control(
        timer = BancoDeTemporizador().timer,
        almacen = almacen,
        concedido = { it in concedidos },
        abrir = {
            if (sinWifi) throw IOException("No hay wifi ni cable")
            RedFalsa().also { redes += it }
        },
        escuchar = { escuchar += it },
        alAplicar = {},
        ahora = { System.nanoTime() / 1_000_000 },
        ambito = ambito,
        plazoBusqueda = 300,
    )

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    private suspend fun quedaEn(b: Busqueda) = hasta("$b") { control.busqueda.value == b }

    @Test
    fun `primero explica la red local y busca al concederla`() = runBlocking {
        control.buscar()
        assertEquals(Permiso.RED_LOCAL, control.pantalla.value)
        assertNull(control.busqueda.value)
        assertEquals(0, redes.size)

        assertEquals(Permiso.RED_LOCAL, control.aceptar())
        concedidos += Permiso.RED_LOCAL
        control.respuesta(Permiso.RED_LOCAL, true)
        assertEquals(Busqueda.BUSCANDO, control.busqueda.value)
        hasta("pregunta") { redes.firstOrNull()?.enviados?.isNotEmpty() == true }
        assertEquals(busca, redes.single().enviados.first().decodeToString())

        redes.single().llega(busca.encodeToByteArray()) // el multicast devuelve lo propio
        redes.single().llega(aqui.encodeToByteArray())
        quedaEn(Busqueda.ENCONTRADO)
        hasta("cerrada") { redes.single().cerrada }

        // Encontrarlo no empareja: falta el código
        assertNull(almacen.codigo)
        assertEquals(emptyList(), escuchar.toList())
    }

    @Test
    fun `si nadie contesta ofrece la alternativa y se puede repetir`() = runBlocking {
        concedidos += Permiso.RED_LOCAL
        control.buscar()
        assertNull(control.pantalla.value)
        quedaEn(Busqueda.NO_ENCONTRADO)
        assertTrue(redes.single().enviados.size > 1, "una sola pregunta se puede perder")
        hasta("cerrada") { redes.single().cerrada }

        control.buscar()
        hasta("otra red") { redes.size == 2 }
        redes[1].llega(aqui.encodeToByteArray())
        quedaEn(Busqueda.ENCONTRADO)
    }

    @Test
    fun `sin permiso o sin wifi queda el QR`() = runBlocking {
        control.buscar()
        control.rechazar()
        assertEquals(Busqueda.NO_ENCONTRADO, control.busqueda.value)

        control.dejarDeBuscar()
        control.buscar()
        control.aceptar()
        control.respuesta(Permiso.RED_LOCAL, false)
        assertEquals(Busqueda.NO_ENCONTRADO, control.busqueda.value)
        assertEquals(0, redes.size)

        concedidos += Permiso.RED_LOCAL
        sinWifi = true
        control.buscar()
        quedaEn(Busqueda.NO_ENCONTRADO)
    }

    @Test
    fun `cancelar cierra la red y no enseña nada despues`() = runBlocking {
        concedidos += Permiso.RED_LOCAL
        control.buscar()
        hasta("abierta") { redes.isNotEmpty() }
        control.dejarDeBuscar()
        hasta("cerrada") { redes.single().cerrada }
        assertNull(control.busqueda.value)
    }

    @Test
    fun `rechazar la red local sin estar buscando no enseña nada`() {
        control.pedir(Permiso.RED_LOCAL)
        control.rechazar()
        assertNull(control.busqueda.value)

        control.buscar()
        control.dejarDeBuscar()
        control.pedir(Permiso.AVISOS)
        control.rechazar()
        assertNull(control.busqueda.value)
    }
}
