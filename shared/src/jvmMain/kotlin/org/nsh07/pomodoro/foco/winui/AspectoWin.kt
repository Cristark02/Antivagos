package org.nsh07.pomodoro.foco.winui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.BuildKonfig
import org.nsh07.pomodoro.foco.Aspecto
import org.nsh07.pomodoro.foco.BloqueoAjustesPc
import org.nsh07.pomodoro.foco.DatosTemporizador
import org.nsh07.pomodoro.foco.FocoAjustesPc
import org.nsh07.pomodoro.foco.PrimerUso
import org.nsh07.pomodoro.foco.Relojito
import org.nsh07.pomodoro.settingsScreens
import org.nsh07.pomodoro.ui.NavItem
import org.nsh07.pomodoro.ui.Screen
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.about
import tomato.shared.generated.resources.app_name
import tomato.shared.generated.resources.backup
import tomato.shared.generated.resources.backup_and_restore
import tomato.shared.generated.resources.foco_bloquear
import tomato.shared.generated.resources.foco_pc_aplicacion
import tomato.shared.generated.resources.foco_pc_equipos
import tomato.shared.generated.resources.foco_pc_relojito
import tomato.shared.generated.resources.foco_pc_relojito_texto
import tomato.shared.generated.resources.foco_repetir
import tomato.shared.generated.resources.foco_repetir_texto
import tomato.shared.generated.resources.reset_data
import tomato.shared.generated.resources.restore
import tomato.shared.generated.resources.settings

/** El aspecto de Windows 11. Las piezas, en WinUi.kt; los colores, en Tema.kt. */
internal object AspectoWin : Aspecto {
    @Composable
    override fun Menu(entradas: List<NavItem>, elegida: Screen?, alElegir: (NavItem) -> Unit) {
        val estrecha = LocalWindowInfo.current.containerDpSize.width < 760.dp
        Column(Modifier.width(if (estrecha) 48.dp else 208.dp).fillMaxHeight().padding(vertical = 4.dp)) {
            for (entrada in entradas) {
                val icono = when (entrada.route) {
                    Screen.Timer -> Icono.RELOJ
                    Screen.Stats.Main -> Icono.GRAFICO
                    else -> Icono.AJUSTES
                }
                if (icono == Icono.AJUSTES) Spacer(Modifier.weight(1f)) // abajo, como en Windows
                EntradaWin(stringResource(entrada.label), icono, entrada.route == elegida, estrecha) { alElegir(entrada) }
            }
        }
    }

    @Composable
    override fun marco(): Modifier {
        val forma = RoundedCornerShape(topStart = 8.dp)
        return Modifier.clip(forma).border(1.dp, LocalWin.current.borde, forma)
    }

    @Composable
    override fun coloresDeBoton(): ButtonColors =
        ButtonDefaults.buttonColors(LocalWin.current.acento, LocalWin.current.sobreAcento)

    @Composable
    override fun Interruptor(puesto: Boolean, sePuede: Boolean, alCambiar: (Boolean) -> Unit) =
        InterruptorWin(puesto, sePuede, alCambiar)

    @Composable
    override fun Temporizador(datos: DatosTemporizador) = TemporizadorWin(datos)

    @Composable
    override fun Ajustes(ir: (Screen.Settings) -> Unit, borrarEstadisticas: () -> Unit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 36.dp, vertical = 24.dp)
        ) {
            Text(stringResource(Res.string.settings), style = LetraWin.titular, color = LocalWin.current.texto)
            Seccion(stringResource(Res.string.foco_bloquear))
            BloqueoAjustesPc()
            Seccion(stringResource(Res.string.foco_pc_equipos))
            FocoAjustesPc()
            Seccion(stringResource(Res.string.foco_pc_aplicacion))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val relojito = koinInject<Relojito>()
                val puesto by relojito.puesto.collectAsState()
                Tarjeta {
                    FilaWin(
                        stringResource(Res.string.foco_pc_relojito), stringResource(Res.string.foco_pc_relojito_texto),
                        Icono.RELOJ
                    ) { InterruptorWin(puesto, alCambiar = relojito::poner) }
                }
                for (ajuste in settingsScreens) Enlace(
                    stringResource(ajuste.label),
                    ajuste.innerSettings?.map { stringResource(it) }?.joinToString(", "),
                    when (ajuste.route) {
                        Screen.Settings.Timer -> Icono.RELOJ
                        Screen.Settings.Topics -> Icono.TEMATICA
                        Screen.Settings.Alarm -> Icono.CAMPANA
                        else -> Icono.PALETA
                    }
                ) { ir(ajuste.route) }
                Enlace(
                    stringResource(Res.string.backup_and_restore),
                    stringResource(Res.string.backup) + ", " + stringResource(Res.string.restore), Icono.GUARDAR
                ) { ir(Screen.Settings.Backup) }
                val guia = koinInject<PrimerUso>()
                Enlace(
                    stringResource(Res.string.foco_repetir), stringResource(Res.string.foco_repetir_texto),
                    Icono.AYUDA, guia::repetir
                )
                Enlace(
                    stringResource(Res.string.about),
                    stringResource(Res.string.app_name) + " " + BuildKonfig.VERSION_NAME, Icono.INFO
                ) { ir(Screen.Settings.About) }
                Enlace(stringResource(Res.string.reset_data), null, Icono.BORRAR, borrarEstadisticas)
            }
        }
    }
}

@Composable
private fun Seccion(texto: String) = Text(
    texto, Modifier.padding(top = 20.dp, bottom = 6.dp), style = LetraWin.fuerte, color = LocalWin.current.texto
)

/** Una fila que lleva a otra pantalla */
@Composable
internal fun Enlace(nombre: String, detalle: String?, icono: String, alTocar: () -> Unit) =
    Tarjeta { FilaWin(nombre, detalle, icono, alTocar = alTocar) { Signo(Icono.IR, lado = 12) } }
