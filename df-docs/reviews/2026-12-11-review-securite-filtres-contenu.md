# Review securite — filtres-contenu

- **Date** : 2026-12-11
- **Diff** : feat/filtres-contenu (main...HEAD)
- **Verdict** : ✅ RAS
- **Complement de** : df-docs/reviews/2026-12-11-review-filtres-contenu.md

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| 🟡 | auth | app/src/main/java/com/aroli/storybox/data/AppSettings.kt:17 | Le code parent par défaut `000000` n'est jamais imposé au changement ; il protège « quitter l'appli » et le retrait du kiosque | Changer le code avant de donner le téléphone, ou l'imposer au premier accès |
| 🟡 | auth | app/src/main/java/com/aroli/storybox/KioskMode.kt:58-73 | Pas de restriction `DISALLOW_SAFE_BOOT` : un démarrage en mode sans échec contournerait probablement le kiosque (non vérifié sur l'appareil) | Tester sur le téléphone ; si confirmé, ajouter la restriction et la lever dans `removeDeviceOwner` |
| 🟡 | inputs | app/src/main/java/com/aroli/storybox/data/PodcastRepository.kt:224-228 | Tout id commençant par `podcast:` est traité comme un épisode, y compris venant d'un manifest web ; le nom de fichier reste haché, effet négligeable | Valider `sourceId` contre la liste des podcasts connus |
| 🟡 | inputs | app/src/main/java/com/aroli/storybox/data/AppSettings.kt:59 | Préexistant sur main : sans dossier choisi, le mode Web affiche à l'enfant le contenu d'un dépôt public tiers | Choisir le dossier local avant de donner le téléphone ; à traiter avec la reprise du mode Web |

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| 1. Secrets | audité (aucun secret nouveau suivi par git ni dans l'historique de la branche) | 0 |
| 2. Entrées | audité (flux RSS, podcasts.txt, manifest web, dossier local) | 2 🟡 |
| 3. Auth | audité (code parent, kiosque, composants exportés, Wi-Fi) | 2 🟡 |
| 4. Supabase | skip (pas de Supabase) | — |
| 5. Dépendances | audité (`desugar_jdk_libs` 2.1.2, `junit` 4.13.2 en test) | 0 |
| 6. Fuites client | audité (aucun log, mot de passe Wi-Fi non conservé par l'appli) | 0 |

## Resume

Aucun bloquant ni point à corriger : quatre notes 🟡, dont deux à régler avant de donner le téléphone (code par défaut, test du mode sans échec). Les findings sécurité de la review (code de secours, `allowBackup`, téléchargement web sans `.part`, localisation Wi-Fi) ne sont pas répétés ici.
