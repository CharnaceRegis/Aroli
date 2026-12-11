# Review : duree-chapitres

- **Verdict** : approve
- **Diff** : `909d9ed~1...HEAD` (code : 13 fichiers, +440/−32 ; re-run après `f9b7bca` et `2712758` ; les commits antérieurs de la branche relèvent des PR #3, #4 et #5, déjà mergées)
- **Axes lances** : code, relevancy
- **Date** : 2026-12-11
- **Findings** : 0 critical, 0 warning, 11 minor

---

## Phases

Non lancé (pas de plan)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt:235` | Histoire isolée à la racine terminée : position remise à 0 mais pas de « lu », la carte perd son temps sans coche. | Retirer la garde `playingBook == null`. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt:390` | Règles de `seek` (fin de piste) et de reprise à l'enchaînement (`:195`) écrites dans le ViewModel, sans test unitaire. | Les sortir en fonctions pures dans `ListeningQuota.kt` et les tester. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/data/ListeningQuota.kt:17` | Piste de moins de 15 s : `nearEnd` vrai dès 0, marquée lue sans écoute. | Seuil `maxOf(durationMs - 15_000, durationMs / 2)`. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/ui/PositionDialog.kt:126` | Titre sur une ligne sans points de suspension : un titre long est coupé net (vu : « L'Île au »). | `overflow = TextOverflow.Ellipsis`. |
| 🟢 | rot | — | `app/src/main/java/com/aroli/storybox/data/PodcastRepository.kt:203` | Identifiant d'épisode construit à deux endroits (`:203`, `:211`) ; une divergence mettrait le compte à zéro sans erreur. | Une fonction `episodeId(sourceId, guid)`. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/data/LocalFolderRepository.kt:150` | Le calcul des durées d'un livre n'est pas annulable : un job annulé ouvre quand même tous les fichiers. | `ensureActive()` dans la boucle. |
| 🟢 | conform | — | `app/src/test/java/com/aroli/storybox/data/ListeningQuotaTest.kt:9` | Nom de test en anglais camelCase dans un fichier aux noms français entre accents graves ; double ligne vide. | Renommer, retirer une ligne vide. |
| 🟢 | fit | — | `app/src/main/java/com/aroli/storybox/ui/ParentCodeDialog.kt:33` | Hors diff, non mesuré : toujours un `AlertDialog`, atteignable par l'enfant ; la barre de navigation y apparaît probablement. | Vérifier sur l'appareil, puis réutiliser `KioskDialog`. |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-sortie-kiosque.md` | `trace: feature: « kiosque » n'apparaît que dans` ce fichier. | Aucun (consultatif). |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-livres.md` | `trace: feature: « livres-locaux » n'apparaît que dans` ce fichier. | Aucun (consultatif). |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-wifi.md` | `trace: feature: « wifi-kiosque » n'apparaît que dans` ce fichier. | Aucun (consultatif). |

---

## Verification

Non lancé
