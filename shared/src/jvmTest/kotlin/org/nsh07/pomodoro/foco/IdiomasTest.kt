package org.nsh07.pomodoro.foco

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Las pantallas de Foco, en español y en inglés. */
class IdiomasTest {
    private fun textos(carpeta: String): Map<String, String> {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/commonMain/composeResources/$carpeta/foco.xml"))
        val nodos = xml.getElementsByTagName("string")
        return (0 until nodos.length).map { nodos.item(it) as Element }
            .also { todos -> assertEquals(todos.size, todos.distinctBy { it.getAttribute("name") }.size) }
            .associate { it.getAttribute("name") to it.textContent }
    }

    private val ingles = textos("values")
    private val espanol = textos("values-es")
    private val fuentes = listOf(
        "src/commonMain/kotlin/org/nsh07/pomodoro/foco",
        "src/androidMain/kotlin/org/nsh07/pomodoro/foco",
        "../androidApp/src/main/java/org/nsh07/pomodoro/foco",
    ).flatMap { File(it).listFiles()!!.toList() }

    @Test
    fun `todos los textos estan en los dos idiomas`() {
        assertEquals(ingles.keys, espanol.keys)
        assertTrue(ingles.size > 40)
        val dato = Regex("""%\d\$[sd]""")
        for ((nombre, en) in ingles) {
            val es = espanol.getValue(nombre)
            assertTrue(en.isNotBlank() && es.isNotBlank(), nombre)
            assertTrue(en != es, "$nombre está sin traducir")
            assertEquals(
                dato.findAll(en).map { it.value }.toSet(), dato.findAll(es).map { it.value }.toSet(),
                nombre
            )
            // Android y Compose leen los mismos ficheros, y estos dos no se escapan igual
            for (texto in listOf(en, es)) assertTrue('\'' !in texto && '"' !in texto, nombre)
        }
    }

    @Test
    fun `los nombres no chocan con los de Tomato y se usan todos`() {
        val codigo = (File("src").walk() + File("../androidApp/src").walk())
            .filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (nombre in ingles.keys) {
            assertTrue(nombre.startsWith("foco_"), nombre)
            assertTrue(Regex("""string\.$nombre\b""").containsMatchIn(codigo), "$nombre no se usa")
        }
    }

    @Test
    fun `no quedan textos escritos en el codigo`() {
        val comentario = Regex("""/\*.*?\*/|(?<!:)//[^\n]*""", RegexOption.DOT_MATCHES_ALL)
        val frase = Regex(""""[^"\n]*(\p{L}{2,} \p{L}+|[áéíóúñ¿«…])[^"\n]*"""")
        val enPantalla = Regex("""(Text|setContentTitle|setContentText)\(\s*"[^"$]*\p{L}{2}""")
        for (f in fuentes) f.readText().replace(comentario, "").lines()
            // Lo que va al registro o a un error no lo ve nadie
            .filterNot { l -> listOf("Log.", "error(", "require(", "Exception(").any { it in l } }
            .forEach { l ->
                val texto = frase.find(l) ?: enPantalla.find(l)
                assertTrue(texto == null || "XXXX" in l, "${f.name}: ${l.trim()}")
            }
        val acerca = File(
            "src/commonMain/kotlin/org/nsh07/pomodoro/ui/settingsScreen/screens/AboutScreen.kt"
        ).readText()
        for (texto in listOf("Código", "Privacidad", "Créditos")) assertTrue("\"$texto" !in acerca)
    }
}
