---
feature: livres-a-choix
plan: 2026-12-20-livres-a-choix
---

# Review : livres-a-choix

- **Verdict** : approve
- **Diff** : `main...working tree` (`feat/livres-a-choix`, non commité)
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-21
- **Findings** : 1 critical (corrigé), 2 warnings (corrigés), 4 minor (3 corrigés)

---

## Phases

### Critères du plan

- [x] Les 4 parcours atteignent une fin — `app/src/test/java/com/aroli/storybox/data/AdventureTest.kt`
- [x] La reprise restaure chapitre et parcours, un parcours invalide repart du début — `data/Adventure.kt:55`
- [x] Choix absent et destination manquante sans plantage — `data/Adventure.kt:66`
- [x] Les livres ordinaires se lisent comme avant — 121 tests, 0 échec
- [x] Sur téléphone, avec des MP3 factices : choisir, quitter, reprendre, finir — essai du 2026-12-21 sur émulateur API 37, pas sur un vrai téléphone
- [x] `sh ./gradlew testDebugUnitTest assembleDebug lintDebug` passe — relancé après corrections

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🔴 | functional | Lecteur | `player/PlayerViewModel.kt` (`openFolder`) | Podcasts activés, le dépôt est un `PodcastRepository` : l'aventure s'ouvrait comme un livre ordinaire et `chapters/` était listé | **Corrigé** : `adventure()` dans `FolderNavigableRepository`, transmis par `PodcastRepository` ; test rouge puis vert |
| 🟡 | functional | Lecteur | `player/PlayerViewModel.kt` (`startChapter`) | « Réessayer » relançait le son sans effacer l'erreur : le bouton restait affiché et mettait ensuite en pause | **Corrigé** : erreur effacée au démarrage du chapitre ; non couvert par un test |
| 🟡 | functional | Lecteur | `player/PlayerViewModel.kt` (`rememberPosition`) | Trouvé à l'essai : quitter dans les 15 dernières secondes d'un chapitre effaçait sa position, l'enfant le réécoutait en entier avant le choix | **Corrigé** : position gardée telle quelle pour une aventure ; constaté à l'émulateur (18 s sur 25), non couvert par un test |
| 🟢 | code | Écran | `ui/AdventureScreen.kt:72` | Zone tactile sans libellé d'accessibilité pendant la lecture | **Corrigé** : `onClickLabel` Lire / Pause |
| 🟢 | code | Lecteur | `player/PlayerViewModel.kt` | Aucun test sur l'enchaînement côté lecteur (fin, choix, blocage) | Constaté à l'émulateur ; pas de test automatique |
| 🟢 | conform | — | `df-docs/plans/2026-12-20-livres-a-choix.md` | Titre daté du 2026-12-19, fichier du 2026-12-20 | **Corrigé** |
| 🟢 | conform | — | `README.md` | Le format d'un dossier d'aventure n'y est pas décrit | **Corrigé** : section « Les histoires à choix » |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (6/6) |
| Fichiers verifies | `AroliApp.kt`, `AppSettings.kt`, `FolderNavigableRepository.kt`, `LocalFolderRepository.kt`, `PodcastRepository.kt`, `PlayerViewModel.kt`, `StoryStrip.kt`, `Adventure.kt`, `AdventureScreen.kt`, `AdventureTest.kt`, `PodcastRepositoryTest.kt` |
| Non coches | aucun |
| Non essayé | `cover.webp`, quota (même garde que les plages d'écoute), pause après 5 min de grâce, vrai téléphone |
| Hors plan | aucun ; `df-docs/specs/cartes-nfc.md` est sans rapport, à laisser hors du commit |
