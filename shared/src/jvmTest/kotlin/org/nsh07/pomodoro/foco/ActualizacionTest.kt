package org.nsh07.pomodoro.foco

import androidx.compose.ui.graphics.Color
import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.nsh07.pomodoro.data.AppDatabase
import org.nsh07.pomodoro.data.AppPreferenceRepository
import org.nsh07.pomodoro.data.AppTopicRepository
import org.nsh07.pomodoro.data.StateRepository
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** De la 2.0.1, que se llamaba de otra manera, a esta: no se pierde nada. */
class ActualizacionTest {
    private val carpeta: Path = Files.createTempDirectory("antivagos-actualizar")

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun limpiar() = carpeta.deleteRecursively()

    @Test
    fun `las estadisticas y los ajustes de la version anterior siguen ahi`(): Unit = runBlocking {
        val fichero = carpeta.resolve("antes.db")
        // La base de datos tal como la crea el esquema de la 2.0.1
        MigrationTestHelper(
            schemaDirectoryPath = Path.of(System.getProperty("room.schemaDir")),
            databasePath = fichero,
            driver = BundledSQLiteDriver(),
            databaseClass = AppDatabase::class
        ).createDatabase(3).use { db ->
            db.execSQL(
                "INSERT INTO topic (id, name, shape, color, focusTime, shortBreakTime, longBreakTime, " +
                        "sessionLength, autostartNextSession, dndEnabled) " +
                        "VALUES (1, 'Estudio', 'CIRCLE', 0, 3000000, 600000, 1200000, 3, 1, 0)"
            )
            db.execSQL(
                "INSERT INTO stat (date, topicId, focusTimeQ1, focusTimeQ2, focusTimeQ3, focusTimeQ4, breakTime) " +
                        "VALUES ('2026-12-01', 1, 1000, 2000, 3000, 4000, 500)"
            )
            db.execSQL("INSERT INTO string_preference (key, value) VALUES ('theme', 'dark')")
            db.execSQL("INSERT INTO boolean_preference (key, value) VALUES ('black_theme', 1)")
        }

        val base = Room.databaseBuilder<AppDatabase>(name = fichero.toString())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val preferencias = AppPreferenceRepository(base.preferenceDao(), Dispatchers.IO)
            preferencias.saveColorPreference("color_scheme", Color.White)
            val temas = AppTopicRepository(base.topicDao(), Dispatchers.IO)
            val estado = StateRepository(preferencias, temas)
            withTimeout(5_000) { estado.topicLoaded.first { it } }

            val ajustes = estado.settingsState.value
            assertEquals("dark", ajustes.theme)
            assertTrue(ajustes.blackTheme)
            val tema = temas.getTopicById(1)!!
            assertEquals("Estudio" to 3_000_000L, tema.name to tema.focusTime)
            assertEquals(3, tema.sessionLength)
            assertEquals(10_000L, base.statDao().getAllTimeTotalFocusTime().first())
        } finally {
            base.close()
        }
    }

    /**
     * El emparejamiento, los servicios y las apps van en SharedPreferences, que aquí no hay: se
     * comprueba que se guardan con los nombres de la 2.0.1. En un móvil se ve al instalar encima.
     */
    @Test
    fun `la app y sus datos guardados se llaman igual por dentro`() {
        val modulo = File("../androidApp/src/main/java/org/nsh07/pomodoro/foco/FocoModule.kt").readText()
        assertEquals(
            listOf("foco", "foco"),
            Regex("""getSharedPreferences\("(\w+)"""").findAll(modulo).map { it.groupValues[1] }.toList()
        )
        val claves = Regex("""prefs\.get\w+\("(\w+)"""").findAll(modulo).map { it.groupValues[1] }.toSet()
        assertEquals(
            setOf(
                "codigo", "id", "rev", "avisos_explicados", "primer_uso",
                "bloqueo", "servicios", "bloqueo_apps", "apps"
            ), claves
        )
        for (clave in claves) assertTrue(Regex("""prefs\.edit \{ put\w+\("$clave"""").containsMatchIn(modulo), clave)
        assertTrue("applicationId = \"app.foco.pomodoro\"" in File("../androidApp/build.gradle.kts").readText())
        assertTrue(Regex("""DATABASE_NAME"\s*,\s*"app_database"""").containsMatchIn(File("build.gradle.kts").readText()))
    }
}
