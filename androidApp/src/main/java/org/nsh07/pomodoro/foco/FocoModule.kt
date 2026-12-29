package org.nsh07.pomodoro.foco

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module
import org.nsh07.pomodoro.service.TimerManager
import org.nsh07.pomodoro.service.TimerService
import kotlin.random.Random

/** En su propio fichero, fuera de las copias de seguridad: el código es un secreto. */
private class AlmacenAndroid(context: Context) : Almacen, AlmacenPrimerUso {
    private val prefs = context.getSharedPreferences("foco", Context.MODE_PRIVATE)

    override var codigo: String?
        get() = prefs.getString("codigo", null)
        set(value) = prefs.edit { putString("codigo", value) }

    override val id: String = prefs.getString("id", null)
        ?: "movil-%04x".format(Random.nextInt(0x10000)).also { prefs.edit { putString("id", it) } }

    override var rev: Long
        get() = prefs.getLong("rev", 0)
        set(value) = prefs.edit { putLong("rev", value) }

    override var avisosExplicados: Boolean
        get() = prefs.getBoolean("avisos_explicados", false)
        set(value) = prefs.edit { putBoolean("avisos_explicados", value) }

    override var primerUsoVisto: Boolean
        get() = prefs.getBoolean("primer_uso", false)
        set(value) = prefs.edit { putBoolean("primer_uso", value) }
}

private class AlmacenBloqueoAndroid(context: Context) : AlmacenBloqueo, AlmacenApps {
    private val prefs = context.getSharedPreferences("foco", Context.MODE_PRIVATE)

    override var activado: Boolean
        get() = prefs.getBoolean("bloqueo", false)
        set(value) = prefs.edit { putBoolean("bloqueo", value) }

    override var servicios: Set<String>?
        get() = prefs.getStringSet("servicios", null)?.toSet()
        set(value) = prefs.edit { putStringSet("servicios", value) }

    override var appsActivado: Boolean
        get() = prefs.getBoolean("bloqueo_apps", false)
        set(value) = prefs.edit { putBoolean("bloqueo_apps", value) }

    override var apps: Set<String>?
        get() = prefs.getStringSet("apps", null)?.toSet()
        set(value) = prefs.edit { putStringSet("apps", value) }
}

private fun concedido(context: Context, permiso: Permiso): Boolean {
    val (nombre, desde) = when (permiso) {
        Permiso.VPN -> return VpnService.prepare(context) == null
        Permiso.USO -> return puedeVerElUso(context)
        Permiso.ENCIMA -> return Settings.canDrawOverlays(context)
        Permiso.RED_LOCAL -> Manifest.permission.ACCESS_LOCAL_NETWORK to 37
        Permiso.AVISOS -> Manifest.permission.POST_NOTIFICATIONS to 33
    }
    // En versiones anteriores el permiso no existe
    return Build.VERSION.SDK_INT < desde ||
            ContextCompat.checkSelfPermission(context, nombre) == PackageManager.PERMISSION_GRANTED
}

internal fun servicio(context: Context, accion: TimerService.Actions) {
    val intent = Intent(context, TimerService::class.java).setAction(accion.toString())
    try {
        // En marcha no hace falta ascenderlo, que obligaría a poner otra vez el aviso
        if (accion == TimerService.Actions.FOCO_DEJAR || TimerService.isRunning) context.startService(intent)
        else context.startForegroundService(intent)
    } catch (e: Exception) {
        Log.e("Foco", "No se puede avisar al servicio ($accion): ${e.message}")
    }
}

private fun encenderVpn(context: Context): Boolean {
    val intent = Intent(context, BloqueoVpnService::class.java)
    return try {
        context.startForegroundService(intent)
        true
    } catch (_: Exception) {
        // Desde segundo plano puede no dejar; con el temporizador en primer plano, así sí
        try {
            context.startService(intent) != null
        } catch (e: Exception) {
            Log.e("Foco", "No se puede arrancar el bloqueo: ${e.message}")
            false
        }
    }
}

val focoModule = module {
    single<PrimerUso> {
        PrimerUso(AlmacenAndroid(get())) {
            get<Control>().codigo.value != null ||
                    get<Bloqueo>().situacion.value != Situacion.APAGADO
        }
    }
    single<Bloqueo> {
        val context = get<Context>()
        Bloqueo(
            timer = get<TimerManager>(),
            lista = leerLista(context.assets.open("blocklist.json").bufferedReader().use { it.readText() }),
            almacen = AlmacenBloqueoAndroid(context),
            otraVpn = { hayOtraVpn(context) },
            permitido = { concedido(context, Permiso.VPN) },
            encender = { encenderVpn(context) },
        )
    }
    single<BloqueoApps> {
        val context = get<Context>()
        BloqueoApps(
            timer = get<TimerManager>(),
            lista = get<Bloqueo>().lista,
            almacen = AlmacenBloqueoAndroid(context),
            instaladas = { appsInstaladas(context) },
            protegidas = { appsProtegidas(context) },
            concedido = { concedido(context, it) },
            redes = { get<Bloqueo>().elegidos.value },
        )
    }
    single<Distracciones> { Distracciones(get(), get()) }
    single<TapaApps> { TapaApps(get(), get(), get()) }
    single<Control> {
        val context = get<Context>()
        Control(
            timer = get<TimerManager>(),
            almacen = AlmacenAndroid(context),
            concedido = { concedido(context, it) },
            abrir = { RedMulticast(context) },
            escuchar = {
                if (it) servicio(context, TimerService.Actions.FOCO_ESCUCHAR)
                else if (TimerService.isRunning) servicio(context, TimerService.Actions.FOCO_DEJAR)
            },
            alAplicar = { servicio(context, TimerService.Actions.FOCO_APLICAR) },
            ahora = SystemClock::elapsedRealtime,
            ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    }
}
