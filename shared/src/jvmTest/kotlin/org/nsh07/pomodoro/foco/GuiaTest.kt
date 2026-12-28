package org.nsh07.pomodoro.foco

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La guía rápida: igual que la del ordenador, y quieta si se reducen las animaciones. */
class GuiaTest {
    private val comun = Json.parseToJsonElement(File("../foco/vectors/guia.json").readText()).jsonObject
    private fun JsonElement.dato(clave: String) = jsonObject.getValue(clave).jsonPrimitive.content

    /** Una pantalla que da un fotograma cada 16 ms sin esperar de verdad. */
    private class Pantalla : MonotonicFrameClock {
        var fotogramas = 0
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            yield()
            return onFrame(++fotogramas * 16_000_000L)
        }
    }

    @Test
    fun `los textos son los del ordenador`() {
        val nodos = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/commonMain/composeResources/values-es/foco.xml"))
            .getElementsByTagName("string")
        val textos = (0 until nodos.length).map { nodos.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent }
        val pantallas = comun.getValue("pantallas").jsonArray
        assertEquals(5, pantallas.size)
        val deLaApp = Paso.entries.flatMap { p -> listOf(false, true).map { textosDe(p, it) } }.toSet()
        assertEquals(5, deLaApp.size)
        assertEquals(
            pantallas.map { it.dato("titulo") to it.dato("texto") }.toSet(),
            deLaApp.map { textos[it.titulo.key] to textos[it.texto.key] }.toSet()
        )
    }

    @Test
    fun `emparejado y sin emparejar dicen lo suyo`() {
        assertEquals("foco_paso_emparejar", textosDe(Paso.EMPAREJAR, false).titulo.key)
        assertEquals("foco_paso_emparejado", textosDe(Paso.EMPAREJAR, true).titulo.key)
        for (paso in Paso.entries - Paso.EMPAREJAR)
            assertEquals(textosDe(paso, false), textosDe(paso, true))
    }

    @Test
    fun `los dibujos son los del ordenador`() {
        val fotogramas = comun.getValue("fotogramas").jsonArray
        assertTrue(fotogramas.size >= 12)
        for (f in fotogramas) {
            val t = f.dato("t").toFloat()
            val hay = escena(Paso.valueOf(f.dato("id").uppercase()), t)
            val quiero = f.jsonObject.getValue("trazos").jsonArray.map { it.jsonArray }
            val donde = f.dato("id") + " " + t
            assertEquals(quiero.size, hay.size, donde)
            hay.zip(quiero).forEach { (h, q) ->
                assertEquals(q[0].jsonPrimitive.content to q[5].jsonPrimitive.content,
                    h.tipo.name.lowercase() to h.color.name.lowercase(), donde)
                listOf(h.a, h.b, h.c, h.d).forEachIndexed { i, n ->
                    assertEquals(q[i + 1].jsonPrimitive.float, n, 0.01f, donde)
                }
                assertEquals(q[6].jsonPrimitive.float, h.alfa, 0.01f, donde)
            }
        }
    }

    @Test
    fun `con animaciones reducidas sale la imagen final sin pedir un fotograma`() = runBlocking {
        val pantalla = Pantalla()
        val visto = mutableListOf<Float>()
        withContext(pantalla) { animarGuia(animado = false) { visto += it } }
        assertEquals(listOf(1f), visto)
        assertEquals(0, pantalla.fotogramas)
    }

    @Test
    fun `se anima una vez, y se detiene al salir`() = runBlocking {
        val pantalla = Pantalla()
        val visto = mutableListOf<Float>()
        withContext(pantalla) { animarGuia(animado = true) { visto += it } }
        assertEquals(0f, visto.first())
        assertEquals(1f, visto.last())
        assertEquals(visto.sorted(), visto)
        assertTrue(pantalla.fotogramas > 100)

        val otra = Pantalla()
        val trabajo = launch(otra) { animarGuia(animado = true) {} }
        while (otra.fotogramas < 10) yield()
        trabajo.cancel(CancellationException())
        trabajo.join()
        val alSalir = otra.fotogramas
        repeat(50) { yield() }
        assertEquals(alSalir, otra.fotogramas)
    }
}
