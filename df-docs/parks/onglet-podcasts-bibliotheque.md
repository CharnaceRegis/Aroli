---
status: open
phase: 2/4
parked: 2026-12-12
updated: 2026-12-12
---

## Progression
Phases 1 et 2 terminées (code). Phase 2 non commitée au moment du park. Phases 3 et 4 à faire.

## Divergences vs plan
- `CurrentSettings` garde `hiddenPodcasts` (migration de `borrowedSources` tant que `borrowedPodcasts` est `null`) ; seul `setPodcastShown` a été retiré.
- Écran d'accueil vide : l'icône bibliothèque au-dessus du texte est remplacée par le champ d'étoiles des pages de présentation (demande de l'utilisateur) ; `aroli_accueil_vide.jpg` supprimée (orpheline).
- Vérifications de la phase 2 faites sur l'émulateur seulement (la boîte kiosque n'est pas touchée) ; `/df-assert` en Agent vierge sauté (choix de l'utilisateur, option 2).

## Découvertes
- `df-docs/tests.md` existe : `unit` = `sh ./gradlew testDebugUnitTest`.
- Les adresses empruntées sont triées selon la liste connue, puis par ordre alphabétique.
- Collision de nom à surveiller en phase 4 : `catalogue(known, borrowed)` (PodcastBorrow.kt, phase 2) et la future `catalogue(response, fallback)`.

## Prochaine action
Commiter la phase 2, puis phase 3 : `episodesSize` / `freeEpisodes` dans `PodcastRepository.kt` et bouton « Libérer … » dans l'onglet Podcasts.

## Critères de phase 2 restés manuels (non vérifiés)
- Retirer garde les épisodes et positions, ré-emprunter les restitue.
- Données effacées + podcasts activés : accueil sans podcast.
- Moitié du critère menu parent : l'interrupteur coupe bien les podcasts de l'accueil.

## Fichiers touchés
- `data/PodcastRepository.kt`, `data/PodcastList.kt`, `data/PodcastBorrow.kt`, `data/AppSettings.kt` — dépôt, catalogue, emprunts
- `RepositoryFactory.kt`, `AroliApp.kt`, `LibraryViewModel.kt` — branchement
- `ui/LibraryScreen.kt`, `ui/StoryStrip.kt`, `ui/ParentSettingsScreen.kt`, `ui/ParentSettingsStyle.kt`, `ParentMenu.kt` — onglets, accueil vide, menu parent
- `res/drawable/ic_set_expand.xml`, `res/drawable-nodpi/aroli_accueil_vide.jpg` — supprimés
- `PodcastRepositoryTest.kt`, `PodcastBorrowTest.kt` — preuves
