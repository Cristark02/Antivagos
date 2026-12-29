package org.nsh07.pomodoro.foco

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.nsh07.pomodoro.service.TimerManager
import kotlin.concurrent.Volatile
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_qr_ajeno
import tomato.shared.generated.resources.foco_qr_al_dia
import tomato.shared.generated.resources.foco_qr_antiguo
import tomato.shared.generated.resources.foco_qr_confirmar
import tomato.shared.generated.resources.foco_qr_confirmar_cambio
import tomato.shared.generated.resources.foco_qr_roto
import tomato.shared.generated.resources.foco_qr_sin_emparejar
import tomato.shared.generated.resources.foco_qr_ya_emparejado

/** Lo que Foco guarda en el móvil. */
interface Almacen {
    /** El código de emparejamiento, o null si no hay ordenador emparejado */
    var codigo: String?

    /** El device de este móvil en los mensajes */
    val id: String
    var rev: Long
    var avisosExplicados: Boolean
}

/**
 * Lo que la app hace con el ordenador: emparejar, pedir permisos y atender la red. Nada de aquí es
 * necesario para que el temporizador funcione. Un permiso solo se pide tras [pantalla], y esta solo
 * sale por algo que hace el usuario.
 *
 * @param escuchar arranca o para el servicio que llama a [servirRed]
 * @param alAplicar tras cada estado remoto aplicado, ver [Sincronizador]
 * @param ahora un reloj que no se pare ni salte, en milisegundos
 */
