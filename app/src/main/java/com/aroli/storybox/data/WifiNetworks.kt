@file:Suppress("DEPRECATION") // L'API de configuration reste la seule ouverte à un Device Owner.

package com.aroli.storybox.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.location.LocationManager
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.Build
import com.aroli.storybox.AdminReceiver
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

data class WifiNetwork(val ssid: String, val level: Int, val secured: Boolean)

data class ScannedNetwork(val ssid: String, val level: Int, val capabilities: String)

/** true = WPA/WPA2 personnel, false = ouvert, null = non pris en charge (Enterprise, WPA3 seul, WEP…). */
private fun securedOrNull(capabilities: String): Boolean? = when {
    "EAP" in capabilities -> null
    "PSK" in capabilities -> true
    listOf("WPA", "RSN", "WEP", "SAE", "OWE", "WAPI").any { it in capabilities } -> null
    else -> false
}

/** Un réseau ouvert reste distinct d'un réseau protégé de même nom. */
fun visibleNetworks(scanned: List<ScannedNetwork>): List<WifiNetwork> =
    scanned
        .filter { it.ssid.isNotBlank() }
        .mapNotNull { scan -> securedOrNull(scan.capabilities)?.let { WifiNetwork(scan.ssid, scan.level, it) } }
        .sortedByDescending { it.level }
        .distinctBy { it.ssid to it.secured }

/** Rend au parent le choix de la permission avant de renoncer au Device Owner. */
fun releaseWifiLocationPermission(context: Context) {
    val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: returnessai tip top
    if (!dpm.isDeviceOwnerApp(context.packageName)) return
    dpm.setPermissionGrantState(
        ComponentName(context, AdminReceiver::class.java),
        context.packageName,
        Manifest.permission.ACCESS_FINE_LOCATION,
        DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT,
    )
}

/** Liste et connexion Wi-Fi. Ne fonctionne qu'en Device Owner : vérifier [isDeviceOwner] avant tout. */
@SuppressLint("MissingPermission") // Accordée par le Device Owner dans open().
class WifiController(private val context: Context) {
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val admin = ComponentName(context, AdminReceiver::class.java)
    private var locationWasOff = false

    val isDeviceOwner: Boolean get() = dpm.isDeviceOwnerApp(context.packageName)

    /** Allume le Wi-Fi et la localisation (sans elle, Android rend une liste vide). */
    fun open() {
        if (!isDeviceOwner) return
        dpm.setPermissionGrantState(
            admin,
            context.packageName,
            Manifest.permission.ACCESS_FINE_LOCATION,
            DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED,
        )
        // ponytail: avant Android 11 le Device Owner n'a pas cette API, la localisation doit déjà être active.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            locationWasOff = !context.getSystemService(LocationManager::class.java).isLocationEnabled
            if (locationWasOff) dpm.setLocationEnabled(admin, true)
        }
        wifi.isWifiEnabled = true
    }

    fun close() {
        if (locationWasOff && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && isDeviceOwner) {
            dpm.setLocationEnabled(admin, false)
        }
    }

    fun scan(): List<WifiNetwork> {
        wifi.startScan()
        return visibleNetworks(wifi.scanResults.map { ScannedNetwork(it.SSID, it.level, it.capabilities) })
    }

    fun isSaved(network: WifiNetwork): Boolean = saved(network) != null

    fun isConnectedTo(network: WifiNetwork): Boolean = wifi.connectionInfo.let {
        it.supplicantState == SupplicantState.COMPLETED && it.ssid == quoted(network.ssid)
    }

    /**
     * Se connecte et attend le résultat. [password] null : réseau ouvert ou déjà enregistré.
     * Sur échec ou annulation, l'entrée ajoutée est retirée et le réseau précédent repris.
     */
    suspend fun connect(network: WifiNetwork, password: String?): Boolean {
        val existing = saved(network)
        val previousId = wifi.connectionInfo.networkId
        val id = if (existing != null && password == null) {
            existing.networkId
        } else {
            val config = WifiConfiguration().apply {
                SSID = quoted(network.ssid)
                if (password == null) {
                    allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                } else {
                    // 64 caractères hexadécimaux : clé brute, sans guillemets.
                    preSharedKey = if (password.length == 64) password else quoted(password)
                }
            }
            // ponytail: Android ne rend pas l'ancien mot de passe, donc pas de retour en arrière après
            // updateNetwork. L'écran ne le redemande qu'après un échec du mot de passe enregistré.
            if (existing == null) {
                wifi.addNetwork(config)
            } else {
                config.networkId = existing.networkId
                wifi.updateNetwork(config)
            }
        }
        if (id == -1) return false

        var connected = false
        try {
            wifi.enableNetwork(id, true)
            wifi.reconnect()
            connected = withTimeoutOrNull(CONNECT_TIMEOUT_MS) {
                while (wifi.connectionInfo.let { it.networkId != id || it.supplicantState != SupplicantState.COMPLETED }) {
                    delay(500)
                }
                true
            } == true
        } finally {
            if (!connected) {
                if (existing == null) wifi.removeNetwork(id)
                if (previousId != -1 && previousId != id) wifi.enableNetwork(previousId, true)
            }
            // enableNetwork(id, true) a désactivé les autres réseaux enregistrés.
            wifi.configuredNetworks.forEach { if (connected || it.networkId != id) wifi.enableNetwork(it.networkId, false) }
            wifi.reconnect()
        }
        return connected
    }

    private fun saved(network: WifiNetwork): WifiConfiguration? = wifi.configuredNetworks.firstOrNull {
        it.SSID == quoted(network.ssid) &&
            it.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.WPA_PSK) == network.secured
    }

    private fun quoted(value: String) = "\"$value\""

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000L
    }
}
