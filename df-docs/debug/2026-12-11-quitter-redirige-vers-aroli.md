# Suivi d'hypothèses — « Quitter l'application » retombe sur Aroli

**Date :** 2026-12-11
**Symptôme :** en kiosque Device Owner (Redmi 9, MIUI, Android 11), « Quitter l'application » ferme Aroli, qui se rouvre aussitôt comme écran d'accueil, verrouillé.
**Fichiers concernés :** `app/src/main/java/com/aroli/storybox/KioskMode.kt`, `app/src/main/java/com/aroli/storybox/MainActivity.kt`

---

## Chemin d'exécution

```mermaid
flowchart LR
  P[onResume : pinKiosk] --> Q[accueil imposé par le kiosque] --> R[Android attribue le rôle HOME à Aroli]:::suspect
  A[Quitter l'application] --> B[retrait de l'accueil imposé] --> C[fermeture d'Aroli] --> D[Android ouvre le détenteur du rôle HOME]
  R --> D --> E[Aroli, re-verrouillage]
  classDef suspect fill:#ff6b6b
```

## Hypothèses

### H1 — Une préférence d'accueil choisie à la main pointe sur Aroli

- **Mécanisme supposé :** le retrait de l'accueil imposé laisse en place une préférence « toujours Aroli ».
- **Validation :** `cmd package set-home-activity com.miui.home/.launcher.Launcher`, puis « Quitter ».
- **Résultat :** ❌ infirmée comme cause suffisante
- **Preuve :** retour sur Aroli au « Quitter » suivant ; la préférence était repassée sur Aroli sans choix de l'utilisateur.

### H2 — Le kiosque attribue le rôle HOME à Aroli, et le retrait ne le rend pas

- **Mécanisme supposé :** `addPersistentPreferredActivity` fait basculer le rôle `android.app.role.HOME` sur Aroli ; `clearPackagePersistentPreferredActivities` ne le remet pas sur MIUI.
- **Validation :** `dumpsys role`, `dumpsys package preferred-activities`, logcat.
- **Résultat :** ✅ confirmée ; correctif testé sur le téléphone
- **Preuve :** `role.HOME holders=com.aroli.storybox` ; préférence mise sur MIUI revenue sur Aroli ; à chaque « Quitter », `START … cat=HOME cmp=com.aroli.storybox/.MainActivity from uid 0`.

---

## Cause confirmée

**Hypothèse :** H2
**Mécanisme :** le rôle HOME reste à Aroli après le retrait de l'accueil imposé, donc Android rouvre Aroli.
**Fix appliqué (`KioskMode.kt`, `AndroidManifest.xml`) :** en quittant, imposer un instant l'autre lanceur comme accueil (le rôle HOME le suit), retirer cette contrainte, puis ouvrir ce lanceur. `<queries>` HOME ajouté pour qu'Android 11 le rende visible.
**Vérification :** « Quitter l'application » arrive sur MIUI (testé à la main). « Retirer le mode kiosque », qui passe par la même fonction, n'a pas été testé.

## Dépannage de l'ancienne version

Pour sortir d'une version sans le correctif : menu parent ouvert et écran allumé, `adb shell cmd package set-home-activity com.miui.home/.launcher.Launcher`, puis « Quitter ».
