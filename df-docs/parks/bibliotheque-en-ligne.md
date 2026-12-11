---
status: open
phase: 3/4
parked: 2026-12-11
---

## Progression
Phase 1 terminée : 12 critères sur 12, connexion Koofr vérifiée sur la boîte le 2026-12-11.
Phase 2 codée (emprunter un livre) : 6 critères automatiques sur 6, 9 manuels à vérifier sur la boîte.
Phase 3 codée (retirer un livre) : 3 critères automatiques sur 3, 3 manuels à vérifier.

## Divergences vs plan
- Un livre emprunté recharge l'accueil seulement une fois la bibliothèque fermée (l'écran de chargement la recouvrait).
- Un livre emprunté puis supprimé de Koofr reste listé et retirable (sinon il restait coincé sur la boîte).

## Découvertes
- Le compte n'est enregistré que si Koofr l'accepte (sinon une faute de frappe écrasait le bon).
- La boîte tournait encore en 1.6 le 2026-12-11 : la 2.0 n'avait pas été installée.
- Le dossier de la boîte avait été autorisé en lecture seule : le parent doit le rechoisir une fois.
- Vérifié sur la boîte (MIUI) : `.nom.part` renommé, marque `.aroli` présente, 7 fichiers aux tailles de Koofr, coche verte à la réouverture (marque lue par SAF).

## À traiter
- Sur la boîte : les 9 critères manuels de la phase 2 et les 3 de la phase 3.
- Sur la boîte : emprunter un livre dont le nom contient `:` et noter le nom obtenu.
- Sur la boîte : après un test de connexion en échec, le mot de passe saisi reste dans le champ.
- « Tester la connexion » compte tous les dossiers ; la Bibliothèque ne montre que ceux avec audio.
- Avant d'offrir la boîte : changer le code parent `000000`.

## Prochaine action
Installer l'APK, dérouler les critères manuels ; puis `/df-review` et `/df-review-securite`.

## Fichiers touchés
- data/Library.kt, test/LibraryTest.kt — règles d'emprunt et tests
- data/LibraryStorage.kt, LibraryViewModel.kt, ui/LibraryScreen.kt — nouveaux
- AroliApp.kt, KidScreen.kt, MainActivity.kt, ui/StoryBoxScreen.kt, ui/StoryStrip.kt — bouton et écran
- data/AppSettings.kt, data/LocalFolderRepository.kt, data/PodcastRepository.kt — ajustements
- player/PlayerViewModel.kt, ui/PositionDialog.kt — arrêt du son et confirmation du retrait
