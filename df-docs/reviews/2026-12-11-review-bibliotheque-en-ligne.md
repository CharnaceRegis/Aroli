---
feature: bibliotheque-en-ligne
plan: df-docs/plans/2026-12-11-bibliotheque-en-ligne.md
---

# Review : bibliotheque-en-ligne (phase 1)

- **Verdict** : approve
- **Diff** : `origin/main...HEAD` (c76d6af, 2a55031) et correctif non commité
- **Axes lancés** : code, functional, relevancy
- **Date** : 2026-12-11
- **Findings** : 0 critical, 0 warning, 5 minor (1 warning et 2 minor corrigés)

---

## Phases

### Phase 1 — connexion à Koofr

- [x] `PROPFIND` : enfants directs, nom décodé, type, taille — `data/Library.kt:66-84`, `LibraryTest.kt:31-46`
- [x] 🔒 Réponse trop grosse ou `<!DOCTYPE` refusée — `data/Library.kt:50`, `:122`, `LibraryTest.kt:56-62`
- [x] 🔒 `href` comparé sur schéma, hôte, port, segments — `data/Library.kt:76-82`, `LibraryTest.kt:64-80`
- [x] 🔒 Noms dangereux refusés après décodage — `data/Library.kt:43-44`, `LibraryTest.kt:82-95`
- [x] 🔒 `Authorization` pour `https://app.koofr.net:443` seulement — `data/Library.kt:92-98`, `LibraryTest.kt:97-112`
- [x] 🔒 Aucun intercepteur OkHttp — grep du plan, exit 0
- [x] 🔒 Client dédié, `followSslRedirects(false)`, pas d'identifiant en URL — `data/Library.kt:102-107`, `:20`
- [x] 🔒 `CurrentSettings` sans mot de passe — `CurrentSettings.kt:31-33`
- [x] 🔒 Champ masqué, `remember`, mot de passe jamais réaffiché — `ui/ParentSettingsScreen.kt:449-450`, `:480`
- [x] 🔒 Mot de passe hors messages et journaux, pas de vrai compte dans tests et `df-docs` — `data/Library.kt:138-147`, `LibraryTest.kt:12`
- [x] 🔒 `allowBackup="false"` — `AndroidManifest.xml:21`
- [x] Sur la boîte : nombre de livres, mauvais mot de passe et Wi-Fi coupé distincts — constaté par CRegis le 2026-12-11

---

## Findings

| Sev | Kind | Phase | Fichier | Problème | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | fit | 1 | `data/Library.kt:140` | Tout dossier compte comme livre ; la phase 2 n'offrira que ceux qui ont de l'audio, le nombre pourra différer. | Revoir le message en phase 2. |
| 🟢 | rot | 1 | `data/Library.kt:48-62` | Même durcissement XML que `data/PodcastFeed.kt:26-44` (DOCTYPE, BOM, trois `catch`). | Extraire un `parseXml` commun si un troisième lecteur apparaît. |
| 🟢 | conform | - | `df-docs/plans/2026-12-10-sortie-kiosque.md` | trace: feature « kiosque » n'apparaît que là. | Hors de ce diff. |
| 🟢 | conform | - | `df-docs/plans/2026-12-10-livres.md` | trace: feature « livres-locaux » n'apparaît que là. | Hors de ce diff. |
| 🟢 | conform | - | `df-docs/plans/2026-12-10-wifi.md` | trace: feature « wifi-kiosque » n'apparaît que là. | Hors de ce diff. |

---

## Corrigés depuis le premier passage

| Finding | Correctif | Preuve |
|---------|-----------|--------|
| 🟡 Règle d'enregistrement sans test | `checkLibraryAccount` dans `data/Library.kt:156` | `LibraryTest.kt` : garde retirée → 1 test sur 56 échoue ; remise → build, tests et lint exit 0 |
| 🟢 Champ vidé après un échec | vidé seulement si `check.ok` | relecture ; pas encore vu sur la boîte |
| 🟢 Ordre des imports | `ParentMenu.kt` reclassé | relecture |

---

## Verification

| Métrique | Valeur |
|----------|--------|
| Vérifié | 100% (12/12) |
| Fichiers vérifiés | `data/Library.kt`, `data/AppSettings.kt`, `CurrentSettings.kt`, `ParentMenu.kt`, `ui/ParentSettingsScreen.kt`, `AndroidManifest.xml`, `LibraryTest.kt` |
| Non cochés | aucun |
| Hors plan | enregistrement du compte seulement en cas de succès ; note de publication (dépôt privé tant que le web n'est pas revu) |
