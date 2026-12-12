---
status: open
phase: 3/4
parked: 2026-12-12
updated: 2026-12-12
---

## Progression
Phases 1 et 2 commitées. Phase 3 terminée (code, build vert, 100 tests), non commitée au moment du park. Phase 4 à faire.

## Divergences vs plan
- `CurrentSettings` garde `hiddenPodcasts` (migration) ; seul `setPodcastShown` a été retiré (phase 2).
- Accueil vide : étoiles à la place de l'icône (demande de l'utilisateur, phase 2).
- Phase 3 : nouveau `FreeSpaceDialog` dans `ui/PositionDialog.kt` (le texte de `RemoveDialog` parle d'un livre) ; `PodcastEntry` porte `downloadedBytes`.
- Vérifications sur l'émulateur seulement ; `/df-assert` en Agent vierge sauté (choix de l'utilisateur).

## Découvertes
- `df-docs/tests.md` : `unit` = `sh ./gradlew testDebugUnitTest`.
- Collision de nom à surveiller en phase 4 : `catalogue(known, borrowed)` (PodcastBorrow.kt) et la future `catalogue(response, fallback)`.
- Test visuel de la phase 3 : faux fichier de 5 Mo via `run-as` dans `no_backup/podcasts/audio/odyssees` → bouton « Libérer 5.2 MB », dialogue, fichier effacé, bouton disparu.
- L'émulateur montre 0 émission empruntée (Odyssées « Emprunter ») alors que 9 l'étaient lors du test de migration : à ne pas oublier si la migration est revue.

## Critères restés manuels (non vérifiés)
- Phase 2 : retirer garde épisodes et positions, ré-emprunter les restitue ; données effacées + podcasts activés → accueil sans podcast.
- Phase 3 : bandeau d'espace libre mis à jour après libération ; ré-emprunter une émission libérée montre ses épisodes à retélécharger, positions conservées.

## Prochaine action
Commiter la phase 3, puis phase 4 : `podcasts.txt` sur Koofr (lecture ≤64 Ko, https, 100 émissions, `catalogue(response, fallback)` pure), README.

## Fichiers touchés
- `data/PodcastRepository.kt` — `episodesSize`, `freeEpisodes`
- `LibraryViewModel.kt` — `downloadedBytes`, `freePodcast`
- `ui/LibraryScreen.kt`, `ui/PositionDialog.kt`, `AroliApp.kt` — bouton, `FreeSpaceDialog`, branchement
- `PodcastRepositoryTest.kt` — deux tests
