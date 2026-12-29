package org.nsh07.pomodoro.foco

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals
import androidx.compose.material3.Button as BotonMaterial
import androidx.compose.material3.FilledTonalButton as TonalMaterial
import androidx.compose.material3.FilledTonalIconButton as IconoMaterial
import androidx.compose.material3.FilledTonalToggleButton as DobleTonalMaterial
import androidx.compose.material3.Switch as InterruptorMaterial
import androidx.compose.material3.TextButton as TextoMaterial
import androidx.compose.material3.ToggleButton as DobleMaterial
import org.nsh07.pomodoro.foco.piezas.Button
import org.nsh07.pomodoro.foco.piezas.FilledTonalButton
import org.nsh07.pomodoro.foco.piezas.FilledTonalIconButton
import org.nsh07.pomodoro.foco.piezas.FilledTonalToggleButton
import org.nsh07.pomodoro.foco.piezas.Switch
import org.nsh07.pomodoro.foco.piezas.TextButton
import org.nsh07.pomodoro.foco.piezas.ToggleButton

/** Sin el aspecto de Windows, como en Android, cada pieza mide y se pinta como la de Material. */
class PiezasTest {
    private fun foto(que: @Composable () -> Unit): Pair<IntSize, List<Byte>> {
        var mide = IntSize.Zero
        val bytes = ImageComposeScene(300, 100) {
            MaterialTheme { Box { Box(Modifier.onSizeChanged { mide = it }) { que() } } }
        }.use { it.render(); it.render(1_000_000_000L).peekPixels()!!.buffer.bytes.toList() }
        return mide to bytes
    }

    private fun iguales(cual: String, material: @Composable () -> Unit, nuestra: @Composable () -> Unit) {
        val (mide, bytes) = foto(material)
        val (mideNuestra, bytesNuestra) = foto(nuestra)
        assertEquals(mide, mideNuestra, cual)
        assertEquals(true, bytes == bytesNuestra, "$cual no se pinta igual")
    }

    @Test
    fun `sin aspecto de Windows son las de Material`() {
        iguales("Button", { BotonMaterial({}, ButtonDefaults.shapes()) { Text("Hola") } }) {
            Button({}, ButtonDefaults.shapes()) { Text("Hola") }
        }
        iguales("TextButton", { TextoMaterial({}, ButtonDefaults.shapes()) { Text("Hola") } }) {
            TextButton({}, ButtonDefaults.shapes()) { Text("Hola") }
        }
        iguales("FilledTonalIconButton", { IconoMaterial({}, IconButtonDefaults.shapes()) { Text("H") } }) {
            FilledTonalIconButton({}, IconButtonDefaults.shapes()) { Text("H") }
        }
        for (puesto in listOf(true, false)) {
            iguales("Switch", { InterruptorMaterial(puesto, {}) }) { Switch(puesto, {}) }
            iguales("ToggleButton", { DobleMaterial(puesto, {}) { Text("Hola") } }) {
                ToggleButton(puesto, {}) { Text("Hola") }
            }
            iguales("FilledTonalToggleButton", { DobleTonalMaterial(puesto, {}) { Text("Hola") } }) {
                FilledTonalToggleButton(puesto, {}) { Text("Hola") }
            }
        }
        iguales("FilledTonalButton", { TonalMaterial({}, ButtonDefaults.shapes()) { Text("Hola") } }) {
            FilledTonalButton({}, ButtonDefaults.shapes()) { Text("Hola") }
        }
    }
}
