package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CODIGO = "ABCD-EFGH-IJKL-2345"

private class AlmacenFalso(
    override var codigo: String? = null,
    override var rev: Long = 0,
    override var avisosExplicados: Boolean = false,
) : Almacen {
    override val id = "movil-1"
}

class ControlTest {
    private val banco = BancoDeTemporizador()
    private val almacen = AlmacenFalso()
    private val concedidos = mutableSetOf<Permiso>()
    private val escuchar = CopyOnWriteArrayList<Boolean>()
    private val redes = CopyOnWriteArrayList<RedFalsa>()
    private val aplicados = CopyOnWriteArrayList<Estado>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val control: Control by lazy {
        Control(
            timer = banco.timer,
            almacen = almacen,
            concedido = { it in concedidos },
            abrir = { RedFalsa().also { redes += it } },
            escuchar = { escuchar += it },
            alAplicar = { aplicados += banco.timer.syncState() },
            ahora = { System.nanoTime() / 1_000_000 },
            ambito = ambito,
        )
    }

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    private fun estados(red: RedFalsa) = red.enviados.map { Mensaje.abrir(it, CODIGO)!! }
        .filter { it.type == Mensaje.STATE }

    /** El servicio atendiendo la red mientras dura [cuerpo]. */
    private fun conServicio(cuerpo: suspend () -> Unit) = runBlocking {
        val servicio = launch(Dispatchers.Default) { control.servirRed() }
        try {
            cuerpo()
        } finally {
            servicio.cancelAndJoin()
        }
    }

    @Test
    fun `con todos los permisos denegados el temporizador funciona entero`() {
        control.arrancar()
        assertNull(control.emparejar(CODIGO))
        control.rechazar()
        control.alEmpezarPomodoro()
        control.rechazar()

        conServicio {
            hasta("sin permiso") { control.conexion.value == Conexion.SIN_PERMISO }

            banco.pulsar()
            banco.reloj += 10 * MINUTO
            banco.pulsar()
            assertEquals(Status.PAUSED, banco.timer.syncState().status)
            banco.pulsar()
            banco.saltar()
            banco.reloj += 5 * MINUTO
            assertTrue(banco.acabar())
            banco.timer.resetTimer {}
            assertEquals(PARADO, banco.timer.syncState())
        }

        assertEquals(10 * MINUTO, banco.estadisticas.focusTime)
        assertEquals(5 * MINUTO, banco.estadisticas.breakTime)
        assertEquals(emptyList(), escuchar.toList())
        assertEquals(0, redes.size)
    }

    @Test
    fun `abrir la app no pide ningun permiso`() {
        control.arrancar()
        control.alAbrir()
        assertNull(control.pantalla.value)
        assertNull(control.aceptar())
        assertEquals(emptyList(), escuchar.toList())

        almacen.codigo = CODIGO // ya emparejado, con el permiso retirado después
        control.arrancar()
        control.alAbrir()
        assertNull(control.pantalla.value)

        concedidos += Permiso.RED_LOCAL
        control.alAbrir()
        assertNull(control.pantalla.value)
        assertEquals(listOf(true), escuchar.toList())
    }

    @Test
    fun `un codigo mal escrito se explica y no cambia nada`() {
        control.arrancar()
        assertNotNull(control.emparejar("ABCD"))
        assertNull(almacen.codigo)
        assertNull(control.codigo.value)
        assertNull(control.pantalla.value)
        assertEquals(emptyList(), escuchar.toList())
    }

    @Test
    fun `al emparejar sale la explicacion antes de pedir la red local`() {
        control.arrancar()
        assertNull(control.emparejar("abcdefghijkl2345"))
        assertEquals(CODIGO, almacen.codigo)
        assertEquals(Permiso.RED_LOCAL, control.pantalla.value)
        assertEquals(emptyList(), escuchar.toList())

        assertEquals(Permiso.RED_LOCAL, control.aceptar())
        assertNull(control.pantalla.value)
        concedidos += Permiso.RED_LOCAL
        control.respuesta(Permiso.RED_LOCAL, true)
        assertEquals(listOf(true), escuchar.toList())

        control.desemparejar()
        assertNull(almacen.codigo)
        assertEquals(listOf(true, false), escuchar.toList())
    }

    @Test
    fun `los avisos se explican una sola vez, y luego desde Ajustes`() {
        control.alEmpezarPomodoro()
        assertEquals(Permiso.AVISOS, control.pantalla.value)
        control.rechazar()
        control.alEmpezarPomodoro()
        assertNull(control.pantalla.value)

        control.pedir(Permiso.AVISOS)
        assertEquals(Permiso.AVISOS, control.pantalla.value)
    }

    @Test
    fun `con los avisos ya concedidos no hay pantalla`() {
        concedidos += Permiso.AVISOS
        control.alEmpezarPomodoro()
        assertNull(control.pantalla.value)
    }

    @Test
    fun `los cambios del temporizador salen a la red y los ajenos se aplican`() {
        almacen.codigo = CODIGO
        almacen.rev = 4
        concedidos += Permiso.RED_LOCAL
        control.arrancar()
        conServicio {
            hasta("hello") { redes.firstOrNull()?.enviados?.isNotEmpty() == true }
            val red = redes.single()

            banco.pulsar()
            // El envío y los dos reenvíos, que necesitan que alguien dé los tick
            hasta("tres envíos") { estados(red).count { it.rev == 5L } >= 3 }
            assertEquals(5, almacen.rev)
            assertEquals(false, control.pcVisto())

            val remoto = descanso(Status.RUNNING, MINUTO)
            red.llega(
                Mensaje(
                    Mensaje.STATE, 9, "pc-1", "short_break", "running",
                    remoto.elapsed, remoto.duration
                ).firmar(CODIGO)
            )
            hasta("aplicado") { aplicados.isNotEmpty() }
            // Con lo que haya tardado en aplicarse
            val aplicado = aplicados.single()
            assertEquals(remoto.copy(elapsed = aplicado.elapsed), aplicado)
            assertTrue(aplicado.elapsed - remoto.elapsed in 0..2 * SEGUNDO)
            assertEquals(9, almacen.rev)
            assertEquals(true, control.pcVisto())

            val saludos = red.enviados.size
            control.pantallaEncendida()
            hasta("hello al encender") { red.enviados.size > saludos }
        }
    }

    @Test
    fun `al emparejar con otro codigo se firma con el nuevo`() {
        concedidos += Permiso.RED_LOCAL
        almacen.codigo = "AAAA-AAAA-AAAA-AAAA"
        control.arrancar()
        assertNull(control.emparejar(CODIGO))
        conServicio {
            hasta("hello") { redes.firstOrNull()?.enviados?.isNotEmpty() == true }
            banco.pulsar()
            hasta("firmado con el nuevo") {
                redes.single().enviados.any { Mensaje.abrir(it, CODIGO)?.type == Mensaje.STATE }
            }
        }
    }

    @Test
    fun `las explicaciones dicen lo mismo que permisos md`() {
        val filas = File("../foco/docs/permisos.md").readLines()
        Permiso.entries.forEach { p ->
            val fila = filas.single { "| ${p.titulo} |" in it }
            assertTrue("| ${p.texto} |" in fila, p.name)
            assertTrue("| ${p.siNo} |" in fila, p.name)
        }
    }
}
