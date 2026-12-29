package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.awt.Rectangle
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El relojito sobre la barra de tareas: dónde cabe, cuándo se ve y cuándo no existe. */
class RelojitoTest {
    private val carpeta = Files.createTempDirectory("antivagos").toFile()
    private val fichero = File(carpeta, "foco.properties")
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @AfterTest
    fun parar() {
        runBlocking { ambito.coroutineContext.job.cancelAndJoin() }
        carpeta.deleteRecursively()
    }

    // --- Dónde cabe ---

    /** Una pantalla con la barra abajo y, en ella, Inicio, los iconos y la bandeja. */
    private fun barra(
        nombre: String = "A", x: Int = 0, y: Int = 0, ancho: Int = 1920, alto: Int = 1080, escala: Float = 1f,
        grosor: Int = 48, iconos: IntRange = 50..400, bandeja: Int? = 225, centrada: Boolean = false,
        once: Boolean = true, widgets: Boolean = false, tapada: Boolean = false, asoma: Int? = null,
    ): Barra {
        fun p(n: Int) = (n * escala).toInt()
        val arriba = y + alto - (asoma ?: p(grosor))
        val caja = Rectangle(x, arriba, ancho, p(grosor))
        fun trozo(desde: Int, hasta: Int) = Rectangle(x + p(desde), arriba, p(hasta - desde), p(grosor))
        return Barra(
            nombre, Rectangle(x, y, ancho, alto), caja, escala,
            huecosDe(
                caja, escala, trozo(iconos.first - 50, iconos.first), trozo(iconos.first, iconos.last),
                bandeja?.let { Rectangle(x + ancho - p(it), arriba, p(it), p(grosor)) }, once, centrada, widgets
            ), tapada
        )
    }

    private fun Barra.cabe(r: Rectangle) = caja.contains(r) && huecos.any { r.x >= it.desde && r.x + r.width <= it.hasta }

    @Test
    fun `de serie va junto a la bandeja, sin tapar el reloj ni los iconos`() {
        for (escala in listOf(1f, 1.25f, 1.5f, 2f)) for (grosor in listOf(32, 48)) for (centrada in listOf(false, true)) {
            val b = barra(escala = escala, grosor = grosor, centrada = centrada, iconos = if (centrada) 450..600 else 50..400)
            val r = assertNotNull(dondeVa(listOf(b), null), "$escala $grosor")
            assertTrue(b.cabe(r), "$escala $grosor: $r en ${b.huecos}")
            val fin = b.huecos.last().hasta
            assertTrue(fin - (r.x + r.width) <= 10 * escala, "junto a la bandeja: $r, $fin")
            assertTrue(r.height >= 26 * escala, "se lee")
        }
    }

    @Test
    fun `lo guardado vale aunque cambien las pantallas o el escalado`() {
        val barras = listOf(
            barra(), barra(escala = 1.5f), barra(ancho = 3840, alto = 2160, escala = 2f), barra(ancho = 1024, alto = 768),
            barra(x = -1920, y = -178), barra(nombre = "B", x = 1920, bandeja = null), barra(iconos = 450..700, centrada = true),
        )
        for (parte in listOf(0f, 0.1f, 0.33f, 0.5f, 0.77f, 1f)) for (b in barras) {
            val r = assertNotNull(dondeVa(listOf(b), Sitio("A", parte)), "$parte en $b")
            assertTrue(b.cabe(r), "$parte: $r en ${b.huecos}")
        }
    }

    @Test
    fun `va en su pantalla, y si ya no esta, en la principal`() {
        val a = barra("A")
        val b = barra("B", x = 1920, y = -178, bandeja = null)
        assertTrue(b.cabe(dondeVa(listOf(a, b), Sitio("B", 0.5f))!!))
        assertTrue(a.cabe(dondeVa(listOf(a), Sitio("B", 0.5f))!!))
        assertTrue(a.cabe(dondeVa(listOf(a, b), null)!!))
        // Tapada no es lo mismo que ausente: no salta a la otra
        assertNull(dondeVa(listOf(a, b.copy(tapada = true)), Sitio("B", 0.5f)))
    }

    @Test
    fun `no sale con la barra oculta, tapada, llena o de lado`() {
        assertNull(dondeVa(emptyList(), null))
        assertNull(dondeVa(listOf(barra(tapada = true)), null))
        assertNull(dondeVa(listOf(barra(asoma = 2)), null), "se oculta sola")
        assertNull(dondeVa(listOf(barra(asoma = 30)), null), "a medio salir")
        assertNull(dondeVa(listOf(barra(iconos = 50..1690)), null), "sin sitio")
        val lado = Rectangle(0, 0, 62, 1080)
        assertNull(dondeVa(listOf(Barra("A", Rectangle(0, 0, 1920, 1080), lado, 1f, listOf(Hueco(0, 62)))), null))
    }

    @Test
    fun `deja libres los widgets, y en Windows 10 el final de la barra`() {
        val centrada = barra(iconos = 800..1100, centrada = true, widgets = true)
        assertTrue(centrada.huecos.first().desde >= 150, "a la izquierda")
        val izquierda = barra(widgets = true)
        assertTrue(izquierda.huecos.last().hasta <= 1920 - 225 - 150, "junto a la bandeja")
        val diez = barra(iconos = 50..1695, once = false, grosor = 40)
        assertTrue(diez.cabe(assertNotNull(dondeVa(listOf(diez), null))))
    }

