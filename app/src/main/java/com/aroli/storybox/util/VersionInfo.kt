package com.aroli.storybox.util

import android.content.Context
import android.content.pm.PackageManager
import com.aroli.storybox.data.BACKUP_PARENT_CODE
import com.aroli.storybox.data.DEFAULT_PARENT_CODE

object VersionInfo {
    fun getAppVersion(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0"
        } catch (e: PackageManager.NameNotFoundException) {
            "1.0"
        }
    }

    val RELEASE_NOTES = """
        Version 1.6

        📚 Écouter :
        • Dossier du téléphone ou contenu web (GitHub)
        • Un dossier = un livre, avec sa couverture, ses chapitres cochés et la reprise
        • Formats : mp3, ogg, m4a, m4b, wav
        • Podcasts à choisir un par un et à télécharger (liste modifiable avec podcasts.txt)
        • Filtres livres et podcasts à l'écran

        👪 Réglages parents :
        • Code d'accès (par défaut : $DEFAULT_PARENT_CODE, secours : $BACKUP_PARENT_CODE)
        • Horaires d'écoute et durée maximale par jour
        • Volume maximum et mise en veille
        • Histoires web à choisir, avec filtres par âge, langue et IA
        • Wi-Fi, mode kiosque
    """.trimIndent()
}
