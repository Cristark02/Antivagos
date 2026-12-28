package org.nsh07.pomodoro.foco

import org.jetbrains.compose.resources.StringResource
import tomato.shared.generated.resources.Res
import tomato.shared.generated.resources.foco_avisos_si_no
import tomato.shared.generated.resources.foco_avisos_texto
import tomato.shared.generated.resources.foco_avisos_titulo
import tomato.shared.generated.resources.foco_encima_si_no
import tomato.shared.generated.resources.foco_encima_texto
import tomato.shared.generated.resources.foco_encima_titulo
import tomato.shared.generated.resources.foco_red_si_no
import tomato.shared.generated.resources.foco_red_texto
import tomato.shared.generated.resources.foco_red_titulo
import tomato.shared.generated.resources.foco_uso_si_no
import tomato.shared.generated.resources.foco_uso_texto
import tomato.shared.generated.resources.foco_uso_titulo
import tomato.shared.generated.resources.foco_vpn_si_no
import tomato.shared.generated.resources.foco_vpn_texto
import tomato.shared.generated.resources.foco_vpn_titulo

/**
 * Los permisos que Foco explica antes de pedirlos. Los textos son los de foco/docs/permisos.md, y
 * un test lo comprueba.
 */
enum class Permiso(
    private val elTitulo: StringResource,
    private val elTexto: StringResource,
    private val elSiNo: StringResource,
) {
    VPN(Res.string.foco_vpn_titulo, Res.string.foco_vpn_texto, Res.string.foco_vpn_si_no),
    RED_LOCAL(Res.string.foco_red_titulo, Res.string.foco_red_texto, Res.string.foco_red_si_no),
    AVISOS(
        Res.string.foco_avisos_titulo, Res.string.foco_avisos_texto, Res.string.foco_avisos_si_no
    ),
    USO(Res.string.foco_uso_titulo, Res.string.foco_uso_texto, Res.string.foco_uso_si_no),
    ENCIMA(
        Res.string.foco_encima_titulo, Res.string.foco_encima_texto, Res.string.foco_encima_si_no
    );

    // Se leen cada vez: el idioma puede cambiar con la app abierta
    val titulo: String get() = texto(elTitulo)
    val texto: String get() = texto(elTexto)
    val siNo: String get() = texto(elSiNo)
}
