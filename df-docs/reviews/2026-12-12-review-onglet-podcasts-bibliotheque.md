---
feature: bibliotheque-en-ligne
plan: df-docs/plans/2026-12-12-onglet-podcasts-bibliotheque.md
---

# Review : onglet-podcasts-bibliotheque

- **Verdict** : approve
- **Diff** : `main...HEAD`
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-12
- **Findings** : 0 critical, 0 warning, 6 minor

---

## Phases

### Phase 1 — règles et réglage

- [x] Rien d'enregistré, podcasts activés : connues non masquées empruntées — `PodcastBorrow.kt:15`, `PodcastBorrowTest.kt`
- [x] Rien d'enregistré, podcasts désactivés : aucune — `PodcastBorrow.kt:15`
- [x] Un réglage enregistré (même vide) l'emporte — `PodcastBorrow.kt:15` (`stored ?:`)
- [x] Plafond de 30 ; retirer une absente ne change rien — `PodcastBorrow.kt:24-28`
- [x] `adresse nom`, ligne sans nom, adresse intégrée gardée — `PodcastList.kt:24-38`, `PodcastListTest.kt`
- [x] Plafond de lecture 30 / 100 — `PodcastList.kt:22` (`limit`), `PodcastBorrow.kt:36`
- [x] Build et tests verts — `testDebugUnitTest assembleRelease lintDebug` exit 0 (106 tests)

### Phase 2 — l'onglet et l'accueil

- [x] Boîte neuve : bouton visible, 3 émissions, Livres invite à connecter Koofr — `AroliApp.kt:80`, `LibraryScreen.kt` (tab par défaut)
- [x] L'accueil n'ajoute que les empruntées — `PodcastRepository.kt` (`loadBorrowed`), `PodcastRepositoryTest.kt`
- [x] Épisode téléchargé lisible sans Wi-Fi — vérifié émulateur (manuel)
- [x] Emprunter ajoute à l'accueil — `LibraryViewModel.kt:228`, vérifié émulateur
- [x] Un dossier qui ouvre tous les épisodes, sans téléchargement à l'emprunt — vérifié émulateur
- [ ] Retirer garde épisodes et positions ; ré-emprunter les restitue — manuel non encore joué (`LibraryViewModel.kt:231`, le code ne touche que le réglage)
- [x] Mise à jour d'une boîte en service : mêmes émissions — `homePodcasts` (`RepositoryFactory.kt:20`), vérifié émulateur
- [ ] Données effacées, podcasts activés : accueil sans podcast — manuel non encore joué (`borrowedSources` : `stored == null`, `known` vide hors migration)
- [x] Menu parent sans « Émissions n/m », interrupteur conservé — `ParentSettingsScreen.kt:188`
- [x] Build et tests verts — exit 0

### Phase 3 — libérer l'espace

- [x] `episodesSize` — `PodcastRepository.kt:123`, `PodcastRepositoryTest.kt`
- [x] `freeEpisodes` : épisodes et `.part` de l'émission seulement — `PodcastRepository.kt:128`, `PodcastRepositoryTest.kt`
- [x] Bouton seulement si des épisodes, avec leur taille — `LibraryScreen.kt` (`PodcastCard`), vérifié émulateur
- [ ] Libérer une émission retirée rend de l'espace ; ré-emprunter garde les positions — manuel non encore joué (`LibraryViewModel.kt:234-245`)
- [x] Build et tests verts — exit 0

### Phase 4 — catalogue sur Koofr

- [x] Fichier lu / 404 / erreur ou sans adresse valide — `PodcastBorrow.kt:46`, `PodcastBorrowTest.kt`, `LibraryTest.kt`
- [x] Adresse non https ou ligne illisible ignorée — `PodcastList.kt:28`, `PodcastListTest.kt`
- [x] `podcasts.txt` Koofr lu sans copie dans le téléphone — confirmé par l'utilisateur
- [x] Sans `podcasts.txt` : 3 émissions en dur — vérifié émulateur
- [x] Koofr injoignable : message, sans plantage — vérifié émulateur (Wi-Fi coupé)
- [x] README décrit `podcasts.txt` Koofr et l'onglet — `README.md`
- [x] Mot de passe seulement vers l'hôte Koofr — `Library.kt:154` (`libraryRequest` seul constructeur)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | fit | 2 | `LibraryViewModel.kt:145`, `RepositoryFactory.kt:26` | Interrupteur « Podcasts pour enfants » coupé : `borrowedPodcasts` reste rempli, la carte montre encore « Retirer » alors que l'accueil n'affiche rien | Griser ou masquer la coche quand `podcastsEnabled` est faux, ou laisser tel quel (le parent coupe volontairement) |
| 🟢 | code | 4 | `LibraryViewModel.kt:118` | `fetchCatalogue` s'attend avant `listLibrary` : un Koofr lent retarde l'affichage des livres (jusqu'à 30 s de `callTimeout`) | Lancer le catalogue en parallèle (`async`) si la latence se vérifie |
| 🟢 | rot | 3 | plan `df-docs/plans/2026-12-12-onglet-podcasts-bibliotheque.md` (phase 3 « Quoi ») | Le plan dit `RemoveDialog` ; le code utilise `FreeSpaceDialog` (`PositionDialog.kt:114`) | Corrigé à la clôture du plan (rétrospective) |
| 🟢 | conform | 2 | `LibraryViewModel.kt:15-40` | Imports non triés (`CatalogueResponse`, `episodesSize`, `freeEpisodes` hors ordre alphabétique) | Trier |
| 🟢 | rot | 2 | `CurrentSettings.kt:22`, `AppSettings.kt:176` | `hiddenPodcasts` ne sert plus qu'à la migration : documenté en commentaire et dans le hors-scope du plan | Aucun, à retirer avec la clé dormante plus tard |
| 🟢 | functional | — | trace | Consultatif `check-trace.sh` : les `feature:` « kiosque », « livres-locaux », « presentation-aroli », « reglages-parents », « wifi-kiosque » n'apparaissent que dans un plan chacun | Aucun, sans lien avec ce diff |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 90% (26/29) |
| Fichiers verifies | 16 fichiers Kotlin principaux relus ligne à ligne ; 4 fichiers de tests parcourus ; README, plan, park et images non relus ligne à ligne |
| Non coches | 3 critères manuels (phase 2 : retirer garde épisodes/positions ; données effacées sans podcast ; phase 3 : libérer une émission retirée) — not-applicable au verdict, à jouer sur l'émulateur avant le cadeau |
| Hors plan | `StoryStrip.kt` (liseret doré), `StoryBoxScreen.kt` (`FilterButton` internal, médaillons des onglets), `aroli_liseret.png`, `aroli_reglages.jpg` remplacée, `aroli_accueil_vide.jpg` et `ic_set_expand.xml` supprimés, README refait — tous demandés par l'utilisateur et listés dans le park |
