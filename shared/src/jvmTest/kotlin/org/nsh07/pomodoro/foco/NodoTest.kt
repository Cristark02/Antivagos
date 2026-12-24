package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.foco.Status.PAUSED
import org.nsh07.pomodoro.foco.Status.RUNNING
import org.nsh07.pomodoro.foco.Status.STOPPED
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Los mismos casos que foco/pc/sincro/nodo_test.go y restaurar_test.go. */
class NodoTest {
    private val w = Mundo()

    @Test
    fun `gana el rev mayor y empata el device`() {
        val n = w.equipo("n")
        n.nodo.recibir(mensajeDe(5, "b", foco(RUNNING, 0)))
        for ((nombre, datos, quiero) in listOf(
            Triple("repetido", mensajeDe(5, "b", foco(RUNNING, 0)), RUNNING),
            Triple("rev antiguo", mensajeDe(4, "z", foco(PAUSED, 0)), RUNNING),
            Triple("mismo rev, device menor", mensajeDe(5, "a", foco(PAUSED, 0)), RUNNING),
            Triple("mismo rev, device mayor", mensajeDe(5, "c", foco(PAUSED, 0)), PAUSED),
            Triple("rev mayor, device menor", mensajeDe(6, "a", foco(STOPPED, 0)), STOPPED),
            Triple("MAC incorrecto", """{"type":"state","rev":9,"mac":"00"}""".encodeToByteArray(), STOPPED),
        )) {
            n.nodo.recibir(datos)
            assertEquals(quiero, n.nodo.estado().status, nombre)
        }
        assertEquals(3, n.cambios.size)
    }

    /** Go ordena los textos por sus bytes UTF-8; Kotlin, por unidades UTF-16. */
    @Test
    fun `el empate ordena los device igual que Go`() {
        val n = w.equipo("n")
        n.nodo.recibir(mensajeDe(5, "\uFF21", foco(RUNNING, 0)))
        n.nodo.recibir(mensajeDe(5, "\uD83C\uDF45", foco(PAUSED, 0)))
        assertEquals(PAUSED, n.nodo.estado().status)
    }

