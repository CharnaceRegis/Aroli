---
status: open
phase: 2/2
parked: 2026-12-11
---

## Progression
Phases 1 et 2 codées dans le même jeu de changements, testées sur la boîte (APK installé à la main). `/df-assert` (agent vierge) : 2 critères unit ✅, 10 manuels ⚠️. Cochés : texte qui s'écrit, icônes une à une, bouton « i » à droite, test unit des deux règles. Restent à voir sur la boîte : toucher qui saute à la fin, lancement suivant sans présentation, quitter en route, case du menu parent, nuit pendant la présentation, « i » qui repousse la veille, retour de « i » sans changer le réglage.

## Divergences vs plan
- Ligne COVER retirée de la liste (l'image n'est pas celle des histoires, demande de l'utilisateur).
- Pas de bouton « C'est parti » : la flèche de retour retournée (`aroli_retour_arrow`, scaleX = -1) fait « suivant ».
- Pas de croix pour « i » : la flèche de retour dans son sens d'origine, en bas à gauche.
- « i » rejoue la liste avec son animation (pop, descriptions lettre à lettre) sans le texte d'accueil, au lieu de l'afficher d'un coup.
- Ligne `INFO` (« Revoir cette présentation ») ajoutée à la liste, entre la graine et les réglages.
- Étoiles de l'ouverture réutilisées derrière les deux écrans (`Starfield` dans `LoadingScreen.kt`), pause du texte portée à 4,5 s.
- `aroli_info.jpg` réduit à 256 px.

## Décisions de rendu
- La fenêtre démarre ~75 px à droite du bord gauche (encoche paysage) : `PresentationScreen` lit `getLocationOnScreen` et rend cette largeur à droite pour centrer sur l'écran. Les autres écrans ne sont pas touchés.

## Prochaine action
Valider sur la boîte les critères manuels restants, puis `/df-review`, puis clôturer le plan (retrospective, archivage). Avant d'offrir la boîte : recocher « Montrer la présentation » (défaut « oui », la boîte actuelle la montrera une fois).

## Fichiers touchés
- data/Presentation.kt, PresentationTest.kt — règles pures et preuve
- data/AppSettings.kt, CurrentSettings.kt, ParentMenu.kt, ui/ParentSettingsScreen.kt — réglage et case parent
- ui/PresentationScreen.kt, ui/LoadingScreen.kt — écran, ciel étoilé partagé
- AroliApp.kt, KidScreen.kt, ui/StoryBoxScreen.kt — branches d'écran et bouton « i »
- res/drawable-nodpi/aroli_info.jpg — image du bouton
