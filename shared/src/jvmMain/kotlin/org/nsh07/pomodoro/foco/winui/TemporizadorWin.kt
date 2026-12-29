package org.nsh07.pomodoro.foco.winui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.foco.AlmacenEscritorio
import org.nsh07.pomodoro.foco.Cara
import org.nsh07.pomodoro.foco.DatosTemporizador
import org.nsh07.pomodoro.foco.DialogoQrDeSincronizar
import org.nsh07.pomodoro.foco.Escritorio
import org.nsh07.pomodoro.foco.Marca
import org.nsh07.pomodoro.foco.SituacionPc
import org.nsh07.pomodoro.foco.aMedias
import org.nsh07.pomodoro.foco.caraDe
import org.nsh07.pomodoro.foco.textoDeConexion
import org.nsh07.pomodoro.foco.textoDelBloqueoPc
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerAction
import org.nsh07.pomodoro.ui.timerScreen.viewModel.TimerMode
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.create_new_topic
import tomato.shared.generated.resources.foco_pc_en_paz
import tomato.shared.generated.resources.foco_pc_hacer_fallo
import tomato.shared.generated.resources.foco_pc_hacer_noticias
import tomato.shared.generated.resources.foco_pc_hacer_red
import tomato.shared.generated.resources.foco_pc_hacer_servicio
import tomato.shared.generated.resources.foco_pc_no_avisar
import tomato.shared.generated.resources.foco_pc_no_contesta
import tomato.shared.generated.resources.foco_pc_no_contesta_texto
import tomato.shared.generated.resources.foco_pc_sin_noticias
import tomato.shared.generated.resources.foco_pc_ver
import tomato.shared.generated.resources.foco_pc_sin_red
import tomato.shared.generated.resources.foco_pc_sospecha
import tomato.shared.generated.resources.foco_pc_vigila
import tomato.shared.generated.resources.foco_seguir
import tomato.shared.generated.resources.focus
import tomato.shared.generated.resources.infinite_focus
import tomato.shared.generated.resources.long_break
import tomato.shared.generated.resources.pause
import tomato.shared.generated.resources.play
import tomato.shared.generated.resources.restart
import tomato.shared.generated.resources.short_break
import tomato.shared.generated.resources.skip_to_next
import tomato.shared.generated.resources.timer_reset_message
import tomato.shared.generated.resources.timer_session_count
import tomato.shared.generated.resources.topic_settings
import tomato.shared.generated.resources.undo
import tomato.shared.generated.resources.up_next

/** Coral en el foco, sea cual sea el acento. */
fun colorDelCirculo(modo: TimerMode, c: ColoresWin): Color =
    if (modo == TimerMode.SHORT_BREAK || modo == TimerMode.LONG_BREAK) c.textoSuave else Marca.CORAL

/** Lo que dice la cara: nunca va sola. */
fun palabraDe(cara: Cara): StringResource = when (cara) {
    Cara.FOCO -> Res.string.foco_pc_vigila
    Cara.PAUSA -> Res.string.foco_pc_sospecha
    Cara.DESCANSO -> Res.string.foco_pc_en_paz
}

/** Cómo arreglarlo, si no se puede bloquear. */
internal fun queHacer(situacion: SituacionPc): StringResource? = when (situacion) {
    SituacionPc.LISTO, SituacionPc.BLOQUEANDO -> null
    SituacionPc.SIN_SERVICIO, SituacionPc.RESTOS -> Res.string.foco_pc_hacer_servicio
    SituacionPc.FALLO -> Res.string.foco_pc_hacer_fallo
}

/** Lo mismo, con la red. */
private fun queHacerConLaRed(estado: StringResource) = when (estado) {
    Res.string.foco_pc_sin_red -> Res.string.foco_pc_hacer_red
    Res.string.foco_pc_sin_noticias -> Res.string.foco_pc_hacer_noticias
    else -> null
}

internal fun nombreDe(modo: TimerMode) = when (modo) {
    TimerMode.SHORT_BREAK -> Res.string.short_break
    TimerMode.LONG_BREAK -> Res.string.long_break
    else -> Res.string.focus
}

