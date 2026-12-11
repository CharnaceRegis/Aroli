# Review : duree-chapitres

- **Verdict** : changes-requested
- **Diff** : `909d9ed~1...909d9ed` (13 fichiers, +397/−31 ; les commits antérieurs de la branche relèvent des PR #3, #4 et #5, déjà mergées)
- **Axes lances** : code, relevancy
- **Date** : 2026-12-11
- **Findings** : 0 critical, 3 warning, 8 minor

---

## Phases

Non lancé (pas de plan)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟡 | code | — | `app/src/main/java/com/aroli/storybox/ui/PositionDialog.kt:86` | Barre de navigation visible pendant les deux dialogues (mesuré sur le Redmi 9 : `ITYPE_NAVIGATION_BAR` contrôlée par la fenêtre du dialogue, `visible=true`). Cause probable : `hide()` appelé avant que la fenêtre ait le focus. | Remasquer à la prise de focus de la fenêtre du dialogue, comme `MainActivity.onWindowFocusChanged` ; vérifier sur l'appareil. |
| 🟡 | fit | — | `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt:496` | Enchaînement automatique : le chapitre suivant démarre à 0 et son temps retenu est écrasé après 5 s. Contredit « chaque chapitre garde le temps écoulé ». | Sur `MEDIA_ITEM_TRANSITION_REASON_AUTO`, sauter à la position retenue du chapitre. |
| 🟡 | code | — | `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt:383` | `seek` n'applique pas la règle de fin : curseur au bout → position = durée, sans « lu » ; la piste se termine dès sa préparation (déduit du code, non essayé). | Dans les 15 dernières secondes : marquer lu et retenir 0. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt:228` | Histoire isolée à la racine terminée : position remise à 0 mais pas de « lu », la carte perd son temps sans coche. | Retirer la garde `playingBook == null`. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/data/ListeningQuota.kt:17` | Piste de moins de 15 s : `nearEnd` vrai dès 0, marquée lue sans écoute. | Seuil `maxOf(durationMs - 15_000, durationMs / 2)`. |
| 🟢 | rot | — | `app/src/main/java/com/aroli/storybox/data/PodcastRepository.kt:203` | Identifiant d'épisode construit à deux endroits (`:203`, `:211`) ; une divergence mettrait le compte à zéro sans erreur. | Une fonction `episodeId(sourceId, guid)`. |
| 🟢 | code | — | `app/src/main/java/com/aroli/storybox/data/LocalFolderRepository.kt:150` | Le calcul des durées d'un livre n'est pas annulable : un job annulé ouvre quand même tous les fichiers. | `ensureActive()` dans la boucle. |
| 🟢 | conform | — | `app/src/test/java/com/aroli/storybox/data/ListeningQuotaTest.kt:9` | Nom de test en anglais camelCase dans un fichier aux noms français entre accents graves ; double ligne vide. | Renommer, retirer une ligne vide. |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-sortie-kiosque.md` | `trace: feature: « kiosque » n'apparaît que dans` ce fichier. | Aucun (consultatif). |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-livres.md` | `trace: feature: « livres-locaux » n'apparaît que dans` ce fichier. | Aucun (consultatif). |
| 🟢 | conform | — | `df-docs/plans/2026-12-10-wifi.md` | `trace: feature: « wifi-kiosque » n'apparaît que dans` ce fichier. | Aucun (consultatif). |

---

## Verification

Non lancé
