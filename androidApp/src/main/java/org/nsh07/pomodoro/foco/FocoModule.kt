package org.nsh07.pomodoro.foco

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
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
private class AlmacenAndroid(context: Context) : Almacen {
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
}

private fun concedido(context: Context, permiso: Permiso): Boolean {
    val (nombre, desde) = when (permiso) {
        Permiso.RED_LOCAL -> Manifest.permission.ACCESS_LOCAL_NETWORK to 37
        Permiso.AVISOS -> Manifest.permission.POST_NOTIFICATIONS to 33
    }
    // En versiones anteriores el permiso no existe
    return Build.VERSION.SDK_INT < desde ||
            ContextCompat.checkSelfPermission(context, nombre) == PackageManager.PERMISSION_GRANTED
}

private fun servicio(context: Context, accion: TimerService.Actions) {
    val intent = Intent(context, TimerService::class.java).setAction(accion.toString())
    try {
        if (accion == TimerService.Actions.FOCO_DEJAR) context.startService(intent)
        else context.startForegroundService(intent)
    } catch (e: Exception) {
        Log.e("Foco", "No se puede avisar al servicio ($accion): ${e.message}")
    }
}

val focoModule = module {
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