@Composable
internal fun TemporizadorWin(datos: DatosTemporizador) {
    val c = LocalWin.current
    val estado = datos.estado
    val cara = caraDe(estado)
    var deshacer by remember { mutableStateOf(false) }
    LaunchedEffect(deshacer, estado.timerRunning) {
        if (estado.timerRunning) deshacer = false
        if (deshacer) {
            delay(10_000)
            deshacer = false
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    if (estado.infiniteFocus && nombreDe(estado.timerMode) == Res.string.focus) Res.string.infinite_focus
                    else nombreDe(estado.timerMode)
                ),
                Modifier.weight(1f), style = LetraWin.titular, color = c.texto
            )
            Tematicas(datos)
        }
        Spacer(Modifier.height(12.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(300.dp)) {
            val parte by animateFloatAsState(1f - datos.avance().coerceIn(0f, 1f), motionScheme.defaultEffectsSpec())
            val color = colorDelCirculo(estado.timerMode, c)
            if (!estado.infiniteFocus) Canvas(Modifier.fillMaxSize()) {
                val g = 10.dp.toPx()
                val donde = Offset(g / 2, g / 2)
                val lado = Size(size.width - g, size.height - g)
                drawArc(c.pista, 0f, 360f, false, donde, lado, style = Stroke(g))
                drawArc(color, -90f, 360 * parte, false, donde, lado, style = Stroke(g, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(cara.dibujo), null, Modifier.size(72.dp))
                Text(estado.timeStr, style = LetraWin.reloj, color = c.texto, maxLines = 1)
                Text(
                    stringResource(Res.string.timer_session_count, estado.currentFocusCount, estado.totalFocusCount) +
                            " · " + stringResource(palabraDe(cara)),
                    style = LetraWin.cuerpo, color = c.textoSuave
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (estado.timerRunning) BotonWin(stringResource(Res.string.pause), Icono.PAUSA, true) {
                datos.hacer(TimerAction.ToggleTimer)
            } else BotonWin(
                stringResource(if (estado.aMedias) Res.string.foco_seguir else Res.string.play), Icono.SEGUIR, true
            ) { datos.hacer(TimerAction.ToggleTimer) }
            BotonWin(stringResource(Res.string.skip_to_next), Icono.SALTAR) {
                datos.hacer(TimerAction.SkipTimer(fromButton = true))
            }
            BotonWin(stringResource(Res.string.restart), Icono.PARAR) {
                datos.hacer(TimerAction.ResetTimer)
                deshacer = true
            }
        }
        Spacer(Modifier.height(24.dp))
        Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (deshacer) Tarjeta {
                FilaWin(stringResource(Res.string.timer_reset_message), icono = Icono.INFO) {
                    BotonWin(stringResource(Res.string.undo)) {
                        datos.hacer(TimerAction.UndoReset)
                        deshacer = false
                    }
                }
            }
            SinRespuesta()
            Situacion(datos)
        }
    }
}

/** Como el aviso de Linux: si no contestan, ofrece el QR. */
@Composable
private fun SinRespuesta() {
    val foco = koinInject<Escritorio>().control
    val almacen = koinInject<AlmacenEscritorio>()
    var conQr by remember { mutableStateOf(false) }
    val callados by produceState(false) {
        while (true) {
            value = foco.sinRespuesta() && !almacen.sinAvisoQr
            delay(1_000)
        }
    }
    if (conQr) DialogoQrDeSincronizar(foco) { conQr = false }
    if (callados) Tarjeta {
        FilaWin(stringResource(Res.string.foco_pc_no_contesta), stringResource(Res.string.foco_pc_no_contesta_texto), Icono.QR) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonWin(stringResource(Res.string.foco_pc_ver)) { conQr = true }
                BotonWin(stringResource(Res.string.foco_pc_no_avisar)) { almacen.sinAvisoQr = true }
            }
        }
    }
}

/** El bloqueo, la conexión y lo que viene después. Tocarlo lleva a Ajustes. */
@Composable
private fun Situacion(datos: DatosTemporizador) {
    val c = LocalWin.current
    val foco = koinInject<Escritorio>()
    val situacion by foco.situacion.collectAsState()
    val lista by foco.servicios.lista.collectAsState()
    val arreglo = queHacer(situacion)
    val conexion = textoDeConexion(foco.control)
    Tarjeta {
        Column {
            FilaWin(
                stringResource(textoDelBloqueoPc(situacion, lista)),
                arreglo?.let { stringResource(it) }
                    ?: lista.filter { it.activo }.joinToString(", ") { it.nombre }.ifEmpty { null },
                if (arreglo == null) Icono.ESCUDO else Icono.AVISO,
                color = if (arreglo == null) c.texto else c.fallo,
                alTocar = datos.abrirAjustes
            )
            Raya()
            FilaWin(
                stringResource(conexion), queHacerConLaRed(conexion)?.let { stringResource(it) }, Icono.EQUIPOS,
                alTocar = datos.abrirAjustes
            )
            Raya()
            FilaWin(
                stringResource(Res.string.up_next),
                stringResource(nombreDe(datos.estado.nextTimerMode)) + " · " + datos.estado.nextTimeStr, Icono.DESPUES
            )
        }
    }
}

/** Elegir temática y poner el foco sin límite. Con la cuenta en marcha no se cambian. */
@Composable
private fun Tematicas(datos: DatosTemporizador) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        BotonWin(datos.tema.name, Icono.TEMATICA, desplegable = true) { abierto = true }
        DropdownMenu(abierto, { abierto = false }) {
            @Composable
            fun Opcion(texto: String, icono: String?, sePuede: Boolean = true, alTocar: () -> Unit) = DropdownMenuItem(
                text = { Text(texto, style = LetraWin.cuerpo) },
                leadingIcon = { if (icono != null) Signo(icono) },
                enabled = sePuede,
                onClick = {
                    abierto = false
                    alTocar()
                }
            )
            for (tema in datos.temas)
                Opcion(tema.name, Icono.HECHO.takeIf { tema.id == datos.tema.id }, !datos.estado.sessionActive) {
                    datos.hacer(TimerAction.SetTopic(tema))
                }
            Raya()
            Opcion(
                stringResource(Res.string.infinite_focus), Icono.HECHO.takeIf { datos.estado.infiniteFocus },
                !datos.estado.timerRunning
            ) { datos.hacer(TimerAction.SetInfiniteFocus(!datos.estado.infiniteFocus)) }
            Raya()
            Opcion(stringResource(Res.string.create_new_topic), Icono.MAS, alTocar = datos.nuevoTema)
            Opcion(stringResource(Res.string.topic_settings), Icono.AJUSTES, alTocar = datos.ajustesDelTema)
        }
    }
}
