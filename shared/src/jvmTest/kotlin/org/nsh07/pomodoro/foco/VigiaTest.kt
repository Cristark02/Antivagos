package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.foco.EventoApp.Tipo.DEJA
import org.nsh07.pomodoro.foco.EventoApp.Tipo.OCULTA
import org.nsh07.pomodoro.foco.EventoApp.Tipo.USA
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TIKTOK = "tiktok"
private const val CHAT = "chat"
private const val INICIO = "inicio"

/** Qué hay delante según los avisos de uso de Android, y cuándo taparlo. */
class VigiaTest {
    private val vigia = Vigia(inicio = setOf(INICIO))
    private var hora = 1_000L
    private val nuevos = mutableListOf<EventoApp>()

    private fun pasa(app: String, tipo: EventoApp.Tipo, actividad: String = "Main") {
        hora += 10
        nuevos += EventoApp(app, actividad, tipo, hora)
    }

    /** Una vuelta, medio segundo después. Devuelve si hay que llevar al inicio. */
    private fun mirar(bloquear: Set<String>? = setOf(TIKTOK), pantalla: Boolean = true): Boolean {
        hora += 500
        return vigia.mirar(nuevos.toList(), bloquear, pantalla, hora).also { nuevos.clear() }
    }

    @Test
    fun `app ya abierta al empezar el foco`() {
        pasa(TIKTOK, USA)
        assertFalse(mirar(bloquear = null))
        assertFalse(vigia.tapada)
        assertTrue(mirar()) // sin ningún aviso nuevo
        assertTrue(vigia.tapada)
    }

    @Test
    fun `tapa, lleva al inicio y sigue tapando hasta que se pulsa el boton`() {
        pasa(TIKTOK, USA)
        assertTrue(mirar())
        pasa(TIKTOK, DEJA); pasa(INICIO, USA); pasa(TIKTOK, OCULTA)
        assertFalse(mirar())
        assertTrue(vigia.tapada)
        vigia.destapar()
        assertFalse(mirar())
        assertFalse(vigia.tapada)
    }

    @Test
    fun `volver desde recientes la tapa otra vez`() {
        pasa(TIKTOK, USA); mirar()
        pasa(TIKTOK, DEJA); pasa(INICIO, USA); pasa(TIKTOK, OCULTA); mirar()
        vigia.destapar()
        pasa(INICIO, DEJA); pasa(TIKTOK, USA)
        assertTrue(mirar())
        assertTrue(vigia.tapada)
    }

    @Test
    fun `asomarse a recientes y volver sin soltar no la libra`() {
        // Con gestos, el inicio aparece sin que la app llegue a pararse
        pasa(TIKTOK, USA); mirar(bloquear = null)
        pasa(INICIO, USA)
        assertFalse(mirar())
        pasa(INICIO, DEJA)
        assertTrue(mirar())
    }

    @Test
    fun `dos apps visibles a la vez`() {
        pasa(TIKTOK, USA); pasa(CHAT, USA)
        assertTrue(mirar())
        // La de al lado cambia de pantalla y TikTok sigue visible
        pasa(CHAT, DEJA); pasa(CHAT, USA, "Otra")
        mirar()
        assertTrue(vigia.tapada)
    }

    @Test
    fun `si no se va, insiste, pero no en cada vuelta`() {
        pasa(TIKTOK, USA)
        assertEquals(listOf(true, false, true, false), List(4) { mirar() })
    }

    @Test
    fun `una llamada u otra app quitan la pantalla de Foco`() {
        pasa(TIKTOK, USA); mirar()
        pasa(TIKTOK, DEJA); pasa(INICIO, USA); mirar()
        pasa(INICIO, DEJA); pasa("telefono", USA)
        assertFalse(mirar())
        assertFalse(vigia.tapada)
    }

    @Test
    fun `con la pantalla apagada no tapa, y al encenderla si`() {
        pasa(TIKTOK, USA)
        assertFalse(mirar(pantalla = false))
        assertFalse(vigia.tapada)
        assertTrue(mirar())
    }

    @Test
    fun `al acabar el foco se quita`() {
        pasa(TIKTOK, USA); mirar()
        assertFalse(mirar(bloquear = null))
        assertFalse(vigia.tapada)
    }

    @Test
    fun `cambiar de pantalla dentro de la app no la da por cerrada`() {
        pasa(TIKTOK, USA)
        pasa(TIKTOK, DEJA); pasa(TIKTOK, USA); pasa(TIKTOK, OCULTA) // otra igual, y se oculta la vieja
        assertTrue(mirar())
    }

    @Test
    fun `una app que se cierra de golpe no deja el movil tapado`() {
        pasa(TIKTOK, USA)
        pasa(TIKTOK, OCULTA)
        pasa(CHAT, USA)
        assertFalse(mirar())
        // Y si Android no avisa de nada, estar un rato en el inicio lo aclara
        pasa(TIKTOK, USA); pasa(INICIO, USA)
        repeat(25) { mirar() }
        pasa(INICIO, DEJA); pasa(CHAT, USA)
        assertFalse(mirar())
    }

    @Test
    fun `una pausa antigua no se come el aviso de que se ha cerrado`() {
        // Visto en el Pixel: bloquear y desbloquear pausa la app sin ocultarla, y al final solo se oculta
        repeat(3) { pasa(TIKTOK, USA); pasa(TIKTOK, DEJA) }
        pasa(TIKTOK, USA)
        pasa(INICIO, USA); pasa(TIKTOK, OCULTA)
        pasa(INICIO, DEJA); pasa("foco", USA)
        assertFalse(mirar())
        assertFalse(vigia.tapada)
    }

    @Test
    fun `si al final no hay ninguna elegida delante, se quita sola`() {
        // El aviso de que TikTok se ha ocultado llega una vuelta más tarde que el de la otra app
        pasa(TIKTOK, USA); pasa("foco", USA)
        mirar()
        assertTrue(vigia.tapada)
        pasa(TIKTOK, OCULTA)
        assertFalse(mirar())
        assertFalse(vigia.tapada)
    }

    @Test
    fun `los avisos repetidos no cuentan dos veces y ninguno se pierde`() {
        val lector = LectorDeEventos()
        val a = EventoApp(TIKTOK, "Main", USA, 5_000)
        val b = EventoApp(CHAT, "Main", USA, 5_000)
        assertEquals(6_000 - 24 * 60 * MINUTO, lector.desde(6_000)) // la primera vez, el último día
        assertEquals(listOf(a), lector.nuevos(listOf(a)))
        assertEquals(5_000, lector.desde(6_500))
        // Otro del mismo milisegundo que llega más tarde
        assertEquals(listOf(b), lector.nuevos(listOf(a, b)))
        assertEquals(emptyList(), lector.nuevos(listOf(a, b)))
        // Si el reloj va hacia atrás, vuelve a empezar
        assertEquals(1_000 - 24 * 60 * MINUTO, lector.desde(1_000))
    }
}
