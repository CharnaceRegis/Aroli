# Aroli

Une boîte à histoires pour enfant : un vieux téléphone Android transformé en lecteur d'histoires et de podcasts, verrouillé en mode kiosque. Android 7 minimum.

## Ce que voit l'enfant

- Une bande de couvertures, en paysage : toucher pour écouter, retoucher pour mettre en pause.
- Des livres (un dossier de chapitres) et des podcasts, avec un filtre pour chaque sorte.
- Une reprise là où il s'était arrêté.

## Ce que règle le parent

Le menu parent s'ouvre par la roue dentée, avec un code à 6 chiffres. Le code par défaut est `000000` : **à changer avant de donner le téléphone**. Un code de secours est défini dans `data/AppSettings.kt`.

On y règle le dossier des histoires, les podcasts affichés, les plages d'écoute et la durée par jour, le volume maximal, la mise en veille, le Wi-Fi et la sortie du kiosque.

## Les histoires

Choisir un dossier du téléphone dans le menu parent, par exemple `Documents/aroli`.

```
Documents/aroli/
├── podcasts.txt           (facultatif)
├── Une histoire.mp3
├── Une histoire.jpg       (couverture : même nom que le fichier)
└── Un livre/
    ├── cover.jpg          (ou folder.jpg, sinon la première image)
    ├── 01 - Départ.mp3
    └── 02 - Retour.mp3
```

- Audio : `mp3`, `ogg`, `m4a`, `m4b`, `wav`. Images : `jpg`, `jpeg`, `png`.
- Les chapitres se suivent dans l'ordre des noms.

Un mode **Web** existe aussi (histoires téléchargées depuis une adresse HTTPS, outils dans `content/`). Il est à revoir.

## Les podcasts

Désactivés par défaut : aucune requête réseau tant que le parent ne les a pas activés. Les émissions fournies sont des podcasts jeunesse, surtout de Radio France, pour un usage familial. Un épisode s'écoute en ligne ou se télécharge pour l'écoute hors ligne.

Pour choisir ses propres flux, poser un fichier `podcasts.txt` à la racine du dossier : une adresse `https` par ligne, 30 au maximum, le reste est ignoré. Cette liste **remplace** les émissions fournies.

## Construire

JDK 17 et SDK Android.

```bash
sh ./gradlew testDebugUnitTest assembleDebug lintDebug
```

L'APK est dans `app/build/outputs/apk/debug/app-debug.apk`.

Les mises à jour doivent être signées avec la même clé que la première installation : sauvegarder `~/.android/debug.keystore`.

## Installer

Avec le débogage USB activé :

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Certains Xiaomi refusent cette commande. Copier alors l'APK, puis l'ouvrir depuis le téléphone :

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/aroli.apk
```

## Verrouiller en kiosque

Sans cette étape, Aroli demande un simple épinglage d'écran, que l'enfant peut défaire.

Android n'accepte le mode « propriétaire de l'appareil » que sur un téléphone **sans aucun compte** (au besoin, après une réinitialisation d'usine).

```bash
adb shell dpm set-device-owner com.aroli.storybox/.AdminReceiver
```

Aroli devient alors l'écran d'accueil. Pour revenir à un téléphone normal : menu parent, « Retirer le mode kiosque ».

## Licence et origine

[GPL v3](LICENSE). Projet d'origine : [gougoul88/Aroli](https://github.com/gougoul88/Aroli).
