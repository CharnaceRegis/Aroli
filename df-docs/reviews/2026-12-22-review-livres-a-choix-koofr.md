---
feature: livres-a-choix
plan: df-docs/plans/archives/2026-12-22-livres-a-choix-koofr.md
---

# Review : livres-a-choix (étape 2, emprunt depuis Koofr)

- **Verdict** : approve
- **Diff** : `origin/main...feat/livres-a-choix-koofr`
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-22
- **Findings** : 0 critical, 0 warning, 10 minor

---

## Phases

### Phase 1 — choisir et emprunter les fichiers d'une aventure

- [x] `choices.json` + `chapters/c1.mp3` → JSON + chapitre dans `chapters` — `Library.kt:233`, test `retient d'une aventure le JSON, les images et les chapitres`
- [x] Sans JSON ou sans chapitre valide : liste vide — `Library.kt:234-240`, test `une aventure sans JSON ou sans chapitre n'est pas listée`
- [x] Noms hors `CHAPTER_ID`, `.MP3`, `.ogg`, sous-dossier ignorés — `Library.kt:237`, test `ignore les chapitres que la boîte ne lirait pas`
- [x] JSON annoncé > 64 Ko refusé — `Library.kt:235`, test `refuse un JSON annoncé au-delà de 64 Ko`
- [x] Livre ordinaire inchangé — `LibraryViewModel.kt:211` (`bookFiles` hors aventure), tests `bookFiles` existants verts
- [x] `bookUrl` avec sous-dossier, sans dossier inchangé — `Library.kt:379-380`, test `l'adresse d'un fichier passe par son sous-dossier`
- [x] Marque d'abord, JSON à la racine, chapitres dans `chapters/`, renommage — `Library.kt:352-368`, test `emprunte une aventure avec ses chapitres dans leur dossier`
- [x] Chapitre tronqué : `.part` effacé, pas de renommage — test `un chapitre incomplet efface toute l'aventure`
- [x] Émulateur : emprunt, lecture, « Retirer » efface `chapters/` — essai du 2026-12-22 (manuel)

### Phase 2 — documentation

- [x] README ne dit plus que la bibliothèque ne télécharge pas les aventures — `README.md:82,86`

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | rot | 1 | `df-docs/plans/archives/2026-12-22-livres-a-choix-koofr.md` | Le « Quoi » annonce `createFolder(parentId, name)` et `createFolder(part, "chapters")` ; le code a `createFolder(name, parentId)` | Aligner le texte du plan sur la signature, ou laisser (plan archivé) |
| 🟢 | rot | 1 | `LibraryViewModel.kt:186,209` | `isAdventureListing` évalué deux fois par livre (dans `chaptersOf` puis dans `mapNotNull`) | Acceptable (liste courte) ; sinon porter le booléen dans le `Triple` |
| 🟢 | conform | 1 | `LibraryViewModel.kt:18-21` | Imports ajoutés hors ordre alphabétique | Laisser : le bloc existant n'est pas trié non plus |
| 🟢 | fit | — | `ui/AdventureScreen.kt` | Hors surface initiale du plan ; couvert par la décision ajoutée après l'essai | Aucun |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-sortie-kiosque.md` | trace: feature « kiosque » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-livres.md` | trace: feature « livres-locaux » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-11-presentation-aroli.md` | trace: feature « presentation-aroli » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-11-refonte-reglages-parents.md` | trace: feature « reglages-parents » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-10-wifi.md` | trace: feature « wifi-kiosque » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/adr/001-bibliotheque-en-ligne.md` | trace: ADR non relié aux plans `2026-12-11-bibliotheque-en-ligne.md` et `2026-12-12-webdav-ouvert.md` | Ajouter `plan: [..]` dans l'ADR au passage |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (10/10) |
| Fichiers verifies | `Library.kt`, `LibraryStorage.kt`, `Adventure.kt`, `LibraryViewModel.kt`, `AdventureScreen.kt`, `LibraryTest.kt`, `README.md` |
| Non coches | aucun |
| Hors plan | `ui/AdventureScreen.kt` (flèche, tailles), tracé par une décision du plan |
