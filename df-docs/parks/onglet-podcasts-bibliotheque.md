---
status: open
phase: 1/4
parked: 2026-12-12
updated: 2026-12-12
---

## Progression
Phase 1 terminée (règles et réglage, aucun écran modifié). Phases 2 à 4 à faire.

## Divergences vs plan
- `CurrentSettings` garde `hiddenPodcasts` à côté de `borrowedPodcasts` : la migration (`borrowedSources`) en a besoin tant que `borrowedPodcasts` est `null`. Le plan disait « à la place de ». `hiddenPodcasts` et `setPodcastShown` ne sont retirés qu'en phase 2, avec le menu « Émissions n/m ».

## Découvertes
- `df-docs/tests.md` existe : `unit` = `sh ./gradlew testDebugUnitTest`.
- Les adresses empruntées sont triées selon la liste connue, puis par ordre alphabétique : l'accueil garde l'ordre actuel des émissions.

## Prochaine action
Phase 2 : brancher `borrowedSources` dans `RepositoryFactory`/`PodcastRepository`/`AroliApp`, puis l'onglet Podcasts de `LibraryScreen`, ouverture de la bibliothèque sans Koofr ni dossier, 3 émissions `STARTER_PODCASTS` en dur.

## Fichiers touchés
- `data/PodcastBorrow.kt` (nouveau) — emprunter, retirer, migration
- `data/PodcastList.kt` — nom optionnel, plafond en paramètre
- `data/AppSettings.kt`, `CurrentSettings.kt` — réglage `borrowedPodcasts`
- `PodcastBorrowTest.kt` (nouveau), `PodcastListTest.kt` — preuves
