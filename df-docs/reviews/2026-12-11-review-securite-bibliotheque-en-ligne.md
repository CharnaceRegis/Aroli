---
feature: bibliotheque-en-ligne
plan: df-docs/plans/2026-12-11-bibliotheque-en-ligne.md
---

# Review securite — bibliotheque-en-ligne (phase 1)

- **Date** : 2026-12-11
- **Diff** : `origin/main...HEAD`, branche `feat/bibliotheque-en-ligne`
- **Verdict** : ✅ RAS
- **Complement de** : `df-docs/reviews/2026-12-11-review-bibliotheque-en-ligne.md`

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| 🟡 | auth | `ui/ParentSettingsScreen.kt:467` | L'e-mail du compte Koofr s'affiche pour qui connaît le code parent, `000000` par défaut. Le mot de passe, lui, n'est jamais réaffiché. | Changer le code avant d'offrir la boîte. |
| 🟡 | fuites client | `data/AppSettings.kt:56`, `AndroidManifest.xml:21` | À partir d'Android 12, `allowBackup="false"` ne bloque pas le transfert d'appareil à appareil chez certains constructeurs. La boîte (Android 11) n'est pas concernée. | Ajouter des `dataExtractionRules` si la boîte change d'appareil. |
| 🟡 | inputs | `data/Library.kt:43-44` | `isSafeName` ne borne pas la longueur. Sans effet en phase 1 (les noms sont seulement comptés). | En phase 2, gérer l'échec de création d'un dossier ou fichier. |

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| secrets | audite : seul un compte fictif dans les tests, aucun e-mail réel ni clé dans les lignes ajoutées | 0 |
| inputs | audite : taille et DOCTYPE refusés sur la chaîne réellement parsée, `href` et noms filtrés | 1 |
| auth | audite : Basic sur HTTPS Koofr seulement ; OkHttp 4.12.0 retire `Authorization` au changement d'hôte, de port ou de schéma (bytecode lu) | 1 |
| supabase | skip (non applicable) | — |
| deps | audite : aucun fichier Gradle modifié, aucune nouvelle dépendance | 0 |
| fuites client | audite : aucun journal, mot de passe absent de `CurrentSettings` et de l'état sauvegardé | 1 |

## Resume

Aucun bloquant ni point à corriger. Le mot de passe d'application ouvre tout le compte Koofr et reste en clair sur la boîte : choix acté par l'ADR 001, compte réservé à Aroli.
