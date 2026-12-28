package org.nsh07.pomodoro.foco

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import org.koin.android.ext.android.inject
import org.nsh07.pomodoro.R
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlin.concurrent.thread

// Direcciones de documentación (RFC 5737): ninguna red de verdad las usa
private const val DIRECCION = "192.0.2.1"
private const val DNS_VIRTUAL = "192.0.2.2"

private const val AVISO = 2 // el 1 es el del temporizador
private const val CANAL = "bloqueo"
private const val MAX_PENDIENTES = 256

private fun esNuestra(propiedades: LinkProperties?) =
    propiedades?.linkAddresses.orEmpty().any { it.address.hostAddress == DIRECCION }

/** Si hay una VPN que no es la de Foco. */
fun hayOtraVpn(context: Context): Boolean {
    val conectividad = context.getSystemService(ConnectivityManager::class.java)
    @Suppress("DEPRECATION") // la alternativa son avisos continuos, y solo hace falta mirarlo a veces
    return conectividad.allNetworks.any {
        conectividad.getNetworkCapabilities(it)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true &&
                !esNuestra(conectividad.getLinkProperties(it))
    }
}

/**
 * La VPN local: solo pasan por ella las consultas DNS, porque su única ruta es su propio DNS. Vive
 * mientras [Bloqueo.dominios] tenga algo que bloquear.
 */
class BloqueoVpnService : VpnService() {
    private val bloqueo: Bloqueo by inject()
    private val conectividad by lazy { getSystemService(ConnectivityManager::class.java) }
    private val dnsDeLaRed = DnsDeLaRed()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var seguimiento: Job? = null
    private var tunel: Tunel? = null
    private var ultimoArranque = 0

    override fun onCreate() {
        super.onCreate()
        conectividad.activeNetwork?.let { red ->
            conectividad.getLinkProperties(red)?.let { dnsDeLaRed.onLinkPropertiesChanged(red, it) }
        }
        conectividad.registerDefaultNetworkCallback(dnsDeLaRed)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ultimoArranque = startId
        try {
            ServiceCompat.startForeground(
                this, AVISO, aviso(),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
                else 0
            )
        } catch (_: Exception) {
            // Sin primer plano también vale: Android mantiene el servicio mientras la VPN esté abierta
        }
        aplicar(bloqueo.dominios.value)
        if (seguimiento == null) seguimiento = ambito.launch { bloqueo.dominios.collect(::aplicar) }
        return START_NOT_STICKY
    }

    /** Puede llegar en cualquier hilo, con la VPN ya apagada. */
    override fun onRevoke() = bloqueo.retirada()

    override fun onDestroy() {
        ambito.cancel()
        tunel?.cerrar()
        conectividad.unregisterNetworkCallback(dnsDeLaRed)
        super.onDestroy()
    }

    private fun aplicar(dominios: Set<String>?) {
        if (dominios == null) {
            tunel?.cerrar()
            tunel = null
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(ultimoArranque) // si hay otro arranque en camino, no se para
        } else if (tunel == null) {
            val abierto = try {
                abrir()
            } catch (_: Exception) {
                null
            }
            if (abierto == null) return bloqueo.fallo()
            tunel = Tunel(
                abierto,
                FiltroDns(dominios, Reenviador({ dnsDeLaRed.servidores }, ::sacarDeLaVpn)),
                alMorir = bloqueo::retirada
            )
        }
    }

    // Sin allowBypass: así Android corta las conexiones que las apps ya tuvieran abiertas
    private fun abrir(): ParcelFileDescriptor? = Builder()
        .setSession("Antivagos")
        .addAddress(DIRECCION, 32)
        .addDnsServer(DNS_VIRTUAL)
        .addRoute(DNS_VIRTUAL, 32)
        // Lo demás sigue por la red de siempre, también por IPv6
        .allowFamily(OsConstants.AF_INET)
        .allowFamily(OsConstants.AF_INET6)
        .addDisallowedApplication(packageName) // Antivagos sigue viendo la red de verdad
        .setConfigureIntent(abrirApp())
        .apply { if (Build.VERSION.SDK_INT >= 29) setMetered(false) }
        .establish()

