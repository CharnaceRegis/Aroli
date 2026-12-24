---
status: open
phase: 2/2
parked: 2026-12-23
updated: 2026-12-24
feature: reglages-parents
plan: df-docs/plans/2026-12-23-code-parent-essais.md
---

## Progression
Phase 1 terminée : `data/ParentCode.kt` et 7 tests verts, lint vert, 4 mutations des gardes rougissent chacune un test, agent vierge : pass.
Phase 2 terminée : état en `rememberSaveable` dans `AroliApp.kt`, `ParentCodeDialog` branché sur `CodeAttempts.check`. Tests et lint verts, les 6 critères sont vérifiés sur l'émulateur, agent vierge : pass avec réserves 🟡.

## Prochaine action
Commit de la phase 2, puis `/df-review` et `/df-review-securite`, puis clôture du plan (`implemented`, vers `archives/`) et `/df-pull-request`.

## Décisions en route
- Un reste d'attente > 5 min vaut 0 (état périmé après redémarrage), au lieu d'un simple plafond qui aurait affiché 5:00 pendant des heures.
- Un seul rappel `onAttempts(CodeAttempts)` au lieu de `onFailure`/`onSuccess` séparés : l'état passe d'un bloc, ce qui est plus simple.
- Le compte à rebours s'affiche à 0:29 au lieu de 0:30 : c'est le temps de la capture (dump d'environ 1 s), l'attente réelle n'est pas raccourcie.
