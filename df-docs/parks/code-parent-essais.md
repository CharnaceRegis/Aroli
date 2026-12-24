---
status: open
phase: 2/2
parked: 2026-12-23
updated: 2026-12-23
feature: reglages-parents
plan: df-docs/plans/2026-12-23-code-parent-essais.md
---

## Progression
Phase 1 terminée : `data/ParentCode.kt` et 7 tests verts, lint vert, 4 mutations des gardes rougissent chacune un test, vérifiée par un agent vierge (pass).

## Prochaine action
Phase 2 : état `failures` + `lockedUntil` en `rememberSaveable` dans `AroliApp.kt` (l. 69), passé à `ParentCodeDialog` (l. 338) ; le dialogue appelle `attempts.check(input, expectedCode, SystemClock.elapsedRealtime())` au clic, compte à rebours en `LaunchedEffect`.

## Décisions en route
- Un reste d'attente > 5 min vaut 0 (état périmé après redémarrage), au lieu d'un simple plafond qui aurait affiché 5:00 pendant des heures.