    private fun sacarDeLaVpn(socket: DatagramSocket): Boolean {
        val red = dnsDeLaRed.red ?: return false
        if (!protect(socket)) return false
        red.bindSocket(socket)
        return true
    }

    private fun abrirApp() = PendingIntent.getActivity(
        this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE
    )

    private fun aviso(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, getString(R.string.foco_canal_bloqueo), NotificationManager.IMPORTANCE_LOW)
        )
        val elegidos = bloqueo.elegidos.value
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.tomato_logo_notification)
            .setContentTitle(getString(R.string.foco_bloqueo_activo))
            .setContentText(
                bloqueo.lista.filter { it.id in elegidos }.joinToString { it.nombre }
            )
            .setContentIntent(abrirApp())
            .setOngoing(true)
            .setSilent(true)
            .build()
    }
}

/** Los DNS de la red que usa el móvil en cada momento. */
private class DnsDeLaRed : ConnectivityManager.NetworkCallback() {
    @Volatile
    var red: Network? = null
        private set

    @Volatile
    var servidores = emptyList<InetSocketAddress>()
        private set

    override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
        if (esNuestra(linkProperties)) return
        servidores = linkProperties.dnsServers
            .sortedBy { it.isLinkLocalAddress } // los que dependen de la interfaz, al final
            .map { InetSocketAddress(it, 53) }
        red = network
    }

    override fun onLost(network: Network) {
        if (network != red) return
        red = null
        servidores = emptyList()
    }
}

/**
 * Atiende la interfaz de la VPN en su propio hilo hasta [cerrar].
 *
 * @param alMorir si la interfaz deja de funcionar sola
 */
private class Tunel(
    private val interfaz: ParcelFileDescriptor,
    private val filtro: FiltroDns,
    private val alMorir: () -> Unit,
) {
    private val cerrojo = Any()
    private var cerrado = false
    private val aviso = Os.pipe() // despierta a poll al cerrar
    private val trabajos = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(32))
    private val huecos = Semaphore(MAX_PENDIENTES)

    init {
        thread(name = "foco-dns") {
            try {
                leer()
            } catch (_: Exception) {
            }
            val solo = synchronized(cerrojo) { !cerrado.also { cerrado = true } }
            trabajos.cancel()
            interfaz.close()
            aviso.forEach { Os.close(it) }
            if (solo) alMorir()
        }
    }

    fun cerrar() = synchronized(cerrojo) {
        if (cerrado) return
        cerrado = true
        Os.write(aviso[1], byteArrayOf(0), 0, 1)
        Unit
    }

    private fun leer() {
        val buffer = ByteArray(32_767)
        val esperas = arrayOf(interfaz.fileDescriptor, aviso[0]).map { descriptor ->
            StructPollfd().apply {
                fd = descriptor
                events = OsConstants.POLLIN.toShort()
            }
        }.toTypedArray()
        while (true) {
            val leidos = try {
                Os.poll(esperas, -1)
                if (esperas[1].revents.toInt() != 0) return
                Os.read(interfaz.fileDescriptor, buffer, 0, buffer.size)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) continue
                return
            }
            if (leidos <= 0) return
            // Si hay demasiadas esperando a la red, se pierde: quien preguntó lo repite
            if (!huecos.tryAcquire()) continue
            val paquete = buffer.copyOf(leidos)
            trabajos.launch {
                try {
                    filtro.atender(paquete)?.let(::escribir)
                } catch (_: Exception) {
                } finally {
                    huecos.release()
                }
            }
        }
    }

    private fun escribir(paquete: ByteArray) = synchronized(cerrojo) {
        if (!cerrado) Os.write(interfaz.fileDescriptor, paquete, 0, paquete.size)
    }
}
