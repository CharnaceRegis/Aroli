---
feature: livres-a-choix
plan: 2026-12-20-livres-a-choix
---

# Review securite — livres-a-choix

- **Date** : 2026-12-21
- **Diff** : `main...working tree` (`feat/livres-a-choix`, non commité), corrections de la revue comprises
- **Verdict** : ✅ RAS
- **Complement de** : `df-docs/reviews/2026-12-21-review-livres-a-choix.md`

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| — | — | — | Aucun | — |

Skills de stack lus : aucun. Pas de skill Android/Kotlin dans `~/.claude/skills/` : contrôle fait contre les invariants du plan.

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| secrets | audite (gitleaks + lecture) | 0 |
| inputs | audite | 0 |
| auth | audite | 0 |
| deps | audite, aucune dépendance ajoutée | 0 |
| fuites client | audite, aucun log ajouté | 0 |

## Invariants du plan

| Invariant | Preuve (lecture du code) |
|-----------|--------------------------|
| Aucun démarrage sans `blocked == false` | `startChapter` et `toggleAdventure` le vérifient ; lien, choix et Recommencer passent par `startChapter` |
| JSON borné, imbrication sans plantage | `LocalFolderRepository.readBounded` ; `StackOverflowError` attrapée dans `parseAdventure` |
| Parcours revalidé, boucle bornée | `Adventure.restore`, `AdventureProgress.goTo` |
| Un choix ne vaut qu'une fois | `choose` exige l'étape `Ask` et une option de ce choix |
| Aucun chemin construit | `chapters[id]`, nom exact trouvé dans le dossier |
| `chapters/` ni listé ni cherché | `adventure()` appelé avant `navigateInto`, désormais aussi podcasts activés |
| Menu parent protégé | `onOpenParentMenu` ouvre la saisie du code |

## Resume

Rien à corriger. Blocage par plage d'écoute constaté sur émulateur le 2026-12-21 : le chapitre en cours finit, le suivant ne démarre pas, l'écran de nuit masque l'aventure. Le quota passe par la même garde (`blocked`) et n'a pas été essayé.
