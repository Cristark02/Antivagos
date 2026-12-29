@file:OptIn(ExperimentalTextApi::class)

package org.nsh07.pomodoro.foco.winui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.MaterialTheme.motionScheme
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.stringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_pc_activado
import tomato.shared.generated.resources.foco_pc_desactivado
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.FontMgr

private fun hay(nombre: String) = FontMgr.default.matchFamily(nombre).count() > 0
private fun letra(vararg nombres: String): FontFamily {
    val nombre = nombres.firstOrNull(::hay) ?: return FontFamily.Default
    return FontFamily(listOf(FontWeight.Normal, FontWeight.SemiBold).map { SystemFont(nombre, it) })
}

/** En Windows 10 no hay Variable: vale la Segoe UI de siempre. */
internal val letraTexto = letra("Segoe UI Variable Text", "Segoe UI")
internal val letraTitulo = letra("Segoe UI Variable Display", "Segoe UI")
private val iconos = letra("Segoe Fluent Icons", "Segoe MDL2 Assets")

/** La escala de letra de WinUI 3 */
object LetraWin {
    val nota = TextStyle(fontFamily = letraTexto, fontSize = 12.sp, lineHeight = 16.sp)
    val cuerpo = TextStyle(fontFamily = letraTexto, fontSize = 14.sp, lineHeight = 20.sp)
    val fuerte = cuerpo.copy(fontWeight = FontWeight.SemiBold)
    val subtitulo = TextStyle(fontFamily = letraTitulo, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val titular = TextStyle(fontFamily = letraTitulo, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
    val reloj = TextStyle(fontFamily = letraTitulo, fontSize = 60.sp, lineHeight = 68.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
}

/** Los mismos códigos en Segoe Fluent Icons y en la de Windows 10 */
object Icono {
    const val RELOJ = "\uE916"
    const val GRAFICO = "\uE9D2"
    const val AJUSTES = "\uE713"
    const val SEGUIR = "\uE768"
    const val PAUSA = "\uE769"
    const val SALTAR = "\uE893"
    const val PARAR = "\uE71A"
    const val ESCUDO = "\uEA18"
    const val EQUIPOS = "\uE8EA"
    const val QR = "\uED14"
    const val PALETA = "\uE790"
    const val CAMPANA = "\uEA8F"
    const val INFO = "\uE946"
    const val IR = "\uE76C"
    const val TEMATICA = "\uE8EC"
    const val GUARDAR = "\uE74E"
    const val BORRAR = "\uE74D"
    const val AVISO = "\uE7BA"
    const val ABAJO = "\uE70D"
    const val MAS = "\uE710"
    const val HECHO = "\uE73E"
    const val DESPUES = "\uE823"
    const val AYUDA = "\uE897"
}

@Composable
fun Signo(icono: String, modifier: Modifier = Modifier, color: Color = LocalWin.current.texto, lado: Int = 16) =
    Text(icono, modifier, color = color, style = TextStyle(fontFamily = iconos, fontSize = lado.sp, lineHeight = lado.sp))

/** El borde de Windows al moverse con el teclado; con el ratón no sale. */
@Composable
private fun Modifier.conFoco(toque: MutableInteractionSource): Modifier {
    val enfocado by toque.collectIsFocusedAsState()
    val teclado = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    return if (enfocado && teclado) border(2.dp, LocalWin.current.texto, RoundedCornerShape(4.dp)) else this
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val c = LocalWin.current
    val forma = RoundedCornerShape(4.dp)
    Box(modifier.clip(forma).background(c.tarjeta).border(1.dp, c.borde, forma)) { contenido() }
}

/** Una fila de ajustes, como las de Configuración */
@Composable
fun FilaWin(
    nombre: String,
    detalle: String? = null,
    icono: String? = null,
    color: Color = LocalWin.current.texto,
    alTocar: (() -> Unit)? = null,
    control: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalWin.current
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxWidth()
            .then(
                if (alTocar == null) Modifier
                else Modifier.background(if (encima) c.encima else Color.Transparent).clickable(toque, null, onClick = alTocar).conFoco(toque)
            )
            .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icono != null) Signo(icono, color = color, lado = 20)
        Column(Modifier.weight(1f)) {
            Text(nombre, style = LetraWin.cuerpo, color = color)
            if (detalle != null) Text(detalle, style = LetraWin.nota, color = c.textoSuave)
        }
        control()
    }
}

@Composable
fun Raya() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalWin.current.borde))

