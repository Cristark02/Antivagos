package org.nsh07.pomodoro.foco

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** El esquema de Antivagos, si [semilla] es su color. Con otra, el tema lo calcula Tomato. */
fun esquemaDeMarca(semilla: Color, oscuro: Boolean, negro: Boolean): ColorScheme? = when {
    semilla != Marca.VERDE -> null
    !oscuro -> Marca.claro
    !negro -> Marca.oscuro
    else -> Marca.oscuro.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black
    )
}

/** Si se ven los colores de Antivagos, y no los del fondo de pantalla, otro elegido o los de un tema. */
val ColorScheme.esDeMarca get() = primary == Marca.claro.primary || primary == Marca.oscuro.primary

/** El anillo del tiempo: coral, como el personaje. No se escribe con él ni encima. */
val colorDelAnillo: Color
    @Composable get() = if (colorScheme.esDeMarca) Marca.CORAL else colorScheme.primary
