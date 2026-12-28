package org.nsh07.pomodoro.foco

/** Un aviso de uso de Android, reducido a lo que hace falta. Solo vive en memoria. */
data class EventoApp(val paquete: String, val actividad: String, val tipo: Tipo, val hora: Long) {
    enum class Tipo {
        /** Pasa a estar en uso (ACTIVITY_RESUMED) */
        USA,

        /** Deja de estarlo, aunque puede verse aún (ACTIVITY_PAUSED) */
        DEJA,

        /** Ya no se ve, o se ha cerrado (ACTIVITY_STOPPED) */
        OCULTA
    }
}

private const val UN_DIA = 24 * 60 * 60 * 1_000L
private const val ENTRE_INTENTOS = 1_000L
private const val RATO_EN_EL_INICIO = 10_000L

/**
 * Qué parte de los avisos de Android falta por leer. Android puede entregar tarde uno con la hora del
 * último leído, así que se vuelve a pedir desde esa hora y se descarta lo repetido.
 */
class LectorDeEventos {
    private var ultima: Long? = null
    private var leidos = emptySet<EventoApp>()

    /** Desde cuándo pedir. La primera vez, un día atrás: la app puede llevar rato abierta. */
    fun desde(ahora: Long): Long {
        if (ultima.let { it != null && it > ahora }) { // han cambiado la hora
            ultima = null
            leidos = emptySet()
        }
        return ultima ?: (ahora - UN_DIA)
    }

    fun nuevos(eventos: List<EventoApp>): List<EventoApp> {
        val nuevos = eventos.filter { it !in leidos }
        val hora = eventos.maxOfOrNull { it.hora } ?: return nuevos
        val deEsaHora = eventos.filter { it.hora == hora }.toSet()
        leidos = if (hora == ultima) leidos + deEsaHora else deEsaHora
        ultima = hora
        return nuevos
    }
}

/**
 * Sabe qué apps están en uso, también dos a la vez, y si la pantalla de Foco tiene que estar puesta.
 *
 * @param inicio las apps de inicio, incluida la que enseña las recientes
 */
class Vigia(private val inicio: Set<String>) {
    private val enUso = mutableSetOf<Pair<String, String>>()

    /**
     * Pausadas de las que falta saber que se han ocultado: dos pantallas pueden llamarse igual. Solo
     * mientras no se abra otra app, porque Android no siempre llega a avisar.
     */
    private val porOcultar = mutableSetOf<Pair<String, String>>()
    private var enInicioDesde: Long? = null
    private var ultimoIntento: Long? = null

    /** Si la pantalla de Foco tiene que verse */
    var tapada = false
        private set

    /** La app por la que se ha puesto */
    var culpable: String? = null
        private set

    /** El usuario ha pulsado el botón de la pantalla de Foco. */
    fun destapar() {
        tapada = false
        culpable = null
    }

    /**
     * Una vuelta. Devuelve true si hay que llevar al inicio.
     *
     * @param bloquear los paquetes que hay que tapar, o null si ahora no se bloquea
     */
    fun mirar(
        eventos: List<EventoApp>, bloquear: Set<String>?, pantallaEncendida: Boolean, ahora: Long
    ): Boolean {
        for (e in eventos) {
            anotar(e)
            // Una llamada, o lo que haya abierto el usuario: que se vea
            if (e.tipo == EventoApp.Tipo.USA && e.paquete !in inicio &&
                e.paquete !in bloquear.orEmpty()
            ) destapar()
        }
        val enInicio = enUso.any { it.first in inicio }
        if (!enInicio) enInicioDesde = null
        else {
            val desde = enInicioDesde ?: ahora.also { enInicioDesde = it }
            // Lo que siga apuntado es de una app que se cerró sin que Android avisara
            if (ahora - desde >= RATO_EN_EL_INICIO) enUso.removeAll { it.first !in inicio }
        }

        if (bloquear == null || !pantallaEncendida) {
            destapar()
            ultimoIntento = null
            return false
        }
        // En las recientes, la app de debajo puede seguir en uso
        val delante = if (enInicio) null else enUso.firstOrNull { it.first in bloquear }?.first
        if (delante == null) {
            if (!enInicio && enUso.isNotEmpty()) destapar() // hay otra cosa delante: que se vea
            ultimoIntento = null
            return false
        }
        tapada = true
        culpable = delante
        if (ultimoIntento.let { it != null && ahora - it < ENTRE_INTENTOS }) return false
        ultimoIntento = ahora
        return true
    }

    private fun anotar(e: EventoApp) {
        val pantalla = e.paquete to e.actividad
        when (e.tipo) {
            EventoApp.Tipo.USA -> {
                porOcultar.removeAll { it.first != e.paquete }
                enUso += pantalla
            }

            EventoApp.Tipo.DEJA -> {
                enUso -= pantalla
                porOcultar += pantalla
            }

            EventoApp.Tipo.OCULTA -> if (!porOcultar.remove(pantalla)) enUso -= pantalla
        }
    }
}
