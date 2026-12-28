package org.nsh07.pomodoro.foco

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nsh07.pomodoro.R
import org.nsh07.pomodoro.data.StateRepository
import org.nsh07.pomodoro.utils.millisecondsToStr

private const val CADA = 400L

internal fun puedeVerElUso(context: Context): Boolean {
    val permisos = context.getSystemService(AppOpsManager::class.java)
    val modo = if (Build.VERSION.SDK_INT >= 29) permisos.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
    ) else @Suppress("DEPRECATION") permisos.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
    )
    return modo == AppOpsManager.MODE_ALLOWED
}

private fun abren(context: Context, intent: Intent) =
    context.packageManager.queryIntentActivities(intent, 0)

private fun inicios(context: Context): Set<String> =
    abren(context, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        .map { it.activityInfo.packageName }.toSet()

private fun ajustes(context: Context): Set<String> =
    abren(context, Intent(Settings.ACTION_SETTINGS)).map { it.activityInfo.packageName }.toSet() +
            "com.android.settings"

/** Lo que nunca se tapa: hace falta para una urgencia o para arreglar algo. */
internal fun appsProtegidas(context: Context): Set<String> = buildSet {
    add(context.packageName)
    addAll(inicios(context))
    addAll(ajustes(context))
    context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
    Telephony.Sms.getDefaultSmsPackage(context)?.let(::add)
    addAll(listOf("android", "com.android.systemui", "com.android.phone", "com.android.server.telecom"))
}

internal fun appsInstaladas(context: Context): List<App> =
    abren(context, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .map { App(it.packageName, it.loadLabel(context.packageManager).toString()) }

/**
 * Mientras [BloqueoApps.tapar] tenga algo, mira qué app está delante y, si es una de ellas, le pone
 * encima la pantalla de Foco y va al inicio. Con la pantalla apagada no mira nada.
 *
 * Qué apps se usan solo está en memoria y no se registra: ver foco/docs/permisos.md.
 */
class TapaApps(
    private val context: Context,
    private val apps: BloqueoApps,
    private val estado: StateRepository,
) {
    private val ventanas = context.getSystemService(WindowManager::class.java)
    private val uso = context.getSystemService(UsageStatsManager::class.java)
    private var tapa: Tapa? = null

    /** @param ambito en el hilo principal, que es el de las ventanas */
    fun arrancar(ambito: CoroutineScope) = ambito.launch {
        apps.tapar.map { it != null }.distinctUntilChanged().collectLatest { hay ->
            quitar()
            if (hay) vigilar()
        }
    }

    private suspend fun vigilar() {
        // Los ajustes tienen un inicio de reserva, que no cuenta
        val vigia = Vigia(withContext(Dispatchers.Default) { inicios(context) - ajustes(context) })
        val lector = LectorDeEventos()
        pantallaEncendida().collectLatest { encendida ->
            if (!encendida) {
                vigia.mirar(emptyList(), null, false, System.currentTimeMillis())
                quitar()
                return@collectLatest
            }
            while (true) {
                val eventos = withContext(Dispatchers.Default) {
                    if (apps.falta() != null) apps.comprobar() // lo han quitado a medio foco
                    leer(lector)
                }
                val fuera = vigia.mirar(eventos, apps.tapar.value, true, System.currentTimeMillis())
                if (vigia.tapada) poner(vigia) else quitar()
                if (fuera) irAlInicio()
                delay(CADA)
            }
        }
    }

    private fun leer(lector: LectorDeEventos): List<EventoApp> {
        val ahora = System.currentTimeMillis()
        val leidos = mutableListOf<EventoApp>()
        try {
            // Es null con el móvil sin desbloquear tras encenderlo
            val eventos = uso.queryEvents(lector.desde(ahora), ahora + 1) ?: return emptyList()
            val e = UsageEvents.Event()
            while (eventos.getNextEvent(e)) {
                @SuppressLint("InlinedApi")
                val tipo = when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> EventoApp.Tipo.USA
                    UsageEvents.Event.ACTIVITY_PAUSED -> EventoApp.Tipo.DEJA
                    UsageEvents.Event.ACTIVITY_STOPPED -> EventoApp.Tipo.OCULTA
                    else -> continue
                }
                leidos += EventoApp(e.packageName ?: continue, e.className.orEmpty(), tipo, e.timeStamp)
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return lector.nuevos(leidos)
    }

    private fun pantallaEncendida() = callbackFlow {
        val receptor = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent.action == Intent.ACTION_SCREEN_ON)
            }
        }
        context.registerReceiver(receptor, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
        trySend(context.getSystemService(PowerManager::class.java).isInteractive)
        awaitClose { context.unregisterReceiver(receptor) }
    }.conflate().distinctUntilChanged()

    private fun irAlInicio() = try {
        context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Log.e("Foco", "No se puede ir al inicio: ${e.javaClass.simpleName}")
        Unit
    }

    private fun poner(vigia: Vigia) {
        val puesta = tapa ?: Tapa(context) {
            vigia.destapar()
            quitar()
            irAlInicio()
        }.also {
            try {
                ventanas.addView(it, it.parametros())
                tapa = it
            } catch (e: Exception) { // han quitado el permiso en este instante
                Log.e("Foco", "No se puede tapar: ${e.javaClass.simpleName}")
                return
            }
        }
        val sesion = estado.timerState.value
        val quedan = millisecondsToStr(estado.time.value.coerceAtLeast(0))
        puesta.actualizar(
            app = vigia.culpable?.let(::nombre).orEmpty(),
            tiempo = when {
                sesion.infiniteFocus -> ""
                sesion.timerRunning -> context.getString(R.string.foco_tapada_quedan, quedan)
                else -> context.getString(R.string.foco_tapada_pausa, quedan)
            }
        )
    }

    private fun quitar() {
        tapa?.let(ventanas::removeView)
        tapa = null
    }

    private fun nombre(paquete: String) = try {
        context.packageManager.run { getApplicationInfo(paquete, 0).loadLabel(this).toString() }
    } catch (_: PackageManager.NameNotFoundException) {
        paquete
    }
}

/** La pantalla que se pone encima. Sin Compose: fuera de una actividad necesitaría mucho más. */
@SuppressLint("ViewConstructor")
private class Tapa(context: Context, alPulsar: () -> Unit) : LinearLayout(context) {
    private val tiempo = linea(22f)
    private val texto = linea(16f)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(Color.rgb(16, 24, 48))
        val margen = (32 * resources.displayMetrics.density).toInt()
        setPadding(margen, margen, margen, margen)
        addView(linea(32f).apply { setText(R.string.foco_tapada_titulo) })
        addView(tiempo)
        addView(texto)
        addView(Button(context).apply {
            setText(R.string.foco_tapada_boton)
            setOnClickListener { alPulsar() }
        }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = margen
        })
    }

    private fun linea(tamano: Float) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, tamano)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (12 * resources.displayMetrics.density).toInt())
    }

    fun actualizar(app: String, tiempo: String) {
        this.tiempo.poner(tiempo)
        texto.poner(context.getString(R.string.foco_tapada_texto, app))
    }

    private fun TextView.poner(nuevo: String) {
        visibility = if (nuevo.isEmpty()) View.GONE else View.VISIBLE
        if (text.toString() != nuevo) text = nuevo
    }

    fun parametros() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Sin teclado, para no quitárselo a nadie; los toques sí se quedan aquí
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.OPAQUE
    ).apply {
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode =
            if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }
}