/** El interruptor de WinUI: 40 x 20, y la bolita crece al pasar por encima */
@Composable
fun InterruptorWin(puesto: Boolean, sePuede: Boolean = true, alCambiar: (Boolean) -> Unit) {
    val c = LocalWin.current
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    val pulsado by toque.collectIsPressedAsState()
    val lado by animateDpAsState(if (sePuede && (encima || pulsado)) 14.dp else 12.dp, motionScheme.fastEffectsSpec())
    val ancho by animateDpAsState(if (sePuede && pulsado) 17.dp else lado, motionScheme.fastEffectsSpec())
    val x by animateDpAsState(if (puesto) 40.dp - 4.dp - ancho else 4.dp, motionScheme.fastEffectsSpec())
    val fondo by animateColorAsState(
        if (puesto) (if (sePuede) c.acento else c.textoApagado) else if (encima && sePuede) c.encima else Color.Transparent,
        motionScheme.fastEffectsSpec()
    )
    val linea = if (sePuede) c.textoSuave else c.textoApagado
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(if (puesto) Res.string.foco_pc_activado else Res.string.foco_pc_desactivado), style = LetraWin.cuerpo, color = if (sePuede) c.texto else c.textoApagado)
        Box(
            Modifier.size(40.dp, 20.dp).clip(CircleShape).background(fondo)
                .then(if (puesto) Modifier else Modifier.border(1.dp, linea, CircleShape))
                .toggleable(puesto, toque, null, sePuede, Role.Switch, alCambiar).conFoco(toque)
        ) {
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = x).size(ancho, lado).clip(CircleShape)
                    .background(if (!puesto) linea else if (sePuede) c.sobreAcento else c.fondo)
            )
        }
    }
}

@Composable
fun BotonWin(
    texto: String,
    icono: String? = null,
    principal: Boolean = false,
    desplegable: Boolean = false,
    alTocar: () -> Unit,
) {
    val c = LocalWin.current
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    val pulsado by toque.collectIsPressedAsState()
    val forma = RoundedCornerShape(4.dp)
    val fondo = when {
        principal -> c.acento.copy(alpha = if (pulsado) 0.8f else if (encima) 0.9f else 1f)
        pulsado -> c.pulsado
        encima -> if (c.oscuro) Color(0x15FFFFFF) else Color(0x80F9F9F9)
        else -> c.control
    }
    val color = if (principal) c.sobreAcento else c.texto
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.clip(forma).background(fondo).border(1.dp, if (principal) Color(0x14FFFFFF) else c.bordeControl, forma)
            .clickable(toque, null, role = Role.Button, onClick = alTocar).conFoco(toque)
            .height(32.dp).padding(horizontal = 12.dp)
    ) {
        if (icono != null) Signo(icono, color = color, lado = 14)
        Text(texto, style = LetraWin.cuerpo, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (desplegable) Signo(Icono.ABAJO, color = c.textoSuave, lado = 10)
    }
}

/** Una entrada del menú lateral, con la barrita de acento si es la elegida */
@Composable
fun EntradaWin(texto: String, icono: String, elegida: Boolean, estrecha: Boolean = false, alTocar: () -> Unit) {
    val c = LocalWin.current
    val toque = remember { MutableInteractionSource() }
    val encima by toque.collectIsHoveredAsState()
    val alto by animateDpAsState(if (elegida) 16.dp else 0.dp, motionScheme.fastEffectsSpec())
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp).fillMaxWidth().height(36.dp).clip(RoundedCornerShape(4.dp))
            .background(if (elegida || encima) c.encima else Color.Transparent)
            .hoverable(toque).selectable(elegida, toque, null, role = Role.Tab, onClick = alTocar).conFoco(toque)
    ) {
        Box(Modifier.size(3.dp, alto).clip(CircleShape).background(c.acento))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
            Signo(icono, if (estrecha) Modifier.semantics { contentDescription = texto } else Modifier)
            if (!estrecha) {
                Box(Modifier.width(14.dp))
                Text(texto, style = LetraWin.cuerpo, color = c.texto)
            }
        }
    }
}
