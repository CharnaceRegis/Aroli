---
assignee: CRegis
created: 2026-12-11
sensible: non
status: implemented
feature: dossier-premier-lancement
adr: —
chantier: —
---

# Choix du dossier des histoires au premier lancement

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

Sur une boîte neuve, l'accueil vide invite les parents à choisir le dossier des
histoires : un bouton « Choisir le dossier » ouvre le sélecteur système sur
`Documents`, sans passer par le menu parent. N'importe quel dossier convient,
`Documents` lui-même compris : libre aux parents d'organiser leurs livres. Aucune permission de stockage n'est ajoutée au manifeste : le sélecteur
(SAF) donne l'accès à ce seul dossier. Tant qu'aucun dossier n'est choisi, l'accueil est vide (plus de retour au contenu du dépôt d'origine). Une fois le dossier choisi mais vide, le texte invite à le remplir ou à connecter Koofr.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `data/EmptyHome.kt` (nouveau) | Règle pure `emptyHome(...)` : quelle invitation montrer (choisir le dossier, le remplir, aucune) |
| `app/src/test/java/com/aroli/storybox/data/EmptyHomeTest.kt` (nouveau) | Preuve de la règle |
| `AroliApp.kt`, `KidScreen.kt` | Transmettent `onPickFolder` et l'état du dossier jusqu'à l'accueil |
| `MainActivity.kt` | Le lanceur reçoit un point de départ : `launch(initialUri)` sur `Documents`, utilisé aussi par le bouton du menu parent |
| `data/AppSettings.kt` | Mode par défaut LOCAL au lieu de WEB (voir Décisions) |
| `data/StoryRepository.kt` | `EmptyStoryRepository` : liste vide, rien à lire |
| `app/src/test/java/com/aroli/storybox/data/EmptyStoryRepositoryTest.kt` (nouveau) | Preuve : liste vide, lecture refusée |
| `RepositoryFactory.kt` | Sans dossier, le dépôt de base est `EmptyStoryRepository` ; plus de repli vers `GitHubContentRepository` |
| `ui/StoryBoxScreen.kt`, `ui/StoryStrip.kt` | Invitation centrée aux parents quand l'accueil est vide (illustration ronde, titre, texte ivoire `Ivory`), avec le bouton « Choisir le dossier » tant qu'aucun dossier n'est choisi |
| `res/drawable-nodpi/aroli_accueil_vide.jpg` (nouveau) | Ancienne icône de la bibliothèque, réutilisée comme illustration de l'accueil vide |
| `res/drawable-nodpi/aroli_bibliotheque.jpg` | Nouvelle icône de la bibliothèque (remplace l'ancienne) |

## Hors-scope

- Écran Aroli d'explication avant le sélecteur (écarté, voir Décisions).
- `MANAGE_EXTERNAL_STORAGE` et tout stockage privé de l'appli.
- Création automatique d'un dossier : impossible avec `OpenDocumentTree`, le parent en crée un dans le sélecteur s'il le souhaite.
- Le retrait du mode web (phase 4 de la bibliothèque) : seul le défaut du mode change ici.
- Les 3 émissions Radio France en dur et la bibliothèque sans compte : plan `archives/2026-12-12-onglet-podcasts-bibliotheque.md`.
- Les écrans autres que le texte de l'accueil vide, `ParentMenu.kt` et `ParentSettingsScreen.kt`.

## Phases

### Phase 1 : sélecteur au premier lancement

**Fichiers** : `data/EmptyHome.kt`, `EmptyHomeTest.kt`, `AroliApp.kt`, `KidScreen.kt`, `MainActivity.kt`, `data/AppSettings.kt`, `data/StoryRepository.kt`, `EmptyStoryRepositoryTest.kt`, `RepositoryFactory.kt`, `ui/StoryBoxScreen.kt`, `ui/StoryStrip.kt`, `aroli_accueil_vide.jpg`, `aroli_bibliotheque.jpg`

**Quoi** : la règle pure `emptyHome(folderChosen, hasStories, hasError)` rend `CHOOSE_FOLDER` (aucun dossier), `FILL_FOLDER` (dossier choisi mais vide) ou rien (histoires présentes, ou erreur de chargement affichée en rouge). L'accueil vide montre l'ancienne icône de la bibliothèque (ronde, 72 dp), un titre et un texte ivoire centrés (« Parents : choisissez le dossier de la boîte… ») ; pour `CHOOSE_FOLDER`, un bouton « Choisir le dossier » appelle `onPickFolder()`. `MainActivity` ouvre le sélecteur sur `Documents` via `DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")`, comme pour le bouton du menu parent. Le résultat suit le chemin existant : droit persistant, `setFolderUri`, `setMode(LOCAL)`. Le mode par défaut devient LOCAL, et sans dossier la fabrique renvoie `EmptyStoryRepository` : ni dossier ni appel vers l'URL du dépôt d'origine. Plus d'ouverture automatique du sélecteur : le parent la déclenche.

**Acceptance criteria** :
- [x] L'accueil propose de choisir le dossier sans dossier, de le remplir avec un dossier vide, et rien quand il y a des histoires ou une erreur → unit : `app/src/test/java/com/aroli/storybox/data/EmptyHomeTest.kt` (à créer)
- [x] Le projet compile et les tests existants restent verts → unit : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug`
- [x] `EmptyStoryRepository` liste zéro histoire et refuse de résoudre un média → unit : `app/src/test/java/com/aroli/storybox/data/EmptyStoryRepositoryTest.kt` (à créer)
- [x] Sans dossier choisi, l'accueil est vide, centré, avec le bouton « Choisir le dossier » et aucune histoire du dépôt d'origine ; le texte disparaît dès qu'une histoire existe → manuel : écran Android, vérifié sur l'émulateur, données effacées
- [x] Données de l'appli effacées : après l'ouverture et la présentation, aucun sélecteur ne s'ouvre seul ; toucher « Choisir le dossier » l'ouvre sur `Documents` → manuel : écran Android, vérifié sur l'émulateur
- [x] Choisir un dossier (`Documents` compris) : son contenu apparaît à l'accueil, sans passer par le menu parent → manuel : écran Android, vérifié sur l'émulateur
- [x] Annuler le sélecteur : l'accueil reste vide avec le bouton, rien ne se relance seul → manuel : écran Android, vérifié sur l'émulateur
- [x] Dossier déjà choisi : plus de bouton sur l'accueil, et « Choisir le dossier » du menu parent fonctionne comme avant → manuel : écran Android, vérifié sur l'émulateur
- [x] Le manifeste n'a gagné aucune permission → manuel : `git diff` de `AndroidManifest.xml` vide

**Done quand** : build release installé sur l'émulateur, premier lancement rejoué (données effacées), dossier choisi, livres visibles. L'essai sur la boîte kiosque est laissé à l'installation de la mise à jour (choix de l'utilisateur).

## Risques et points d'attention

- **Kiosque** : le sélecteur système s'ouvre déjà depuis le menu parent en mode kiosque ; à confirmer depuis le démarrage à froid.
- **Effacer les données** : retire aussi le droit persistant sur le dossier. Le fichier de la boîte réelle (réglages, positions d'écoute) est perdu : à faire sur la boîte de test, jamais avant d'offrir la boîte sans l'avoir voulu.

## Angles morts

| Categorie | Severite | Question |
|-----------|----------|----------|
| `donnees/etat` | 🟡 | Que se passe-t-il si le dossier choisi est retiré plus tard (dossier supprimé, droit perdu) : la règle ne redemande pas puisque `folderUri` est non nul ? |

## Decisions

- **Invitation sur l'accueil vide avec un bouton, plus d'ouverture automatique du sélecteur** (choix de l'utilisateur, remplace « directement le sélecteur système »). *Pourquoi* : le parent comprend ce qu'on lui demande avant que l'explorateur n'apparaisse, et une annulation ne laisse pas une boîte muette.
- **Le bouton est à la portée de l'enfant, c'est sans danger.** *Pourquoi* : il n'existe que tant qu'aucun dossier n'est choisi ; il ne donne accès qu'au dossier que le parent désigne, et disparaît ensuite. Le changement de dossier reste derrière le code parent.
- **SAF seul, aucune permission manifeste.** *Pourquoi* : accès limité au dossier choisi, pas de réglage système à activer.
- **Règle pure testée en `unit`.** *Pourquoi* : l'affichage du bouton est une décision ; elle se prouve sur la JVM, le rendu reste manuel.
- **Accueil vide + texte d'invitation, aucun repli web** (choix de l'utilisateur). *Pourquoi* : sans dossier, la boîte montrait les histoires du dépôt d'origine, avec leurs icônes générées par IA ; une boîte neuve doit être vide et dire aux parents quoi faire. Les 3 émissions en dur vivent dans la bibliothèque (plan de l'onglet Podcasts).
- **Mode par défaut LOCAL.** *Pourquoi* : le mode web par défaut pointe vers le dépôt d'origine ; une boîte neuve qui choisit un dossier passe de toute façon en LOCAL.
- **N'importe quel dossier convient, `Documents` compris** (choix de l'utilisateur). *Pourquoi* : il n'y a pas de dossier `aroli` imposé, les parents organisent leurs livres comme ils veulent ; le texte dit « le dossier de la boîte ».
- **Ancienne icône de la bibliothèque réutilisée comme illustration de l'accueil vide** (choix de l'utilisateur) ; la nouvelle icône (`biblio.jpeg`) prend la place du bouton de la bibliothèque. Texte du corps en ivoire (`Ivory`, déjà utilisé par la présentation).

## Retrospective

### Divergences vs plan
- Essais faits sur l'émulateur, pas sur la boîte en kiosque (choix de l'utilisateur).

### Découvertes
- Une `LazyRow` plein écran dessinée après le bouton avalait ses taps : `StoryStrip` choisit exclusivement `EmptyHomeHint` ou la `LazyRow`.
- En paysage, icône 120 dp + largeur 520 dp repoussaient le bouton hors écran : icône 72 dp, `widthIn(max = 640.dp)`.
- Le sélecteur s'ouvre directement sur `Documents` ; Retour deux fois l'annule proprement.
