---
status: open
phase: 4/4
parked: 2026-12-12
updated: 2026-12-12
---

## Progression
Phases 1 à 3 commitées (`4a0e88a`, `1d2fe4c`, `6b9f28a`), README refait (`2ccc24e`). Phase 4 terminée (code, tests, README, build vert, 106 tests), non commitée au moment du park.

## Divergences vs plan
- `CurrentSettings` garde `hiddenPodcasts` (migration) ; seul `setPodcastShown` a été retiré (phase 2).
- Accueil vide : étoiles à la place de l'icône (demande de l'utilisateur, phase 2).
- Phase 3 : nouveau `FreeSpaceDialog` dans `ui/PositionDialog.kt` ; `PodcastEntry` porte `downloadedBytes`.
- Onglets Livres/Podcasts : médaillons de l'accueil (`FilterButton`) à la place des FilterChip (demande de l'utilisateur).
- Phase 4 : la fonction pure s'appelle `knownPodcasts(response, fallback)` (et non `catalogue(...)`) pour éviter la collision avec `catalogue(known, borrowed)`. Elle renvoie `KnownPodcasts(sources, message)`.
- Phase 4 : `CatalogueResponse` (Found/Missing/Failed) + `catalogueResponse(code, body)` + `fetchCatalogue` dans `data/Library.kt` ; `LibraryUiState.podcastMessage` affiché sous les cartes de l'onglet Podcasts.
- Vérifications sur l'émulateur seulement ; `/df-assert` en Agent vierge sauté (choix de l'utilisateur).

## Découvertes
- `df-docs/tests.md` : `unit` = `sh ./gradlew testDebugUnitTest`.
- Émulateur : sans `podcasts.txt` sur Koofr, 3 émissions Radio France ; Wi-Fi coupé, message rouge « Pas de Wi-Fi » sans plantage (0 émission empruntée sur l'émulateur, donc liste vide).

## Critères restés manuels (non vérifiés)
- Phase 2 : retirer garde épisodes et positions, ré-emprunter les restitue ; données effacées + podcasts activés → accueil sans podcast.
- Phase 3 : bandeau d'espace libre mis à jour après libération ; ré-emprunter une émission libérée montre ses épisodes à retélécharger, positions conservées.

## Prochaine action
Commiter la phase 4, puis `/df-review`, `/code-review`, `/df-pull-request`.

## Fichiers touchés
- `data/Library.kt` — `CatalogueResponse`, `catalogueResponse`, `fetchCatalogue`
- `data/PodcastBorrow.kt` — `knownPodcasts`, `KnownPodcasts`, `MAX_CATALOGUE`
- `LibraryViewModel.kt`, `ui/LibraryScreen.kt` — lecture à l'ouverture, `podcastMessage`
- `PodcastBorrowTest.kt`, `LibraryTest.kt` — tests
- `README.md` — `podcasts.txt` sur Koofr
