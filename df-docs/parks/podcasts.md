---
status: open
phase: 3/3
parked: 2026-12-10
updated: 2026-12-10
---

## Progression
Phase 1 terminée : `PodcastFeed.kt` et 7 tests verts, vérifiée par un agent vierge.
Phase 2 terminée : critères vus sur le Redmi 9, vérifiée par un agent vierge (11 tests, build et lint verts). 

Phase 3 codée (téléchargement par l'enfant, six podcasts, libellé « Can't play this story ») : 13 tests, build et lint verts, un épisode réel téléchargé par podcast sur la JVM. 

Ajouts après essais : épisodes en bande défilante (`EpisodeStrip.kt`), place de la pochette réservée, position retrouvée au retour d'un dossier.

## A traiter
- Phase 3 : téléchargement et lecture Wi-Fi coupé validés sur le téléphone ; restent la coche après redémarrage, la coupure Wi-Fi en cours de téléchargement, et df-assert.
- Un épisode sorti des 20 plus récents est effacé même téléchargé : conservation proposée, pas encore tranchée.
- Prochaine fonction demandée : durée d'écoute par jour (l'histoire en cours se termine).

## Prochaine action
Faire les essais de la phase 3 sur le Redmi 9, puis df-assert et cocher le plan.

## Fichiers touches
- app/src/main/java/com/aroli/storybox/data/PodcastFeed.kt — lecture du RSS
- app/src/test/java/com/aroli/storybox/data/PodcastFeedTest.kt — tests
- app/build.gradle.kts — JUnit
- app/src/main/java/com/aroli/storybox/data/PodcastRepository.kt — dossiers de podcasts, rafraîchissement des flux
- AppSettings.kt, MainActivity.kt, PlayerViewModel.kt, StoryBoxScreen.kt, ParentSettingsScreen.kt — branchement
