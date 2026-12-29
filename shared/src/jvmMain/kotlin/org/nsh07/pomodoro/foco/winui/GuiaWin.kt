package org.nsh07.pomodoro.foco.winui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.nsh07.pomodoro.foco.BloqueoAjustesPc
import org.nsh07.pomodoro.foco.DibujoGuia
import org.nsh07.pomodoro.foco.Escritorio
import org.nsh07.pomodoro.foco.FocoAjustesPc
import org.nsh07.pomodoro.foco.Paso
import org.nsh07.pomodoro.foco.PrimerUso
import org.nsh07.pomodoro.foco.textosDe
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.back
import tomato.shared.generated.resources.foco_paso
import tomato.shared.generated.resources.foco_paso_listo
import tomato.shared.generated.resources.foco_paso_saltar
import tomato.shared.generated.resources.foco_paso_siguiente
import tomato.shared.generated.resources.foco_pc_salir
import tomato.shared.generated.resources.foco_pc_salir_no
import tomato.shared.generated.resources.foco_pc_salir_texto
import tomato.shared.generated.resources.foco_pc_salir_titulo

/** La guía rápida, con los textos de guia.json. Emparejar y elegir se hacen aquí mismo, como en Ajustes. */
@Composable
internal fun GuiaWin(primerUso: PrimerUso, paso: Paso) {
    val c = LocalWin.current
    val codigo by koinInject<Escritorio>().control.codigo.collectAsState()
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            val textos = textosDe(paso, emparejado = codigo != null)
            DibujoGuia(paso, conAnimaciones, Modifier.widthIn(max = 400.dp).align(Alignment.CenterHorizontally))
            Text(
                stringResource(Res.string.foco_paso, paso.ordinal + 1, Paso.entries.size),
                style = LetraWin.nota, color = c.textoSuave
            )
            Text(stringResource(textos.titulo), style = LetraWin.titular, color = c.texto)
            Text(stringResource(textos.texto), style = LetraWin.cuerpo, color = c.textoSuave)
            if (paso == Paso.EMPAREJAR) FocoAjustesPc()
            if (paso == Paso.BLOQUEAR) BloqueoAjustesPc()
        }
        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp)) {
            val ultimo = paso == Paso.entries.last()
            if (!ultimo) BotonWin(stringResource(Res.string.foco_paso_saltar), alTocar = primerUso::saltar)
            Spacer(Modifier.weight(1f))
            if (paso != Paso.entries.first()) BotonWin(stringResource(Res.string.back), alTocar = primerUso::anterior)
            BotonWin(
                stringResource(if (ultimo) Res.string.foco_paso_listo else Res.string.foco_paso_siguiente),
                principal = true, alTocar = primerUso::siguiente
            )
        }
    }
}

/** Salir en pleno foco deja de bloquear: se avisa antes. */
@Composable
internal fun DialogoSalir(cerrar: () -> Unit, salir: () -> Unit) = AlertDialog(
    onDismissRequest = cerrar,
    title = { Text(stringResource(Res.string.foco_pc_salir_titulo)) },
    text = { Text(stringResource(Res.string.foco_pc_salir_texto)) },
    confirmButton = { BotonWin(stringResource(Res.string.foco_pc_salir_no), principal = true, alTocar = cerrar) },
    dismissButton = { BotonWin(stringResource(Res.string.foco_pc_salir), alTocar = salir) }
)
