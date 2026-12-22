---
feature: livres-a-choix
plan: df-docs/plans/archives/2026-12-22-livres-a-choix-koofr.md
---

# Review securite — livres-a-choix-koofr

- **Date** : 2026-12-22
- **Diff** : `origin/main...feat/livres-a-choix-koofr`
- **Verdict** : ✅ RAS
- **Complement de** : `df-docs/reviews/2026-12-22-review-livres-a-choix-koofr.md`

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| 🟡 | inputs | `Library.kt:233-243` | Pas de plafond sur le nombre de chapitres : un compte Koofr peut lister des milliers de petits mp3, autant de créations SAF. Borné par le listing (2 Mo) et `checkedSize` ; le compte est celui du parent | Aucun pour l'instant (décision du plan) |
| 🟡 | inputs | `Library.kt:356-360` | `folder` n'est jamais lu sur le réseau, mais rien ne l'impose au type : un futur appelant pourrait y mettre une valeur libre | Déjà refusé à l'emprunt (`else -> throw`) et testé (`refuse un sous-dossier autre que celui des chapitres`) |

Skills de stack lus : aucun (stack Android/Kotlin + WebDAV Koofr, pas de skill de stack dans `~/.claude/skills/` ; `supabase-securite` hors sujet)

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| secrets | audite : aucun identifiant dans le diff, tests sur faux stockage, `LibraryCredentials` inchangé | 0 |
| inputs | audite : noms de chapitres via `childName` (enfant direct, même hôte, `isSafeName`) puis `CHAPTER_ID` + `.mp3` exact ; dossier cible constant ; `addPathSegment` encode `../` et `\` ; taille JSON ≤ 64 Ko annoncée, `copyExactly` impose la taille | 2 🟡 |
| auth | audite : PROPFIND de `chapters/` via `listLibrary`, même compte, HTTPS vers Koofr seulement (`libraryRequest`) | 0 |
| deps | audite : aucune dépendance ajoutée | 0 |
| fuites client | audite : aucun log ajouté, aucun nom réseau dans les messages d'erreur | 0 |

## Resume

Aucun bloquant ni point à corriger : les invariants du cadrage (nom de chapitre filtré avant toute écriture ou URL, sous-dossier constant, marque avant `chapters/`) sont tenus et testés. Deux remarques 🟡 sans action.
