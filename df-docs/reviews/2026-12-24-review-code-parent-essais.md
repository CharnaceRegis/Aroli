---
feature: reglages-parents
plan: df-docs/plans/archives/2026-12-23-code-parent-essais.md
---

# Review : reglages-parents (code parent essais)

- **Verdict** : approve
- **Diff** : `main...feat/code-parent-essais`
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-24
- **Findings** : 0 critical, 0 warning, 4 minor

---

## Phases

### Phase 1 — logique pure et tests

- [x] `codeAccepted` accepte le code réglé et le secours, refuse faux, incomplet, vide (même `expected` vide) — `data/ParentCode.kt:8-9`, `ParentCodeTest.kt:16-23`
- [x] `lockoutMillis` : 0 à 3, puis 30k/60k/120k, plafond 300k sans débordement — `data/ParentCode.kt:12-17`, `ParentCodeTest.kt:26-35`
- [x] `afterFailure` incrémente et ne diminue jamais `lockedUntil` — `data/ParentCode.kt:35-38`, `ParentCodeTest.kt:38-53`
- [x] `remainingMs` borné entre 0 et 300k, reste > 300k = 0 — `data/ParentCode.kt:29-32`, `ParentCodeTest.kt:56-65`
- [x] `check` renvoie `Locked` avant toute comparaison — `data/ParentCode.kt:41-45`, `ParentCodeTest.kt:68-74`
- [x] Tests existants verts — `testDebugUnitTest` vert

### Phase 2 — branchement du dialogue

- [x] Sur `Locked`, l'appelant ne touche pas à l'état — `ui/ParentCodeDialog.kt:99`
- [x] `BACKUP_PARENT_CODE` lu seulement par `ParentCode.kt` — `git grep` : `AppSettings.kt:21`, `ParentCode.kt:9`
- [x] 3 échecs « Code incorrect », 4ᵉ bloque à 0:30 — émulateur (0:29 au dump)
- [x] Fermer/rouvrir garde l'attente — `AroliApp.kt:72-73`, émulateur (0:14)
- [x] Fin d'attente : bon code ouvre, nouvel échec 1:00 — émulateur (0:59, réglages ouverts)
- [x] Après réussite, 3 échecs ne bloquent pas — `ui/ParentCodeDialog.kt:90`, émulateur (4ᵉ à 0:28)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | fit | 2 | `df-docs/plans/archives/2026-12-23-code-parent-essais.md:75` | Critères « sur la boîte » vérifiés sur émulateur, pas sur la boîte | Refaire le parcours une fois sur la boîte réelle |
| 🟢 | code | 2 | `ui/ParentCodeDialog.kt:94` | « Valider » sur un champ vide compte un échec | Accepté : cohérent (le compteur suit chaque « Valider » refusé), ne bloque que l'accès aux réglages |
| 🟢 | conform | 2 | `AroliApp.kt:346` | Un rappel `onAttempts` au lieu de `onFailure`/`onSuccess` décrits au plan | Accepté, noté au park |
| 🟢 | code | 2 | `ui/ParentCodeDialog.kt:40` | `LaunchedEffect(attempts)` au lieu de `attempts.lockedUntil` | Sans effet : les deux champs changent ensemble |
| 🟢 | rot | - | (trace) | `feature: kiosque`, `livres-locaux`, `presentation-aroli`, `wifi-kiosque` n'apparaissent que dans leur plan | Consultatif, hors diff |
| 🟢 | rot | - | (trace) | `adr/001-bibliotheque-en-ligne.md` sans `plan:` vers `2026-12-11-bibliotheque-en-ligne.md` et `2026-12-12-webdav-ouvert.md` | Consultatif, hors diff |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (12/12) |
| Fichiers verifies | `AroliApp.kt`, `ui/ParentCodeDialog.kt`, `data/ParentCode.kt`, `data/ParentCodeTest.kt` |
| Non coches | aucun |
| Hors plan | aucun |
