---
status: open
phase: 1/1
parked: 2026-12-11
updated: 2026-12-11
---

## Progression
Phase 1 terminée : écran « Réglages parents » refondu, validé par l'utilisateur sur la boîte (captures). Build release vert, lint sans nouvelle alerte.

## Divergences vs plan
- Palette ivoire + étoiles au lieu du dégradé violet → orange.
- Mode web / local retiré de l'écran, carte « Dossier des histoires », état de connexion de la bibliothèque.
- `LoadingScreen.kt` et `ParentMenu.kt` touchés (une ligne pour ce dernier : secondes écoutées).

## Prochaine action
`/df-review` sur le diff, puis clôturer le plan (archives, suppression du park). Empilée sur `feat/presentation-aroli` (non poussée) : PR des deux ensemble ou présentation d'abord.

## Fichiers touchés
- ui/ParentSettingsScreen.kt, ui/ParentSettingsStyle.kt, ui/ListeningHoursCard.kt — l'écran et ses briques
- ui/LoadingScreen.kt — `Starfield` paramétrable
- ParentMenu.kt — secondes écoutées
- res/drawable/ic_set_*.xml — 17 icônes
