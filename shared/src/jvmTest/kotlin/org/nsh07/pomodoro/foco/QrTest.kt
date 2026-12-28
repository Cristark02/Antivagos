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
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CODIGO = "ABCD-EFGH-IJKL-2345"

private class AlmacenQr(override var codigo: String?) : Almacen {
    override val id = "movil-1"
    override var rev = 0L
    override var avisosExplicados = true
}

class QrTest {
    private val banco = BancoDeTemporizador()
    private val almacen = AlmacenQr(CODIGO)
    private val aplicados = CopyOnWriteArrayList<Estado>()
    private val escuchar = CopyOnWriteArrayList<Boolean>()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ahora = 1_000_000L

    /** Sin ningún permiso y sin nadie que atienda la red: el QR no la necesita. */
    private val control: Control by lazy {
        Control(
            timer = banco.timer,
            almacen = almacen,
            concedido = { false },
            abrir = { error("sin red") },
            escuchar = { escuchar += it },
            alAplicar = { aplicados += banco.timer.syncState() },
            ahora = { ahora },
            ambito = ambito,
        ).also { it.arrancar() }
    }

    @AfterTest
    fun parar() = runBlocking { ambito.coroutineContext.job.cancelAndJoin() }

    private fun enlace(rev: Long, e: Estado, clave: String = CODIGO) = "foco://sync?m=" +
            Base64.getUrlEncoder().withoutPadding().encodeToString(
                Mensaje(
                    Mensaje.STATE, rev, "pc-1", e.mode.name.lowercase(), e.status.name.lowercase(),
                    e.elapsed, e.duration
                ).firmar(clave)
            )

    private fun aplicar(rev: Long, e: Estado) = runBlocking {
        val antes = aplicados.size
        control.abrirEnlace(enlace(rev, e))
        assertNull(control.avisoQr.value)
        hasta("aplicado") { aplicados.size > antes }
        assertEquals(rev, almacen.rev)
    }

    /** Un enlace que no vale: se explica y nada cambia. */
    private fun sinEfecto(enlace: String, dice: String) {
        val timer = banco.timer.syncState()
        val (rev, codigo, veces) = Triple(almacen.rev, almacen.codigo, aplicados.size)
        control.abrirEnlace(enlace)
        val aviso = assertNotNull(control.avisoQr.value, enlace)
        assertTrue(dice in aviso.texto, aviso.texto)
        assertNull(aviso.codigo)
        control.aceptarQr()
        assertNull(control.avisoQr.value)
        Thread.sleep(50) // aplicar va en otro hilo
        assertEquals(timer, banco.timer.syncState())
        assertEquals(Triple(rev, codigo, veces), Triple(almacen.rev, almacen.codigo, aplicados.size))
    }

    @Test
    fun `entiende los enlaces que hace el PC`() {
        val caso = Json.parseToJsonElement(File("../foco/vectors/qr.json").readText()).jsonObject
        fun dato(nombre: String) = caso.getValue(nombre).jsonPrimitive.content

        val sync = assertIs<EnlaceFoco.Sync>(leerEnlace(dato("sync")))
        assertEquals(
            Mensaje(Mensaje.STATE, 7, "pc-a1b2c3d4", "focus", "running", 754_000, 1_500_000),
            Mensaje.abrir(sync.datos, dato("key"))
        )
        assertEquals(EnlaceFoco.Pair(dato("key")), leerEnlace(dato("pair")))
    }

    @Test
    fun `un QR del ordenador pone el temporizador igual, sin red ni permisos`() {
        val e = foco(Status.RUNNING, 10 * MINUTO)
        aplicar(5, e)
        assertEquals(e, banco.timer.syncState())
        aplicar(6, e.copy(status = Status.PAUSED))
        assertEquals(Status.PAUSED, banco.timer.syncState().status)
        // Que haya llegado un QR no es que el ordenador esté en la red
        assertEquals(false, control.pcVisto())
    }

    @Test
    fun `repetir el mismo QR no cambia nada`() {
        val e = foco(Status.RUNNING, MINUTO)
        aplicar(5, e)
        sinEfecto(enlace(5, e), "Ya estaba")
    }

    @Test
    fun `un QR ajeno o roto se explica y no hace nada`() {
        sinEfecto(enlace(9, foco(Status.RUNNING, 0), "ZZZZ-ZZZZ-ZZZZ-ZZZZ"), "no es de tu ordenador")
        for (malo in listOf(
            "foco://sync", "foco://sync?m=", "foco://sync?m=%%%", "foco://sync?m=e30", "foco://otra?m=e30",
            "https://sync?m=e30", "", "foco://sync?m=" + "A".repeat(100_000)
        )) sinEfecto(malo, "no es")
        // Bien firmado, pero no lleva un estado
        val hola = Mensaje(Mensaje.HELLO, device = "pc-1").firmar(CODIGO)
        sinEfecto("foco://sync?m=" + Base64.getUrlEncoder().encodeToString(hola), "no es")
    }

    @Test
    fun `un QR antiguo se explica y no hace nada`() {
        aplicar(5, foco(Status.RUNNING, 10 * MINUTO))
        sinEfecto(enlace(4, foco(Status.PAUSED, MINUTO)), "antiguo")
        // Del mismo cambio, pero de hace un rato: retrasaría el temporizador
        ahora += 5 * MINUTO
        sinEfecto(enlace(5, foco(Status.RUNNING, 11 * MINUTO)), "antiguo")
        // Uno recién hecho sí corrige lo que se haya desviado
        aplicar(5, foco(Status.RUNNING, 16 * MINUTO))
    }

    @Test
    fun `sin emparejar, un QR de sincronizar dice que hacer`() {
        almacen.codigo = null
        sinEfecto(enlace(5, foco(Status.RUNNING, 0)), "«Emparejar móvil»")
    }

    @Test
    fun `emparejar pide confirmacion y no cambia nada si se rechaza`() {
        for (anterior in listOf(null, "AAAA-AAAA-AAAA-AAAA")) {
            almacen.codigo = anterior
            control.abrirEnlace("foco://pair?c=$CODIGO")
            val aviso = assertNotNull(control.avisoQr.value)
            assertEquals(CODIGO, aviso.codigo)
            assertEquals(anterior != null, "dejará" in aviso.texto)
            assertEquals(anterior, almacen.codigo)

            control.cerrarQr()
            assertNull(control.avisoQr.value)
            control.aceptarQr() // ya no hay nada que aceptar
            assertEquals(anterior, almacen.codigo)
            assertNull(control.pantalla.value)
            assertEquals(emptyList(), escuchar.toList())
        }
    }

    @Test
    fun `al confirmar se empareja como si se tecleara`() {
        almacen.codigo = null
        control.abrirEnlace("foco://pair?c=$CODIGO")
        control.aceptarQr()
        assertNull(control.avisoQr.value)
        assertEquals(CODIGO, almacen.codigo)
        assertEquals(CODIGO, control.codigo.value)
        assertEquals(Permiso.RED_LOCAL, control.pantalla.value)

        sinEfecto("foco://pair?c=$CODIGO", "Ya estabas emparejado")
    }

    @Test
    fun `un codigo de emparejar que no vale se explica`() {
        almacen.codigo = null
        for (malo in listOf("foco://pair", "foco://pair?c=", "foco://pair?c=ABCD", "foco://pair?c=ABCD-EFGH-IJKL-2340"))
            sinEfecto(malo, "no es")
    }
}
