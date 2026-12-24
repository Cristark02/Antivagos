package org.nsh07.pomodoro.foco

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.ContextCompat

/**
 * Atiende la red hasta que se cancele, avisando al [control] cuando se enciende la pantalla o
 * cambia la red.
 */
suspend fun escuchar(context: Context, control: Control) {
    val pantalla = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = control.pantallaEncendida()
    }
    val redes = mutableSetOf<Network>() // los avisos llegan todos en el mismo hilo
    val cambios = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            redes += network
            control.cambioDeRed(true)
        }

        override fun onLost(network: Network) {
            redes -= network
            control.cambioDeRed(redes.isNotEmpty())
        }
    }
    val conectividad = context.getSystemService(ConnectivityManager::class.java)
    ContextCompat.registerReceiver(
        context, pantalla, IntentFilter(Intent.ACTION_SCREEN_ON),
        ContextCompat.RECEIVER_NOT_EXPORTED
    )
    try {
        conectividad.registerNetworkCallback(
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .build(),
            cambios
        )
        try {
            control.servirRed()
        } finally {
            conectividad.unregisterNetworkCallback(cambios)
        }
    } finally {
        context.unregisterReceiver(pantalla)
    }
}