    @Test
    fun `se arrastra con el raton, tambien a otra pantalla, y se queda ahi`() {
        val a = barra("A")
        val b = barra("B", x = 1920, y = -178, escala = 1.5f, bandeja = null)
        for ((x, y) in listOf(900 to 1060, 0 to 0, 1919 to 1070, 2500 to 890, 3839 to 500, 9999 to 9999)) {
            val (sitio, r) = assertNotNull(alArrastrar(listOf(a, b), x, y, 20))
            val barra = if (sitio.pantalla == "A") a else b
            assertTrue(barra.cabe(r), "$x,$y: $r")
            val luego = dondeVa(listOf(a, b), sitio)!!
            assertTrue(kotlin.math.abs(r.x - luego.x) <= 1 && r.size == luego.size, "$r, $luego")
        }
        assertEquals(880, alArrastrar(listOf(a, b), 900, 1060, 20)!!.second.x)
        assertEquals("B", alArrastrar(listOf(a, b), 2500, 890, 20)!!.first.pantalla)
        assertNull(alArrastrar(listOf(a.copy(tapada = true)), 900, 1060, 20))
    }

    // --- Cuándo existe ---

    private class Falsa : Ventanita {
        @Volatile var donde: Rectangle? = null
        @Volatile var cerrada = false
        override fun poner(donde: Rectangle) { this.donde = donde }
        override fun esconder() { donde = null }
        override fun cerrar() { cerrada = true }
    }

    private val ventanas = java.util.concurrent.CopyOnWriteArrayList<Falsa>()
    private val miradas = AtomicInteger()
    @Volatile private var barras = listOf(barra())

    private fun relojito() = Relojito(
        AlmacenEscritorio(fichero), { miradas.incrementAndGet(); barras }, { Falsa().also(ventanas::add) }
    )

    private suspend fun hasta(que: String, listo: () -> Boolean) {
        repeat(400) { if (listo()) return; delay(5) }
        throw AssertionError("no llega: $que")
    }

    @Test
    fun `apagado, que es como viene, no crea ninguna ventana ni mira la barra`() = runBlocking {
        val r = relojito()
        assertFalse(r.puesto.value)
        ambito.launch { r.servir(5) }
        delay(200)
        assertEquals(0, ventanas.size)
        assertEquals(0, miradas.get())
    }

    @Test
    fun `se enciende y se apaga al momento, y se recuerda`() = runBlocking {
        val r = relojito()
        ambito.launch { r.servir(5) }
        r.poner(true)
        hasta("sale") { ventanas.singleOrNull()?.donde != null }
        assertTrue(relojito().puesto.value)
        r.poner(false)
        hasta("se cierra") { ventanas.single().cerrada }
        val antes = miradas.get()
        delay(100)
        assertEquals(antes, miradas.get())
        assertFalse(relojito().puesto.value)
    }

    @Test
    fun `se esconde y vuelve con la barra, tambien si el Explorador se reinicia`() = runBlocking {
        val r = relojito()
        r.poner(true)
        ambito.launch { r.servir(5) }
        hasta("sale") { ventanas.singleOrNull()?.donde != null }
        for (sinBarra in listOf(listOf(barra(tapada = true)), listOf(barra(asoma = 2)), emptyList())) {
            barras = sinBarra
            hasta("se esconde") { ventanas.single().donde == null }
            barras = listOf(barra(escala = 1.5f))
            hasta("vuelve") { ventanas.single().donde?.let { barras[0].cabe(it) } == true }
        }
        assertEquals(1, ventanas.size)
    }

    @Test
    fun `recuerda donde se ha dejado`() = runBlocking {
        val r = relojito()
        r.poner(true)
        ambito.launch { r.servir(5) }
        hasta("sale") { ventanas.singleOrNull()?.donde != null }
        r.arrastrar(920, 1060, 20)
        assertEquals(900, ventanas.single().donde?.x)
        delay(50)
        assertEquals(900, ventanas.single().donde?.x, "mientras se arrastra, nadie lo mueve")
        assertNull(AlmacenEscritorio(fichero).sitioRelojito, "aún no")
        r.soltar()
        val otro = relojito()
        ambito.launch { otro.servir(5) }
        hasta("sale en su sitio") { ventanas.getOrNull(1)?.donde?.x in 899..901 }
    }

    @Test
    fun `lo guardado roto es como si no estuviera`() {
        for (malo in listOf(null, "", "|", "0.5", "x|A", "NaN|A", "0.5|")) assertNull(Sitio.leer(malo), "$malo")
        assertEquals(Sitio("A", 1f), Sitio.leer("7|A"))
        assertEquals(Sitio("A", 0f), Sitio.leer("-7|A"))
        val s = Sitio("\\\\.\\DISPLAY2", 0.25f)
        AlmacenEscritorio(fichero).sitioRelojito = s
        assertEquals(s, AlmacenEscritorio(fichero).sitioRelojito)
    }
}
