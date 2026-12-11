# Review : filtres-contenu (branche entière)

- **Verdict** : changes-requested
- **Diff** : `main...HEAD` (38 commits, 78 fichiers, +4049 / −1252)
- **Axes lancés** : code, functional, relevancy
- **Date** : 2026-12-11
- **Findings** : 0 critical, 5 warning, 17 minor
- **Plans** : duree-ecoute, plages-horaires, livres, podcasts, podcasts-fichier, sortie-kiosque, wifi (`df-docs/plans/2026-12-10-*.md`)

---

## Phases

### duree-ecoute, phase unique

- [x] Autre jour non compté, limite 0 jamais bloquante, limite bloquante — `data/ListeningQuota.kt:24,28`, `ListeningQuotaTest`
- [x] Grâce de 5 min puis fondu — `player/PlayerViewModel.kt:161-167,233-245`
- [x] Avertissements à 30, 15, 5 et 1 min — `data/ListeningQuota.kt:14`, `ui/TimeWarningBanner.kt:22`
- [x] Reprise de position — `data/ListeningQuota.kt:17`, `player/PlayerViewModel.kt:247-253,436`
- [ ] Compteur conservé après redémarrage — appareil réel (`fix`)

### plages-horaires, phase 1

- [x] Plages 1 et 2, début inclus, fin exclue — `data/ListeningHours.kt:18-26`, `ListeningHoursTest.kt:20`
- [x] Minutes restantes : le plus court des deux — `data/ListeningQuota.kt:7`, `ListeningHoursTest.kt:31`
- [x] Reprise de l'ancien mode nuit — `data/ListeningHours.kt:66`, `ListeningHoursTest.kt:65`
- [x] Reprise d'un mode nuit de jour — `data/ListeningHours.kt:66`, `ListeningHoursTest.kt:73`
- [x] Reprise calculée à la lecture, sans écriture — `data/ListeningHours.kt:82`, `ListeningHoursTest.kt:83`
- [x] Réglage illisible : repli sans plantage — `data/ListeningHours.kt:45`
- [x] Un seul `LocalDateTime.now()` — `player/PlayerViewModel.kt:104-109,118`
- [ ] Rien ne démarre avant lecture des réglages ni hors plage — code en `player/PlayerViewModel.kt:120-122,356`, téléphone (`fix`)

### plages-horaires, phase 2

- [ ] Interrupteur et 2 plages par jour — téléphone (`fix`)
- [ ] Horloge Android, refus d'une fin avant le début, 00:00 = minuit — règle en `data/ListeningHours.kt:12` et `ListeningHoursTest.kt:50`, horloge au téléphone (`fix`)
- [x] Copier sur tous les jours — `data/ListeningHours.kt:37`, `ListeningHoursTest.kt:44`
- [ ] Écran de nuit hors plage, menu parent accessible — code en `AroliApp.kt:156-163`, téléphone (`fix`)

### livres

- [x] Ordre naturel des noms numérotés — `NaturalOrderTest.kt:8`, build du 2026-12-11 exit 0 (case à cocher)
- [ ] Défilement et flèche retour — téléphone (`fix`)
- [x] Titres sans `_` ni nom répété — `data/Titles.kt:4,7`, `TitlesTest.kt:8,13,25` (case à cocher)
- [ ] Couverture de dossier — code en `data/LocalFolderRepository.kt:75,115-120`, téléphone (`fix`)
- [ ] Enchaînement des chapitres, arrêt si temps écoulé — code en `player/PlayerViewModel.kt:164,439-445`, téléphone (`fix`)
- [ ] Coches de lecture — code en `player/PlayerViewModel.kt:191-208`, `ui/StoryStrip.kt:123`, téléphone (`fix`)
- [ ] Rouvrir un livre au même point — code en `player/PlayerViewModel.kt:394,446`, téléphone (`fix`)

### podcasts, phase 1

- [ ] « Au plus 20 épisodes » — critère remplacé : tous les épisodes sont gardés, `PodcastFeedTest.kt:39` (`not-applicable`, plan à corriger)
- [x] Épisode sans audio ou non HTTPS écarté — `data/PodcastFeed.kt:50-64`, `PodcastFeedTest.kt:49,64`
- [x] XML invalide, imbriqué ou DOCTYPE refusé — `data/PodcastFeed.kt:23`, `PodcastFeedTest.kt:71,78,85`
- [x] Vrais flux lus sur le Redmi 9 — manuel, coché au plan

