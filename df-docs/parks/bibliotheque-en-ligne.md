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

## Prochaine action
Phase 2 : emprunter un livre (liste, téléchargement dans Documents/aroli).

## Fichiers touchés
- app/src/main/java/com/aroli/storybox/data/Library.kt — WebDAV (nouveau)
- app/src/test/java/com/aroli/storybox/data/LibraryTest.kt — tests (nouveau)
- data/AppSettings.kt, CurrentSettings.kt, ParentMenu.kt, ui/ParentSettingsScreen.kt — compte et carte parent
- AndroidManifest.xml — allowBackup="false"
