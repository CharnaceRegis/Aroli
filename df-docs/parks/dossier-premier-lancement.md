---
status: open
phase: 1/1
parked: 2026-12-12
updated: 2026-12-12
---

## Progression
Phase 1 terminée : accueil vide + bouton « Choisir le dossier », plus d'ouverture automatique du sélecteur, plus de repli vers le dépôt d'origine. Assert : 3 unit ✅, manifeste ✅, 5 manuels vérifiés sur l'émulateur. Critères cochés. Pas encore commité.

## Divergences vs plan
- Le plan initial ouvrait le sélecteur automatiquement (`FolderPrompt`) : remplacé, à la demande de l'utilisateur, par une invitation + bouton. `FolderPrompt` n'existe plus.
- N'importe quel dossier convient (`Documents` compris), plus de dossier `aroli` imposé.
- Ancienne icône de la bibliothèque réutilisée comme illustration de l'accueil vide (`aroli_accueil_vide.jpg`) ; nouvelle icône (`biblio.jpeg`) dans `aroli_bibliotheque.jpg`.
- Essais sur l'émulateur, pas sur la boîte kiosque (choix de l'utilisateur).

## Decouvertes
- Une `LazyRow` plein écran dessinée après le bouton avalait ses taps : `StoryStrip` choisit exclusivement `EmptyHomeHint` ou la `LazyRow`.
- En paysage, icône 120 dp + largeur 520 dp repoussaient le bouton hors écran : icône 72 dp, `widthIn(max = 640.dp)`.
- Le sélecteur s'ouvre directement sur `Documents` ; Retour ×2 l'annule proprement.

## Prochaine action
Commits (2) : `feat: sélecteur de dossier au premier lancement et accueil vide`, puis `feat: nouvelle icône de bibliothèque et illustration d'accueil vide` ; ensuite `/df-review`.

## Fichiers touches
- `data/EmptyHome.kt` (+ `EmptyHomeTest.kt`) — règle pure de l'invitation
- `data/StoryRepository.kt` (+ `EmptyStoryRepositoryTest.kt`), `RepositoryFactory.kt` — dépôt vide sans dossier
- `data/AppSettings.kt`, `CurrentSettings.kt` — mode LOCAL par défaut
- `MainActivity.kt`, `AroliApp.kt`, `KidScreen.kt` — lanceur sur `Documents`, transmission de `onPickFolder`
- `ui/StoryBoxScreen.kt`, `ui/StoryStrip.kt` — `EmptyHomeHint` (icône, titre, texte ivoire, bouton)
- `res/drawable-nodpi/aroli_accueil_vide.jpg`, `aroli_bibliotheque.jpg` — icônes
