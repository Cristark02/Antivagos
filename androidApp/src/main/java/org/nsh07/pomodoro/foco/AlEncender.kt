package org.nsh07.pomodoro.foco

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.nsh07.pomodoro.service.TimerService

/**
 * Al encender el móvil, tras el primer desbloqueo, o al actualizar la app. Son dos de los casos en
 * que Android deja arrancar un servicio en primer plano sin abrir la app.
 */
class AlEncender : BroadcastReceiver(), KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val pendiente = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                alArrancar(get(), get(), get()) { servicio(context, TimerService.Actions.RESUME) }
            } catch (e: Exception) {
                Log.e("Foco", "No se puede retomar al encender: ${e.message}")
            } finally {
                pendiente.finish()
            }
        }
    }
}
