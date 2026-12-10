package com.aroli.storybox.util

import android.content.Context
import android.content.pm.PackageManager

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
        Version 1.1 (09/10/2026)
        
        ✨ Nouveautés :
        • Limite de volume pour protéger l'audition des enfants
        • Volume logarithmique : les petits réglages s'entendent mieux
        • Scripts d'installation améliorés (install.bat et install.sh)
        • Assistant de mise en place du mode kiosque
        • Lancement automatique de l'appli après l'installation
        
        🔧 Améliorations :
        • Réglage du volume à progression quadratique, plus précis
        • Les scripts d'installation proposent le mode kiosque
        • Nouveau curseur « Volume maximum » (10-100 %) dans les réglages parents
        • L'APK et les scripts d'installation sont publiés sur GitHub
        
        📦 Technique :
        • Volume plafonné dans l'appli (indépendant du volume du téléphone)
        • AppSettings.kt : préférence maxVolumePercent
        • PlayerViewModel : formule de volume (pourcent/100)²
        
        ---
        
        Version 1.0 (29/09/2026)
        
        ✨ Fonctions :
        • Mode kiosque avec Device Owner (aucun geste pour en sortir)
        • Menu parent protégé par un code (par défaut : 000000, secours : 568749)
        • Filtre des histoires générées par IA, recommandations selon l'âge
        • Contenu web (GitHub) ou dossier local
        • Une touche sur l'image pour écouter
        • Thème sombre pour le soir
        
        🔧 Réglages :
        • Changer le code parental
        • Afficher ou non les histoires générées par IA
        • Âge de l'enfant pour filtrer le contenu
        • Vider le cache
        
        🎨 Interface :
        • Plein écran en mode kiosque
        • Navigation système inaccessible
        • Grandes zones tactiles pour les enfants
    """.trimIndent()
}

