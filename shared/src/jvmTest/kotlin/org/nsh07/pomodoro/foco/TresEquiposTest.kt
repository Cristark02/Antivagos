package org.nsh07.pomodoro.foco

import kotlin.test.Test
import kotlin.test.assertEquals

/** El móvil, el Linux y el Windows con el mismo código. */
class TresEquiposTest {
    private val w = Mundo()
    private val movil = w.equipo("movil-1")
    private val linux = w.equipo("pc-aaaaaaaa", desfase = 60 * MINUTO)

    @Test
    fun `los tres siguen cada cambio sin eco`() {
        val windows = w.equipo("pc-bbbbbbbb", desfase = 5 * MINUTO)
        val todos = listOf(movil, linux, windows)
        var rev = 0L
        for (autor in todos) for (e in listOf(
            foco(Status.RUNNING, 0), foco(Status.PAUSED, MINUTO), foco(Status.RUNNING, MINUTO), PARADO
        )) {
            val antes = todos.associateWith { w.enviados(it, Mensaje.STATE) }
            autor.nodo.cambio(e)
            rev++
            w.pasa(3 * SEGUNDO)
            for (t in todos) {
                assertEquals(rev, t.nodo.rev())
                assertEquals(e.status, t.nodo.estado().status)
                if (t !== autor) assertEquals(antes[t], w.enviados(t, Mensaje.STATE), "eco")
            }
        }
        for (t in todos) assertEquals(8, t.cambios.size)
    }

    @Test
    fun `al entrar Windows aprende el estado y no cambia el de los demas`() {
        movil.nodo.cambio(foco(Status.RUNNING, 10 * MINUTO))
        w.pasa(12 * SEGUNDO)
        val cambios = movil.cambios.size to linux.cambios.size
        val windows = w.equipo("pc-ffffffff")
        windows.nodo.local(PARADO)
        windows.nodo.hola()
        w.pasa(SEGUNDO)
        val ahora = foco(Status.RUNNING, 10 * MINUTO + 13 * SEGUNDO)
        for (t in listOf(movil, linux, windows)) {
            assertEquals(1, t.nodo.rev())
            w.igual(ahora, t)
        }
        assertEquals(cambios, movil.cambios.size to linux.cambios.size)
        assertEquals(1, windows.cambios.size)
    }
}