class Control(
    private val timer: TimerManager,
    private val almacen: Almacen,
    private val concedido: (Permiso) -> Boolean,
    private val abrir: () -> Red,
    private val escuchar: (Boolean) -> Unit,
    private val alAplicar: suspend () -> Unit,
    private val ahora: () -> Long,
    private val ambito: CoroutineScope,
    private val plazoBusqueda: Long = 4_000,
) {
    private val enlace = Enlace(abrir) { concedido(Permiso.RED_LOCAL) }
    val conexion: StateFlow<Conexion> get() = enlace.conexion

    private val _codigo = MutableStateFlow(almacen.codigo)
    val codigo: StateFlow<String?> = _codigo.asStateFlow()

    private val _pantalla = MutableStateFlow<Permiso?>(null)

    /** La explicación que hay que enseñar ahora, antes de pedir ese permiso */
    val pantalla: StateFlow<Permiso?> = _pantalla.asStateFlow()

    private val _avisoQr = MutableStateFlow<AvisoQr?>(null)

    /** Lo que hay que enseñar tras abrir un QR */
    val avisoQr: StateFlow<AvisoQr?> = _avisoQr.asStateFlow()

    private val _busqueda = MutableStateFlow<Busqueda?>(null)

    /** Cómo va la búsqueda del ordenador, o null si no se está emparejando así */
    val busqueda: StateFlow<Busqueda?> = _busqueda.asStateFlow()
    private var buscando: Job? = null
    private var buscarDespues = false // falta que respondan a la red local

    @Volatile
    private var sincronizador: Sincronizador? = null
    private var trabajo: Job? = null
    private val despertar = Channel<Unit>(Channel.CONFLATED)

    /** Si tiene que haber un servicio atendiendo la red */
    val debeEscuchar: Boolean get() = almacen.codigo != null && concedido(Permiso.RED_LOCAL)

    /** Al crearse el proceso: sigue los cambios del temporizador, haya red o no. */
    fun arrancar() {
        if (trabajo == null) sincronizar()
    }

    /** Al verse la app, que es cuando Android deja arrancar el servicio. */
    fun alAbrir() {
        if (debeEscuchar) escuchar(true)
    }

    /** Para emparejar: explica y pide la red local si falta, y busca el ordenador por la wifi. */
    fun buscar() {
        dejarDeBuscar()
        if (!concedido(Permiso.RED_LOCAL)) {
            buscarDespues = true
            return pedir(Permiso.RED_LOCAL)
        }
        _busqueda.value = Busqueda.BUSCANDO
        buscando = ambito.launch {
            val hay = hayOrdenador(abrir, plazoBusqueda)
            // Si se ha cancelado justo al acabar, ya no hay nada que enseñar
            ensureActive()
            _busqueda.compareAndSet(
                Busqueda.BUSCANDO, if (hay) Busqueda.ENCONTRADO else Busqueda.NO_ENCONTRADO
            )
        }
    }

    fun dejarDeBuscar() {
        buscarDespues = false
        buscando?.cancel()
        _busqueda.value = null
    }

    /** Sin red local no se puede buscar: queda el QR. */
    private fun sinRedLocal() {
        if (!buscarDespues) return
        buscarDespues = false
        _busqueda.value = Busqueda.NO_ENCONTRADO
    }

    /** Devuelve qué está mal en el código, o null si ha quedado emparejado. */
    fun emparejar(texto: String): String? {
        val leido = leerCodigo(texto)
        val codigo = leido.codigo ?: return leido.error
        if (codigo != almacen.codigo) {
            almacen.codigo = codigo
            _codigo.value = codigo
            sincronizar()
        }
        dejarDeBuscar() // con el QR, la búsqueda sigue abierta
        if (concedido(Permiso.RED_LOCAL)) escuchar(true) else pedir(Permiso.RED_LOCAL)
        return null
    }

    fun desemparejar() {
        almacen.codigo = null
        _codigo.value = null
        sincronizar()
        escuchar(false)
    }

    /**
     * Un enlace `foco://`, normalmente de un QR del ordenador. También puede abrirlo cualquier web:
     * sincronizar exige una firma válida, y emparejar, que el usuario lo confirme.
     */
    fun abrirEnlace(texto: String) {
        _avisoQr.value = when (val enlace = leerEnlace(texto)) {
            null -> AvisoQr(texto(Res.string.foco_qr_roto))
            is EnlaceFoco.Pair -> confirmar(enlace.codigo)
            is EnlaceFoco.Sync -> when (sincronizador?.nodo?.recibirQr(enlace.datos)) {
                null -> AvisoQr(texto(Res.string.foco_qr_sin_emparejar))
                Recibido.APLICADO -> null // ya se ve en el temporizador
                Recibido.AL_DIA -> AvisoQr(texto(Res.string.foco_qr_al_dia))
                Recibido.ANTIGUO -> AvisoQr(texto(Res.string.foco_qr_antiguo))
                Recibido.NO_VALIDO -> AvisoQr(texto(Res.string.foco_qr_ajeno))
            }
        }
    }

    private fun confirmar(codigo: String) = when (almacen.codigo) {
        codigo -> AvisoQr(texto(Res.string.foco_qr_ya_emparejado))
        null -> AvisoQr(texto(Res.string.foco_qr_confirmar), codigo)
        else -> AvisoQr(texto(Res.string.foco_qr_confirmar_cambio), codigo)
    }

    /** El usuario acepta lo que dice [avisoQr]. */
    fun aceptarQr() {
        val codigo = _avisoQr.value?.codigo
        cerrarQr()
        if (codigo != null) emparejar(codigo)
    }

    fun cerrarQr() {
        _avisoQr.value = null
    }

    fun pedir(permiso: Permiso) {
        if (permiso == Permiso.AVISOS) almacen.avisosExplicados = true
        _pantalla.value = permiso
    }

    /** Los avisos se explican al empezar el primer pomodoro, y no se insiste. */
    fun alEmpezarPomodoro() {
        if (almacen.avisosExplicados || concedido(Permiso.AVISOS)) return
        pedir(Permiso.AVISOS)
    }

    /** El usuario acepta la explicación: devuelve lo que ya se puede pedir a Android. */
    fun aceptar(): Permiso? = _pantalla.value.also { _pantalla.value = null }

    fun rechazar() {
        if (_pantalla.value == Permiso.RED_LOCAL) sinRedLocal()
        _pantalla.value = null
    }

    fun respuesta(permiso: Permiso, si: Boolean) {
        if (permiso == Permiso.RED_LOCAL && buscarDespues) {
            if (si) buscar() else sinRedLocal()
        }
        if (permiso != Permiso.RED_LOCAL || !si || !debeEscuchar) return
        escuchar(true)
        enlace.reintentar()
    }

    /** False si no se ha oído al ordenador o no respondió al último cambio. */
    fun pcVisto(): Boolean = sincronizador?.nodo?.peerVisto() == true

    /** Si nadie ha respondido al último cambio hecho aquí. */
    fun sinRespuesta(): Boolean = sincronizador?.nodo?.sinRespuesta() == true

    /** Lo que lleva el QR de sincronizar, con la cuenta de ahora mismo. */
    fun enlaceDeAhora(): String? = sincronizador?.nodo?.firmado()?.let(::enlaceDeSincronizar)

    fun pantallaEncendida() {
        sincronizador?.nodo?.hola()
        enlace.reintentar()
    }

    fun cambioDeRed(hay: Boolean) = enlace.hayRed(hay)

    /** Atiende la red hasta que se cancele. */
    suspend fun servirRed() = coroutineScope {
        launch { latir() }
        enlace.servir(
            alConectar = { sincronizador?.nodo?.hola() },
            alRecibir = {
                sincronizador?.nodo?.recibir(it)
                despertar.trySend(Unit)
            },
        )
    }

    /** Da los tick del nodo solo cuando hay algo que hacer. */
    private suspend fun latir() {
        while (true) {
            val espera = sincronizador?.nodo?.espera()
            if (espera == null) despertar.receive()
            else withTimeoutOrNull(espera.coerceAtLeast(1)) { despertar.receive() }
            sincronizador?.nodo?.tick()
        }
    }

    private fun sincronizar() {
        val anterior = trabajo
        val nuevo = almacen.codigo?.let { codigo ->
            Sincronizador(
                timer, almacen.id, codigo,
                enviar = {
                    enlace.enviar(it)
                    despertar.trySend(Unit) // todo plazo nuevo empieza con un envío
                },
                ahora = ahora,
                revGuardado = almacen.rev,
                guardarRev = { almacen.rev = it },
                alAplicar = alAplicar,
            )
        }
        sincronizador = nuevo
        trabajo = ambito.launch {
            // En orden: el anterior, al acabar, suelta el temporizador
            anterior?.cancelAndJoin()
            nuevo?.servir()
        }
    }
}
