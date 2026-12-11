package com.aroli.storybox

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager
import com.aroli.storybox.data.releaseWifiLocationPermission
import kotlinx.coroutines.delay

/** Épingle l'appli à l'écran : sans retour possible si Device Owner, simple épinglage Android sinon. */
fun Activity.pinKiosk() {
    applyDeviceOwnerLockTaskConfigIfEnrolled()
    try {
        // Self-service screen pinning (no Device Owner needed) - accepted trade-off if unavailable/declined.
        startLockTask()
    } catch (e: IllegalArgumentException) {
        // Not eligible for lock task mode on this device/build - ignored.
    }
}

/** « Quitter l'application » du menu parent. Le Device Owner reste en place. */
suspend fun Activity.quitKiosk() {
    // Sinon Android relance aussitôt Aroli, imposé comme écran d'accueil.
    releaseHomeIfDeviceOwner()
    try {
        stopLockTask()
    } catch (e: IllegalArgumentException) {
        // Was not pinned - nothing to undo.
    }
    delay(200)  // Brief delay to ensure stopLockTask completes before finishing.
    finishAndRemoveTask()
}

fun Activity.isDeviceOwner(): Boolean =
    getSystemService(DevicePolicyManager::class.java)?.isDeviceOwnerApp(packageName) == true

/** Renonce au Device Owner : sans cela, seule une réinitialisation d'usine libère le téléphone. */
@Suppress("DEPRECATION")
fun Activity.removeDeviceOwner() {
    val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
    if (!dpm.isDeviceOwnerApp(packageName)) return
    releaseWifiLocationPermission(this)
    releaseHomeIfDeviceOwner()
    dpm.clearUserRestriction(ComponentName(this, AdminReceiver::class.java), UserManager.DISALLOW_SAFE_BOOT)
    try {
        stopLockTask()
    } catch (e: RuntimeException) {
        // Pas épinglé, ou refus du système : cela ne doit pas empêcher de renoncer.
    }
    dpm.clearDeviceOwnerApp(packageName)
}

/**
 * If Aroli has been enrolled as Device Owner (dpm set-device-owner or QR provisioning - see AdminReceiver),
 * whitelist itself for lock task mode and hide the system unpin gesture entirely. No-op otherwise.
 */
private fun Activity.applyDeviceOwnerLockTaskConfigIfEnrolled() {
    val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
    if (!dpm.isDeviceOwnerApp(packageName)) return
    val admin = ComponentName(this, AdminReceiver::class.java)
    dpm.setLockTaskPackages(admin, arrayOf(packageName))
    // Le mode sans échec désactive les applis installées, donc le kiosque.
    dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
    // setLockTaskFeatures n'existe qu'à partir d'API 28 ; avant, le lock task masque déjà tout.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // Seul le menu d'extinction reste accessible : ni accueil, ni notifications, ni récentes.
        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
    }
    // Impose Aroli comme écran d'accueil : c'est ce qui le lance au démarrage.
    val home = IntentFilter(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        addCategory(Intent.CATEGORY_DEFAULT)
    }
    dpm.addPersistentPreferredActivity(admin, home, ComponentName(this, MainActivity::class.java))
}

private fun Activity.releaseHomeIfDeviceOwner() {
    val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
    if (!dpm.isDeviceOwnerApp(packageName)) return
    dpm.clearPackagePersistentPreferredActivities(ComponentName(this, AdminReceiver::class.java), packageName)
}
