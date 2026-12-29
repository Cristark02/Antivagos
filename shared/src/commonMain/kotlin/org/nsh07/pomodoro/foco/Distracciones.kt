package org.nsh07.pomodoro.foco

import org.jetbrains.compose.resources.StringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_bloqueo_nada

/**
 * Las webs y las apps, como una sola cosa para el usuario: un interruptor y una lista de redes.
 * Por debajo siguen siendo dos, [Bloqueo] y [BloqueoApps], y si a una le falta un permiso la otra
 * bloquea igual. Llamarla puede tardar: mira las apps instaladas.
 */
class Distracciones(private val webs: Bloqueo, private val apps: BloqueoApps) {
    /** Enciende lo que esté apagado, o apaga todo. Devuelve el primer permiso que hay que pedir. */
    fun activar(si: Boolean): Permiso? {
        val faltaVpn = (!si || webs.situacion.value == Situacion.APAGADO) && webs.activar(si)
        val faltaApps = apps.activar(si)
        return if (faltaVpn) Permiso.VPN else faltaApps
    }

    /** Lo siguiente que hay que pedir después de la VPN, se haya aceptado o no. */
    fun faltaParaApps(): Permiso? =
        if (apps.situacion.value == SituacionApps.APAGADO) null else apps.falta()

    fun elegirRed(id: String, si: Boolean) {
        if (webs.fijo.value || apps.fijo.value) return
        webs.elegir(id, si)
        apps.redCambiada(id, si)
    }
}

/**
 * Cómo está el bloqueo.
 *
 * @param webs por qué no se bloquean las webs, o null si va bien o está todo apagado
 * @param apps lo mismo con las apps
 */
data class Resumen(val general: StringResource, val webs: StringResource?, val apps: StringResource?)

fun resumen(webs: Situacion, respuesta: RespuestaVpn?, apps: SituacionApps): Resumen {
    val textoWebs = textoDelBloqueo(webs, respuesta)
    val textoApps = textoDeLasApps(apps)
    val nada = webs == Situacion.APAGADO && apps == SituacionApps.APAGADO
    val vanWebs = webs != Situacion.APAGADO && !webs.faltaAlgo
    val vanApps = apps != SituacionApps.APAGADO && !apps.faltaAlgo
    return Resumen(
        general = when {
            nada -> textoWebs
            apps == SituacionApps.BLOQUEANDO -> textoApps // dice que se pueden añadir
            vanWebs -> textoWebs
            vanApps -> textoApps
            else -> Res.string.foco_bloqueo_nada
        },
        webs = when {
            nada || vanWebs -> null
            webs == Situacion.APAGADO -> textoDeLasApps(SituacionApps.APAGADO)
            else -> textoWebs
        },
        apps = if (nada || vanApps) null else textoApps,
    )
}
