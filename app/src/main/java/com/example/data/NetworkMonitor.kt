package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.ads.RoyalAdsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real-time internet connectivity monitor.
 * Enforces online-only access: requires active transport + NET_CAPABILITY_INTERNET + NET_CAPABILITY_VALIDATED
 * (or verified HTTP 204 reachability on manual retry).
 */
class NetworkMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentNetworkOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    @Volatile
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val valid = hasValidInternet(networkCapabilities)
            updateOnlineState(valid)
        }

        override fun onLost(network: Network) {
            refreshState()
        }

        override fun onUnavailable() {
            updateOnlineState(false)
        }
    }

    fun start() {
        if (registered) return
        registered = true
        refreshState()
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            try {
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(req, callback)
            } catch (_: Exception) {
                updateOnlineState(false)
            }
        }
    }

    fun stop() {
        if (!registered) return
        registered = false
        try {
            cm.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    fun refreshState(): Boolean {
        val online = checkCurrentNetworkOnline()
        updateOnlineState(online)
        return online
    }

    suspend fun verifyInternetNow(): Boolean = withContext(Dispatchers.IO) {
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            updateOnlineState(false)
            return@withContext false
        }
        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
            updateOnlineState(true)
            return@withContext true
        }
        val reachable = try {
            val conn = (URL("https://clients3.google.com/generate_204").openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                instanceFollowRedirects = false
                useCaches = false
            }
            val code = conn.responseCode
            conn.disconnect()
            code == 204 || code in 200..299
        } catch (_: Exception) {
            false
        }
        updateOnlineState(reachable)
        reachable
    }

    private fun checkCurrentNetworkOnline(): Boolean {
        return try {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            hasValidInternet(caps)
        } catch (_: Exception) {
            false
        }
    }

    private fun hasValidInternet(caps: NetworkCapabilities): Boolean {
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return hasTransport &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun updateOnlineState(online: Boolean) {
        val prev = _isOnline.value
        _isOnline.value = online
        if (online && !prev) {
            RoyalAdsManager.onNetworkAvailable(appContext)
        }
    }
}
