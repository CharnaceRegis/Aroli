---
status: open
phase: 1/4
parked: 2026-12-11
---

## Progression
Phase 1 terminée : 12 critères sur 12, connexion Koofr vérifiée sur la boîte le 2026-12-11.

## Découvertes
- Le compte n'est enregistré que si Koofr l'accepte (sinon une faute de frappe écrasait le bon).
- La boîte tournait encore en 1.6 le 2026-12-11 : la 2.0 n'avait pas été installée.

## À traiter
- Vérifier sur la boîte qu'après un échec le mot de passe saisi reste dans le champ.
- En phase 2 : nombre de livres = dossiers avec audio ; gérer un nom trop long à la création.
- Avant d'offrir la boîte : changer le code parent `000000`.

## Prochaine action
Commiter le correctif, puis phase 2 (emprunter un livre) sur sa propre branche. PR de la phase 1 à la demande.

## Fichiers touchés
- app/src/main/java/com/aroli/storybox/data/Library.kt — WebDAV (nouveau)
- app/src/test/java/com/aroli/storybox/data/LibraryTest.kt — tests (nouveau)
- data/AppSettings.kt, CurrentSettings.kt, ParentMenu.kt, ui/ParentSettingsScreen.kt — compte et carte parent
- AndroidManifest.xml — allowBackup="false"
