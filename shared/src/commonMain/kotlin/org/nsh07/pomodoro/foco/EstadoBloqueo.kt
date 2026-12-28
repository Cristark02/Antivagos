package org.nsh07.pomodoro.foco

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_estado_apagado
import tomato.shared.generated.resources.foco_estado_bloqueando
import tomato.shared.generated.resources.foco_estado_listo
import tomato.shared.generated.resources.foco_estado_otra_vpn
import tomato.shared.generated.resources.foco_estado_parado
import tomato.shared.generated.resources.foco_estado_sin_permiso

/** Si el usuario ha pedido bloquear y ahora no se puede. */
val Situacion.faltaAlgo: Boolean
    get() = when (this) {
        Situacion.APAGADO, Situacion.LISTO, Situacion.BLOQUEANDO -> false
        Situacion.SIN_PERMISO, Situacion.OTRA_VPN, Situacion.RETIRADA, Situacion.FALLO -> true
    }

/** Como [textoDelBloqueo], para la pantalla del temporizador. */
fun estadoCorto(situacion: Situacion): StringResource = when (situacion) {
    Situacion.APAGADO -> Res.string.foco_estado_apagado
    Situacion.LISTO -> Res.string.foco_estado_listo
    Situacion.BLOQUEANDO -> Res.string.foco_estado_bloqueando
    Situacion.SIN_PERMISO -> Res.string.foco_estado_sin_permiso
    Situacion.OTRA_VPN -> Res.string.foco_estado_otra_vpn
    Situacion.RETIRADA, Situacion.FALLO -> Res.string.foco_estado_parado
}

/** El estado del bloqueo bajo el temporizador. Al tocarlo se va a Ajustes, donde se arregla. */
@Composable
expect fun EstadoBloqueo(abrirAjustes: () -> Unit)