### podcasts, phase 2

- [x] Interrupteur coupé : accueil inchangé — manuel, coché au plan
- [x] Interrupteur activé : dossiers avec pochette — manuel, coché au plan
- [x] Retour vers l'accueil — manuel, coché au plan
- [x] Lecture en Wi-Fi — manuel, coché au plan
- [x] Sans réseau : message, appli stable — manuel, coché au plan

### podcasts, phase 3

- [x] Fichier incomplet ou trop gros jamais gardé — `data/PodcastRepository.kt:76`, `PodcastRepositoryTest.kt:80`
- [x] Lecture locale et purge — `data/PodcastRepository.kt:110,224`, `PodcastRepositoryTest.kt:100`
- [x] Lecture en mode avion — manuel, coché au plan
- [ ] Progression puis coche, conservée après redémarrage — téléphone (`fix`)
- [ ] Wi-Fi coupé pendant un téléchargement — réseau réel (`fix`)

### podcasts-fichier

- [x] Lignes ignorées (vides, `#`, `http:`, `file:`, doublons) — `data/PodcastList.kt:18`, `PodcastListTest.kt:9`
- [x] 30 adresses au plus — `PodcastListTest.kt:29`
- [ ] Fichier absent : podcasts d'origine — téléphone (`fix`)
- [ ] Adresse ajoutée : podcast visible — téléphone (`fix`)
- [ ] Ligne effacée : podcast retiré — téléphone (`fix`)

### sortie-kiosque

- [ ] Bouton absent sans Device Owner — code en `ui/ParentSettingsScreen.kt:362`, `ParentMenu.kt:60`, téléphone (`fix`)
- [ ] Device Owner retiré après confirmation — code en `kiosk/KioskMode.kt:41-56`, `ui/ParentSettingsScreen.kt:397-405`, activation à valider (`fix`)
- [x] Build, tests et lint passent — `sh ./gradlew testDebugUnitTest assembleDebug lintDebug -q`, exit 0 le 2026-12-11 (case à cocher)

### wifi

