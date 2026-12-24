package org.nsh07.pomodoro.foco

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MensajeTest {
    @Test
    fun `los casos comunes dan lo mismo que en Go`() {
        val raiz = Json.parseToJsonElement(File("../foco/vectors/messages.json").readText()).jsonObject
        val clave = raiz.getValue("key").jsonPrimitive.content
        val casos = raiz.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(casos.size >= 15, "solo ${casos.size} casos")

        for (caso in casos) {
            val nombre = caso.getValue("name").jsonPrimitive.content
            val m = Mensaje.abrir(
                caso.getValue("message").jsonPrimitive.content.encodeToByteArray(), clave
            )
            assertEquals(caso.getValue("valid").jsonPrimitive.boolean, m != null, nombre)
            if (m != null) {
                assertEquals(caso.getValue("canonical").jsonPrimitive.content, m.canonico(), nombre)
            }
        }
    }

    /** Lo que se envía es, byte a byte, lo mismo que envía Go. */
    @Test
    fun `firmar escribe el mismo JSON que Go`() {
        val raiz = Json.parseToJsonElement(File("../foco/vectors/messages.json").readText()).jsonObject
        val clave = raiz.getValue("key").jsonPrimitive.content
        val textos = raiz.getValue("cases").jsonArray.associate {
            it.jsonObject.getValue("name").jsonPrimitive.content to
                    it.jsonObject.getValue("message").jsonPrimitive.content
        }
        for (nombre in listOf("state corriendo", "state parado con elapsed 0", "hello", "ack")) {
            val texto = textos.getValue(nombre)
            val m = Mensaje.abrir(texto.encodeToByteArray(), clave)!!
            assertEquals(texto, m.firmar(clave).decodeToString(), nombre)
        }
    }

    @Test
    fun `con otra clave no se abre`() {
        val datos = Mensaje(type = "hello", device = "android-1").firmar("clave")
        assertEquals("android-1", Mensaje.abrir(datos, "clave")?.device)
        assertNull(Mensaje.abrir(datos, "otra"))
    }

    @Test
    fun `basura de la red no lanza excepciones`() {
        for (texto in listOf(
            "null", "\"x\"", "{\"type\":null}", "{\"type\":{}}", "{\"type\":\"hello\",\"device\":[1]}",
            "{\"rev\":99999999999999999999}", "[".repeat(1024), "[".repeat(60_000), "{\"a\":".repeat(10_000)
        )) assertNull(Mensaje.abrir(texto.encodeToByteArray(), "clave"), texto.take(40))
        assertNull(Mensaje.abrir(byteArrayOf(-1, -2, 0, 7), "clave"))
    }
}
