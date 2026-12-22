<p align="center">
  <img src="app/src/main/res/drawable-nodpi/icon_appli.jpg" alt="Aroli, le petit renard de la boîte à histoires" width="220">
</p>

# Aroli

Une boîte à histoires pour enfant : un vieux téléphone Android transformé en lecteur d'histoires et de podcasts, verrouillé en mode kiosque. Android 7 minimum.

## Ce que voit l'enfant

- Une bande de pochettes, en paysage : toucher pour écouter, retoucher pour mettre en pause.
- Des livres (un dossier de chapitres) et des podcasts, avec un médaillon de filtre pour chaque sorte.
- Une reprise là où il s'était arrêté.
- Une **bibliothèque**, avec un onglet Livres et un onglet Podcasts : il y choisit ce qu'il veut garder sur sa boîte (« Emprunter »), et le retire quand il n'en veut plus. L'accueil ne montre que ce qui est emprunté, pour ne pas le noyer sous cinquante titres.

## Ce que règle le parent

Le menu parent s'ouvre par la roue dentée, avec un code à 6 chiffres. Le code par défaut est `000000` : **à changer avant de donner le téléphone**. Un code de secours est défini dans `data/AppSettings.kt`.

On y règle le dossier des histoires, le compte de la bibliothèque en ligne, l'interrupteur des podcasts, les plages d'écoute et la durée par jour, le volume maximal, la mise en veille, le Wi-Fi et la sortie du kiosque.

Au premier lancement, l'accueil est vide et invite le parent à choisir le dossier des histoires.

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

- Audio : `mp3`, `ogg`, `m4a`, `m4b`, `wav`. Images : `jpg`, `jpeg`, `png`, `webp`.
- Les chapitres se suivent dans l'ordre des noms.

Pour trouver des livres audio en français : [litteratureaudio.com](https://www.litteratureaudio.com/). Vérifier les conditions d'usage de chaque enregistrement avant de le copier dans le dossier.

### Les histoires à choix

Un dossier qui contient un fichier `choices.json` devient une aventure : à la fin de certains chapitres, l'enfant choisit la suite à l'écran. S'il s'arrête, l'histoire reprend là où il en était.

```
Un livre à choix/
├── choices.json
├── cover.jpg              (facultatif)
└── chapters/
    ├── depart.mp3
    ├── escalier.mp3
    ├── sommet.mp3
    └── grotte.mp3
```

```json
{
  "titre": "Le phare",
  "start": "depart",
  "liens": { "escalier": "sommet" },
  "choix": [
    {
      "apres": "depart",
      "invite": "Par où passer ?",
      "options": [
        { "libelle": "Monter", "destination": "escalier" },
        { "libelle": "Descendre", "destination": "grotte" }
      ]
    }
  ],
  "fins": { "sommet": "La grande lumière", "grotte": "Le trésor" }
}
```

- `start` : le premier chapitre. `titre` : facultatif, sinon le nom du dossier.
- Chaque chapitre figure une seule fois, dans `liens` (la suite s'enchaîne seule), `choix` (1 à 4 options) ou `fins`.
- Un chapitre porte le nom de son fichier, sans `.mp3` : lettres sans accent, chiffres, `-` et `_`. Dans `chapters/`, seul le `mp3` est lu.
- Le fichier pèse 64 Ko au plus. S'il est incohérent (chapitre inconnu, liens qui tournent en rond), l'histoire ne se lance pas.
- Ces dossiers se copient dans le téléphone, ou se déposent tels quels sur la bibliothèque en ligne, qui les emprunte comme un livre.

## La bibliothèque en ligne

Pour alimenter la boîte sans la brancher à un ordinateur : un dossier `aroli` sur un compte [Koofr](https://koofr.eu), lu en WebDAV. Chaque livre y est un sous-dossier (audio et jaquette) ; une histoire à choix garde sa forme, avec `choices.json` et `chapters/`. Le parent saisit l'e-mail du compte et un **mot de passe d'application** dans le menu parent ; ce mot de passe reste dans l'espace privé de l'appli, jamais dans le code. Prévoir un compte réservé à Aroli : le mot de passe d'application ouvre tout le compte.

Emprunter un livre le télécharge dans le dossier des histoires (Wi-Fi nécessaire), puis il s'écoute sans réseau. Le retirer l'efface du téléphone ; l'original reste en ligne et la position d'écoute est gardée. Ne mettre en ligne que des histoires qu'on a le droit de diffuser.

## Les podcasts

Désactivés par défaut : aucun flux n'est lu tant que le parent ne les a pas activés (seule la bibliothèque, à son ouverture, lit `podcasts.txt` sur Koofr). Les émissions fournies sont des podcasts jeunesse de Radio France (Les Odyssées, Frissons, Les aventures du professeur Caillou), pour un usage familial.

Dans l'onglet Podcasts de la bibliothèque, l'enfant emprunte une émission : elle apparaît à l'accueil avec tous ses épisodes, qui s'écoutent en ligne ou se téléchargent pour l'écoute hors ligne. En retirant l'émission, il garde les épisodes déjà téléchargés. Le bouton « Libérer » d'une émission efface ses épisodes pour rendre de la place ; les positions d'écoute restent.

Pour proposer ses propres émissions, poser un fichier `podcasts.txt` à la racine du dossier `aroli/` de Koofr. La bibliothèque le relit à chaque ouverture : rien à copier dans le téléphone. Cette liste **remplace** les émissions fournies.

### Format de `podcasts.txt`

Fichier texte (UTF-8), une émission par ligne : l'adresse du flux RSS, puis un nom facultatif séparé par un espace.

Le menu parent, carte « Podcasts », propose « Enregistrer un exemple de podcasts.txt » : il écrit ce fichier, avec les trois émissions fournies, à l'endroit choisi, prêt à être modifié puis posé sur Koofr.

```
https://exemple.org/flux-histoires.xml Histoires du soir
https://exemple.org/sciences.xml
# cette ligne est ignorée
```

- L'adresse doit commencer par `https://` : une adresse `http://` est ignorée.
- Sans nom, la bibliothèque affiche le nom de domaine ; un nom est coupé à 60 caractères.
- Les lignes vides, les commentaires et tout ce qui n'est pas une adresse `https` sont ignorés ; une adresse en double n'est gardée qu'une fois.
- 100 émissions au maximum et 64 Ko de fichier, le reste est ignoré.
- Une adresse déjà fournie (Les Odyssées…) garde son nom d'origine, quel que soit celui du fichier.

- Sans `podcasts.txt` sur Koofr, la bibliothèque propose celui du dossier du téléphone (mêmes règles, 30 émissions), sinon les trois émissions fournies.
- Si Koofr ne répond pas, l'onglet ne montre que les émissions déjà empruntées, avec un message.
- Une émission empruntée que le parent retire ensuite de `podcasts.txt` reste à l'accueil jusqu'à ce que l'enfant la retire. L'accueil garde 30 émissions empruntées au plus.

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