- [x] Réseaux triés, sans doublon ni nom vide — `data/WifiNetworks.kt:30`, `WifiNetworksTest.kt:10`
- [ ] Liste en kiosque sans fenêtre système — matériel (`fix`)
- [ ] Bon mot de passe : connecté, kiosque actif — matériel (`fix`)
- [ ] Mauvais mot de passe : message, ancien réseau — matériel (`fix`)
- [ ] Sans Device Owner : message clair — matériel (`fix`)
- [ ] Mauvais mot de passe puis redémarrage — matériel (`fix`)
- [ ] Fermeture pendant une tentative — matériel (`fix`)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟡 | code (error-handling) | podcasts 2 | `player/PlayerViewModel.kt:361-364,433-455` | `preparePlayback` abandonne ou échoue, l'appelant met quand même `playWhenReady = true` : l'histoire précédente reprend sous « Indisponible hors ligne » | Retourner un `Boolean`, ne lancer la lecture que si `true` — **corrigé le 2026-12-11** |
| 🟡 | code (code-health) | livres | `player/PlayerViewModel.kt:386-395`, `ui/StoryStrip.kt:105` | Double appui sur un dossier : deux entrées d'historique, retour à presser deux fois | Ignorer l'appui tant qu'une ouverture est en cours — **corrigé le 2026-12-11** |
| 🟡 | code (security) | sortie-kiosque | `ui/ParentCodeDialog.kt:31`, `util/VersionInfo.kt:43` | Code de secours parent en dur, identique partout, non modifiable, affiché dans les notes de version, dépôt public | Conservé : décision utilisateur du 2026-12-11 |
| 🟡 | code (frontend) | hors plan | `ui/ParentSettingsScreen.kt:91,246-256` | Champ de veille : enregistrement à chaque frappe avec repli `10`, impossible d'effacer pour ressaisir | N'enregistrer qu'une valeur valide, ou à la perte du focus — **corrigé le 2026-12-11** |
| 🟡 | functional | hors plan | `ui/ManageStoriesScreen.kt:271-282` | « Tout cocher » et « Tout décocher » remplacent toute la sélection par la seule vue filtrée | `selectedIds + filtered` et `selectedIds - filtered` — **corrigé le 2026-12-11** |
| 🟢 | code (error-handling) | préexistant | `data/GitHubContentRepository.kt:139-144,189-196` | Téléchargement écrit dans le fichier final : un fichier tronqué passe pour complet | Fichier `.part` puis renommage |
| 🟢 | code (error-handling) | livres | `data/LocalFolderRepository.kt:90`, `player/PlayerViewModel.kt:322-323` | Permission SAF perdue : `SecurityException` non interceptée (plausible, non reproduit) | `try/catch`, liste vide et message |
| 🟢 | fit | podcasts 2 | `AroliApp.kt:101`, `player/PlayerViewModel.kt:315-320` | Rafraîchissement des flux au démarrage : un enfant déjà dans un dossier est renvoyé à l'accueil | Recharger sans vider `parents` |
| 🟢 | rot | hors plan | `player/PlayerViewModel.kt:337-350`, `data/AppSettings.kt:20,37,74,190-192` | Code mort : `loadWithInitialStories`, `BACKUP_PARENT_CODE`, `allowAiStories` | Supprimer |
| 🟢 | rot | hors plan | `app/build.gradle.kts:87,102` | `media3-session` et `documentfile` non importées | Retirer |
| 🟢 | rot | hors plan | `util/VersionInfo.kt:16-59` | Notes de version arrêtées à 1.1, appli en 1.6 | Mettre à jour ou supprimer |
| 🟢 | rot | hors plan | `ui/ManageStoriesScreen.kt:12-13,53,64-67` | Commentaire « null = tout coché » faux (traité comme vide), imports inutilisés | Aligner code et commentaire, retirer les imports |
| 🟢 | rot | hors plan | `ui/ParentSettingsScreen.kt:53,105,196` | Mentions des filtres IA obsolètes | Mettre à jour |
| 🟢 | code (performance) | hors plan | `ui/BatteryIndicator.kt:133-145` | Animation infinie active même batterie non faible | Ne la créer que si `lowBattery` |
| 🟢 | code (code-health) | plages-horaires 2 | `ui/SleepModeScreen.kt:25,36` | `clickable` dupliqué parent et enfant, `Column` inutile | Un seul `clickable` |
| 🟢 | code (standards) | hors plan | `AroliApp.kt:74` | `String.format` sans `Locale` (lint `DefaultLocale`) | Passer la `Locale` |
| 🟢 | code (security) | duree-ecoute | `app/src/main/AndroidManifest.xml:13` | `allowBackup="true"` : le code parent part dans la sauvegarde | `allowBackup="false"` |
| 🟢 | code (error-handling) | wifi | `data/WifiNetworks.kt:56-81` | Activité tuée dialogue ouvert : la localisation reste activée | Persister l'état et le restaurer au démarrage |
| 🟢 | rot | podcasts | `df-docs/plans/2026-12-10-podcasts.md:51,98` | Plan dépassé : 20 épisodes, six podcasts, flèches | Mettre à jour le plan |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-sortie-kiosque.md` | trace: feature: « kiosque » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-livres.md` | trace: feature: « livres-locaux » n'apparaît que dans ce plan | Consultatif |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-wifi.md` | trace: feature: « wifi-kiosque » n'apparaît que dans ce plan | Consultatif |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 55% (29/53) |
| Fichiers verifies | `player/PlayerViewModel.kt`, `AroliApp.kt`, `KidScreen.kt`, `ParentMenu.kt`, `ui/`, `data/`, `kiosk/`, `util/VersionInfo.kt`, manifeste, `app/build.gradle.kts`, tests unitaires |
| Non coches | 23 critères manuels — `fix` (voir Phases) ; « Au plus 20 épisodes » — `not-applicable` |
| Hors plan | filtres livres/podcasts, bande centrée, interface en français, m4b, thème `AroliTheme`, indicateur de batterie, découpage de `MainActivity.kt` |