    @Test
    fun `cambios simultaneos convergen`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 0))
        b.nodo.cambio(descanso(PAUSED, 0))
        w.pasa(SEGUNDO)
        w.igual(descanso(PAUSED, 0), a)
        w.igual(descanso(PAUSED, 0), b)
    }

    @Test
    fun `un cambio llega con el mismo tiempo aunque el reloj no coincida`() {
        val a = w.equipo("a")
        val b = w.equipo("b", desfase = 60 * MINUTO)
        a.nodo.cambio(foco(RUNNING, 10 * MINUTO))
        w.pasa(3 * SEGUNDO)
        w.igual(foco(RUNNING, 10 * MINUTO + 3 * SEGUNDO), a)
        w.igual(a.nodo.estado(), b)
        assertEquals(3, w.enviados(a, Mensaje.STATE))
    }

    @Test
    fun `mientras corre repite cada 5 s solo el autor`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 0))
        w.pasa(11 * SEGUNDO)
        assertEquals(5, w.enviados(a, Mensaje.STATE), "3 envíos y 2 repeticiones")
        assertEquals(0, w.enviados(b, Mensaje.STATE))
        a.nodo.cambio(foco(PAUSED, 11 * SEGUNDO))
        w.pasa(11 * SEGUNDO)
        assertEquals(8, w.enviados(a, Mensaje.STATE), "en pausa no se repite")
    }

    @Test
    fun `aplicar un cambio remoto no provoca otro envio`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        // La app de b vuelve a contar lo que se le manda aplicar
        b.alCambiar = { b.nodo.cambio(it.copy(elapsed = it.elapsed + 300)) }
        a.nodo.cambio(foco(RUNNING, 0))
        w.pasa(SEGUNDO)
        assertEquals(0, w.enviados(b, Mensaje.STATE))
        assertEquals(0, w.enviados(a, Mensaje.ACK), "a confirmó su propio eco")
    }

    @Test
    fun `un cambio de fase no se envia y la repeticion corrige`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 25 * MINUTO - 6 * SEGUNDO))
        w.pasa(4500)

        // b cambia de fase 1,5 s antes que a, con una repetición (a los 5,2 s) por medio
        b.nodo.local(descanso(RUNNING, 0))
        val antes = b.cambios.size
        val repetidos = w.enviados(a, Mensaje.STATE)
        w.pasa(1500)
        a.nodo.local(descanso(RUNNING, 0))
        assertEquals(repetidos + 1, w.enviados(a, Mensaje.STATE), "hace falta una repetición aquí")
        assertEquals(antes, b.cambios.size, "se corrigió una diferencia menor de 2 s")
        assertEquals(0, w.enviados(b, Mensaje.STATE), "se envió el cambio de fase")

        // Una deriva de más de 2 s sí se corrige
        b.nodo.local(descanso(RUNNING, MINUTO))
        w.pasa(5 * SEGUNDO)
        w.igual(a.nodo.estado(), b)
    }

    @Test
    fun `el que llega tarde se pone al dia`() {
        val a = w.equipo("a")
        a.nodo.cambio(foco(PAUSED, MINUTO))
        w.pasa(MINUTO)

        val b = w.equipo("b", desfase = -500_000)
        b.nodo.local(foco(STOPPED, 0))
        b.nodo.hola()
        w.pasa(SEGUNDO)
        w.igual(foco(PAUSED, MINUTO), b)
        assertEquals(1, w.enviados(b, Mensaje.HELLO))
    }

    @Test
    fun `el autor reiniciado recupera su cambio`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 0))
        w.pasa(SEGUNDO)
        a.conectado = false

        val a2 = w.equipo("a")
        a2.nodo.hola()
        w.pasa(SEGUNDO)
        w.igual(b.nodo.estado(), a2)
        a2.nodo.cambio(foco(PAUSED, 2 * SEGUNDO))
        w.pasa(SEGUNDO)
        w.igual(foco(PAUSED, 2 * SEGUNDO), b)
    }

    @Test
    fun `sin nada que contar no responde al hello`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.local(foco(STOPPED, 0))
        b.nodo.hola()
        w.pasa(SEGUNDO)
        assertEquals(0, w.enviados(a, Mensaje.STATE))
    }

    @Test
    fun `sin ack en 2 s no hay par`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 0))
        w.pasa(3 * SEGUNDO)
        assertTrue(a.nodo.peerVisto())

        b.conectado = false
        a.nodo.cambio(foco(PAUSED, 3 * SEGUNDO))
        w.pasa(1900)
        assertTrue(a.nodo.peerVisto(), "antes de 2 s aún no se sabe")
        w.pasa(100)
        assertFalse(a.nodo.peerVisto())

        b.conectado = true
        b.nodo.hola()
        w.pasa(SEGUNDO)
        assertTrue(a.nodo.peerVisto())
    }

    @Test
    fun `tras restaurar un cambio sigue la cuenta`() {
        val pc = w.equipo("pc")
        val movil = w.equipo("movil")
        movil.nodo.restaurar(7)
        pc.nodo.restaurar(7)
        pc.nodo.cambio(foco(RUNNING, 0))
        w.pasa(SEGUNDO)
        assertEquals(8, pc.nodo.rev())
        assertEquals(8, movil.nodo.rev())
        w.igual(foco(RUNNING, SEGUNDO), movil)
    }

    @Test
    fun `tras restaurar acepta el estado del otro y no inventa uno`() {
        val pc = w.equipo("pc")
        pc.nodo.restaurar(7)
        val movil = w.equipo("movil")
        movil.nodo.hola()
        w.pasa(SEGUNDO)
        assertEquals(0, w.enviados(pc, Mensaje.STATE))

        pc.nodo.recibir(mensajeDe(6, "movil", foco(RUNNING, 0)))
        assertEquals(0, pc.cambios.size, "aplica uno antiguo")
        pc.nodo.recibir(mensajeDe(7, "movil", foco(PAUSED, 0)))
        assertEquals(listOf(foco(PAUSED, 0)), pc.cambios)
    }

    /** El PC, parado, manda modo focus y tiempos a 0: no debe contar como diferencia. */
    @Test
    fun `parado no importan ni el modo ni los tiempos`() {
        val n = w.equipo("n")
        n.nodo.recibir(mensajeDe(3, "pc", Estado(TimerMode.FOCUS, STOPPED, 0, 0)))
        n.nodo.cambio(Estado(TimerMode.LONG_BREAK, STOPPED, MINUTO, 25 * MINUTO))
        assertEquals(3, n.nodo.rev())
    }

    /** En pausa no se repite: si se pausó sin red, lo tiene que volver a enviar el saludo. */
    @Test
    fun `al volver la red llega el cambio sin confirmar`() {
        val a = w.equipo("a")
        val b = w.equipo("b")
        a.nodo.cambio(foco(RUNNING, 0))
        w.pasa(SEGUNDO)

        b.conectado = false
        a.nodo.cambio(foco(PAUSED, SEGUNDO))
        w.pasa(MINUTO)
        b.conectado = true
        a.nodo.hola()
        w.pasa(SEGUNDO)
        w.igual(foco(PAUSED, SEGUNDO), b)

        // Ya confirmado, saludar no lo repite
        val antes = w.enviados(a, Mensaje.STATE)
        a.nodo.hola()
        w.pasa(SEGUNDO)
        assertEquals(antes, w.enviados(a, Mensaje.STATE))
    }
}
