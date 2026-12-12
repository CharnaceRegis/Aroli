---
feature: dossier-premier-lancement
plan: df-docs/plans/2026-12-11-dossier-premier-lancement.md
---

# Review : dossier-premier-lancement

- **Verdict** : approve
- **Diff** : `main...feat/dossier-premier-lancement` (2 commits : `ce79219`, `f8dd7d2`)
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-12
- **Findings** : 0 critical, 0 warning, 9 minor

---

## Phases

### Phase 1 — sélecteur au premier lancement

- [x] Invitation selon dossier / vide / histoires / erreur — `data/EmptyHome.kt:15-19`, `EmptyHomeTest.kt` (4 tests)
- [x] Build et tests existants verts — assert : `testDebugUnitTest assembleRelease lintDebug` exit 0, 85 tests
- [x] `EmptyStoryRepository` : liste vide, lecture refusée — `data/StoryRepository.kt:33-38`, `EmptyStoryRepositoryTest.kt`
- [x] Accueil vide centré avec bouton, aucune histoire du dépôt d'origine — `RepositoryFactory.kt:21-22`, `ui/StoryStrip.kt:312-347` ; essai émulateur
- [x] Aucun sélecteur automatique, bouton ouvre sur `Documents` — `MainActivity.kt:23-25,64` ; essai émulateur
- [x] Choisir un dossier : contenu à l'accueil — `KidScreen.kt:45-48` (`folderChosen`), chemin `pickFolderLauncher` inchangé ; essai émulateur
- [x] Annulation : bouton conservé — aucun relancement dans `AroliApp.kt` ; essai émulateur (Retour ×2)
- [x] Dossier déjà choisi : plus de bouton, bouton du menu parent fonctionnel — `ui/StoryStrip.kt:343-345` (`CHOOSE_FOLDER` seulement) ; essai émulateur
- [x] Manifeste sans nouvelle permission — `git diff main...HEAD -- AndroidManifest.xml` vide

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | rot | 1 | `RepositoryFactory.kt:17-22` | `buildRepository` ne lit plus `mode`, `contentUrl` ni `selectedStoryIds`, mais `AroliApp.kt:126-127` les garde dans la clé de rechargement et `ParentMenu.kt:107,115` s'en sert encore. `ParentSettingsScreen.kt:121` force déjà LOCAL : la chaîne web est morte | Retrait prévu à la phase 4 de la bibliothèque, ne rien faire ici |
| 🟢 | rot | 1 | `ui/StoryStrip.kt:335` | `Color(0xFFFFE0A3)` en littéral, alors que le texte voisin utilise le `Ivory` nommé | Nommer la couleur si un 2e usage apparaît |
| 🟢 | conform | 1 | `MainActivity.kt:3-5`, `RepositoryFactory.kt:7`, `ui/StoryStrip.kt:43-46,60` | Imports hors ordre alphabétique (`DocumentsContract` avant `os.Bundle`, `EmptyStoryRepository` avant `LocalFolderRepository`, etc.) | Trier au prochain passage sur ces fichiers |
| 🟢 | trace | - | `df-docs/plans/2026-12-11-dossier-premier-lancement.md` | `feature: dossier-premier-lancement` n'apparaît que dans ce plan (le park et la review la portent désormais) | Consultatif |
| 🟢 | trace | - | `df-docs/plans/2026-12-10-sortie-kiosque.md` | `feature: kiosque` n'apparaît que dans ce plan | Consultatif, hors diff |
| 🟢 | trace | - | `df-docs/plans/2026-12-10-livres.md` | `feature: livres-locaux` n'apparaît que dans ce plan | Consultatif, hors diff |
| 🟢 | trace | - | `df-docs/plans/2026-12-11-presentation-aroli.md` | `feature: presentation-aroli` n'apparaît que dans ce plan | Consultatif, hors diff |
| 🟢 | trace | - | `df-docs/plans/2026-12-11-refonte-reglages-parents.md` | `feature: reglages-parents` n'apparaît que dans ce plan | Consultatif, hors diff |
| 🟢 | trace | - | `df-docs/plans/2026-12-10-wifi.md` | `feature: wifi-kiosque` n'apparaît que dans ce plan | Consultatif, hors diff |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (9/9) |
| Fichiers verifies | `EmptyHome.kt`, `StoryRepository.kt`, `RepositoryFactory.kt`, `AppSettings.kt`, `CurrentSettings.kt`, `MainActivity.kt`, `AroliApp.kt`, `KidScreen.kt`, `StoryBoxScreen.kt`, `StoryStrip.kt`, 2 tests, 2 icônes |
| Non coches | aucun |
| Hors plan | aucun (l'icône `aroli_bibliotheque.jpg` est dans la surface du plan) |
