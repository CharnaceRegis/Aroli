---
feature: reglages-parents
plan: df-docs/plans/archives/2026-12-23-code-parent-essais.md
---

# Review securite — code-parent-essais

- **Date** : 2026-12-24
- **Diff** : `main...feat/code-parent-essais`
- **Verdict** : ✅ RAS
- **Complement de** : `df-docs/reviews/2026-12-24-review-code-parent-essais.md`

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| 🟡 | auth | `AroliApp.kt:72-73` | Compteur non persisté : un redémarrage de la boîte (ou la mort du processus sans état sauvé) rend 3 essais libres | Accepté (décision A du plan) : au pire ~3 essais par redémarrage ; persister en DataStore si un enfant le découvre |
| 🟡 | auth | `data/ParentCode.kt:9` | Comparaison `==` non constante en temps | Sans objet : saisie locale à l'écran, pas de mesure de temps possible |
| 🟡 | secrets | `data/ParentCode.kt:9` | Code de secours en dur, lisible dans le dépôt public | Won't fix, décision du 2026-12-23 (finding #2 de l'audit) ; le test le référence par son nom, jamais par sa valeur |

Skills de stack lus : aucun — pas de skill Android/Kotlin dans `~/.claude/skills/` (signalé, contrôle fait sur les axes génériques)

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| secrets | audite | 1 |
| inputs | audite | 0 |
| auth | audite | 2 |
| deps | audite | 0 (aucune dépendance ajoutée) |
| fuites client | audite | 0 (aucun log ; l'état sauvé ne contient que `failures` et `lockedUntil`) |

## Resume

Aucun bloquant ni à corriger : le verrou passe par la seule porte `check`, l'horloge monotone n'est pas réglable par l'enfant, le code n'apparaît ni à l'écran ni dans les logs. Les trois 🟡 sont des limites assumées.
