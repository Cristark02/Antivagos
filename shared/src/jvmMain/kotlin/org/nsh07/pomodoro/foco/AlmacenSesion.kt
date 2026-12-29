package org.nsh07.pomodoro.foco

import org.nsh07.pomodoro.service.PersistedTimerState
import org.nsh07.pomodoro.service.TimerStateStore
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * El foco a medias, en un fichero: al reiniciar el PC o abrir otra vez la app, sigue por donde
 * iría. Sea por lo que sea, ese rato la app no estaba: cuenta como tras un reinicio y no suma en las
 * estadísticas.
 *
 * @param reloj el del temporizador. Vuelve a empezar con el PC
 * @param pared la hora, que sirve para saber cuánto ha estado cerrada
 */
internal class AlmacenSesion(
    private val fichero: File,
    private val reloj: () -> Long,
    private val pared: () -> Long = System::currentTimeMillis,
) : TimerStateStore {

    @Synchronized
    override fun load(): PersistedTimerState? = try {
        val datos = Properties().apply { fichero.reader().use(::load) }
        fun numero(clave: String) = datos.getProperty(clave).toLong().also { require(it >= 0) }
        fun hora(clave: String) = datos.getProperty(clave).toLong()
        // Si han atrasado la hora no se sabe cuánto ha pasado: como si nada
        val cerrada = (pared() - numero("guardado")).coerceAtLeast(0)
        PersistedTimerState(
            cycles = numero("ciclo").toInt(),
            startTime = hora("inicio"),
            pauseTime = hora("pausa"),
            pauseDuration = hora("pausado"), // negativo si lo ha movido otro equipo
            lastSavedDuration = numero("contado"),
            timerRunning = datos.getProperty("en_marcha").toBooleanStrict(),
            infiniteFocus = datos.getProperty("sin_fin").toBooleanStrict(),
            remoteDuration = numero("remota"),
        ).trasReinicio(reloj() - cerrada - hora("reloj"))
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) { // también los números rotos
        null
    } catch (_: NullPointerException) { // falta alguno
        null
    }

    @Synchronized
    override fun save(state: PersistedTimerState) {
        val datos = Properties()
        for ((clave, valor) in mapOf(
            "guardado" to pared(), "reloj" to reloj(), "ciclo" to state.cycles,
            "inicio" to state.startTime, "pausa" to state.pauseTime, "pausado" to state.pauseDuration,
            "contado" to state.lastSavedDuration, "en_marcha" to state.timerRunning,
            "sin_fin" to state.infiniteFocus, "remota" to state.remoteDuration,
        )) datos.setProperty(clave, valor.toString())
        try {
            Files.createDirectories(fichero.absoluteFile.parentFile.toPath())
            // De golpe: un corte no lo deja a medias
            val nuevo = File("${fichero.path}.nuevo")
            nuevo.writer().use { datos.store(it, null) }
            Files.move(nuevo.toPath(), fichero.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            // El temporizador funciona igual; solo no sobreviviría a un reinicio
        }
    }
}
