---
assignee: CharnaceRegis
created: 2026-12-22
sensible: oui
status: implemented
feature: livres-a-choix
spec: —
adr: —
chantier: —
---

# Livres à choix, étape 2 : emprunter une aventure depuis Koofr

Cycle normal : `pending` → `in-progress` → `implemented`.
Branches : `blocked` (obstacle externe, reprend vers in-progress) et
`abandoned` (arrete, avec une ligne de raison).

## Objectif

La bibliothèque Koofr liste un dossier d'aventure (`choices.json` + `chapters/*.mp3`)
et l'emprunte tel quel sur la boîte, où il se lit comme une aventure copiée à la main.
Aujourd'hui, un tel dossier n'apparaît même pas : il n'a pas d'audio à sa racine.

## Surface d'edition

| Fichier | Raison |
|---------|--------|
| `app/src/main/java/com/aroli/storybox/data/Library.kt` | `LibraryEntry` sait dans quel sous-dossier va un fichier ; sélection pure des fichiers d'aventure ; `bookUrl` avec sous-dossier ; `borrowBook` crée `chapters/` dans le `.part` |
| `app/src/main/java/com/aroli/storybox/data/LibraryStorage.kt` | `createFolder` accepte un dossier parent (aujourd'hui : racine de l'arbre seulement) |
| `app/src/main/java/com/aroli/storybox/data/Adventure.kt` | `CHAPTER_ID` passe de `private` à `internal`, pour une seule règle de nom de chapitre |
| `app/src/main/java/com/aroli/storybox/LibraryViewModel.kt` | `loadBooks` : un PROPFIND de plus sur `chapters/`, seulement si `choices.json` est à la racine ; `download` passe le sous-dossier à `bookUrl` |
| `app/src/test/java/com/aroli/storybox/data/LibraryTest.kt` | Tests de sélection et d'emprunt (faux `BookStorage`) |
| `README.md` | Retirer « la bibliothèque en ligne ne sait pas encore les télécharger » |

## Hors-scope

- Lire ou valider `choices.json` à la liste (option B écartée) : une aventure mal
  écrite s'emprunte, puis montre son erreur à l'ouverture, comme en local.
- Les autres fichiers de `chapters/` (images, sous-dossiers, `.MP3` en majuscules) :
  ignorés, comme par la lecture locale.
- Les variables dans les textes et tout autre changement du format d'aventure.
- L'affichage dans la bibliothèque : une aventure a la même carte qu'un livre.

## Phases

### Phase 1 : choisir et emprunter les fichiers d'une aventure

**Fichiers** : `Library.kt`, `LibraryStorage.kt`, `Adventure.kt`, `LibraryViewModel.kt`, `LibraryTest.kt`

**Quoi** :
- `LibraryEntry` gagne `folder: String? = null` (null : racine du livre).
- Une fonction pure `adventureFiles(root, chapters)` renvoie `choices.json`, les
  images de la racine et les `chapters/<id>.mp3` valides (champ `folder = "chapters"`),
  ou une liste vide s'il manque `choices.json` ou tout chapitre valide.
- `loadBooks` : si la racine contient `choices.json` (fichier), lister `chapters/`
  et appeler `adventureFiles` ; sinon `bookFiles` comme aujourd'hui, sans requête de plus.
- `bookUrl(book, file, folder)` ajoute le segment du sous-dossier quand il y en a un.
- `borrowBook` crée `chapters/` dans le `.part` au premier fichier qui y va
  (`storage.createFolder(part, "chapters")`), puis y écrit ; marque, `copyExactly`,
  renommage final et effacement du `.part` en cas d'échec restent tels quels.
- `BookStorage.createFolder(parentId: String?, name)` ; `FolderBookStorage` crée
  sous `parentId` ou à la racine de l'arbre quand il est null.

**Acceptance criteria** :
- [x] Un dossier avec `choices.json` et `chapters/c1.mp3` donne `choices.json` + `c1.mp3` (dossier `chapters`) → unit : `LibraryTest.kt`
- [x] `choices.json` sans chapitre valide, ou chapitres sans `choices.json` : liste vide → unit : `LibraryTest.kt`
- [x] Un chapitre au nom hors `CHAPTER_ID` (`../x.mp3`, `a b.mp3`, 65 caractères), un `.MP3`, un `.ogg` ou un sous-dossier de `chapters/` est ignoré → unit : `LibraryTest.kt`
- [x] `choices.json` annoncé à plus de `MAX_ADVENTURE_BYTES` : l'aventure n'est pas listée → unit : `LibraryTest.kt`
- [x] Un livre ordinaire garde exactement les fichiers d'aujourd'hui (tests `bookFiles` existants verts) → unit : `LibraryTest.kt`
- [x] `bookUrl("Le phare", "c1.mp3", "chapters")` finit par `/Le%20phare/chapters/c1.mp3`, et sans dossier l'URL ne change pas → unit : `LibraryTest.kt`
- [x] L'emprunt écrit la marque en premier, `choices.json` à la racine et les chapitres dans `chapters/`, puis renomme le `.part` → unit : `LibraryTest.kt` (faux `BookStorage`)
- [x] Un chapitre plus court qu'annoncé : le `.part` est effacé, rien n'est renommé → unit : `LibraryTest.kt`
- [x] Sur l'émulateur, une aventure de Koofr s'emprunte, se lit, puis « Retirer » efface le dossier avec `chapters/` → manuel : Koofr et SAF réels, hors tests unitaires

**Done quand** : `sh ./gradlew testDebugUnitTest assembleDebug lintDebug` vert, essai sur l'émulateur fait.

### Phase 2 : documentation

**Fichiers** : `README.md`

**Quoi** : dire qu'une aventure déposée sur Koofr s'emprunte comme un livre ; même arborescence qu'en local.

**Acceptance criteria** :
- [x] Le README ne dit plus que la bibliothèque ne sait pas télécharger les aventures → manuel : relecture du texte

**Done quand** : README relu.

## Risques et points d'attention

- Fichiers venus du réseau écrits sur la boîte (d'où `sensible: oui`) : un nom de
  chapitre ne vient jamais tel quel dans un chemin s'il ne passe pas `CHAPTER_ID`
  (pas de `/`, pas de `..`) ; le dossier cible est la constante `ADVENTURE_CHAPTERS`,
  jamais un nom lu sur Koofr.
- Plafond de taille : `checkedSize` couvre tous les fichiers, chapitres compris ;
  `choices.json` est aussi borné à 64 Ko annoncés (la lecture locale le borne à nouveau).
- `deleteDocument` sur un dossier qui contient `chapters/` : récursif chez
  `ExternalStorageProvider`, à confirmer à l'essai (purge du `.part` et « Retirer »).
- Une requête PROPFIND de plus par aventure, comptée dans le paquet de 4 de `loadBooks`.
- Cadrage sécurité (security-reviewer, 2026-12-22), invariants retenus :
  `isSafeName` (listing) puis `CHAPTER_ID` + suffixe `.mp3` exact avant toute écriture ou URL ;
  `folder` jamais lu sur le réseau, tout autre valeur que `chapters` refusée à l'emprunt ;
  la marque est écrite avant `chapters/` ; le PROPFIND de `chapters/` passe par `listLibrary`.
- Un chapitre cité par `choices.json` mais écarté par le filtre (`.MP3`, espace) : l'aventure
  s'emprunte, puis signale le chapitre manquant à l'ouverture (cohérent avec l'option A).
- `FolderBookStorage.delete` avale ses erreurs : seul l'essai prouve l'effacement récursif,
  après « Retirer » et après un échec en plein `chapters/`.

## Decisions

**Decision** : l'aventure est listée dès que `choices.json` et au moins un chapitre valide sont là, sans lire le JSON. *Pourquoi* : option A choisie ; pas de téléchargement à la liste, et l'erreur s'affiche déjà proprement à l'ouverture.

**Decision** : un champ `folder` dans `LibraryEntry` plutôt qu'un nom avec `/`. *Pourquoi* : `isSafeName` et la création SAF gardent des noms simples ; le sous-dossier est une constante, pas une donnée réseau.

**Decision** : un dossier avec `choices.json` est une aventure, même s'il a des mp3 à sa racine (ceux-ci ne sont pas empruntés). *Pourquoi* : même règle que `LocalFolderRepository.isAdventure` ; sur la boîte, il serait de toute façon lu comme une aventure.

**Decision** : `createFolder` reçoit un parent nullable au lieu d'une nouvelle méthode. *Pourquoi* : un seul chemin de création, un seul faux à maintenir dans les tests.

**Decision** : un échec du PROPFIND de `chapters/` remonte le même message qu'un livre illisible, et l'aventure n'est pas listée. *Pourquoi* : le parent sait que Koofr a mal répondu, au lieu d'une aventure absente sans raison.

**Decision** : un `chapters` qui n'est pas un dossier, ou un `choices.json` qui n'en est pas un, ne compte pas. *Pourquoi* : mêmes types que la lecture locale.

**Decision** : pas de plafond sur le nombre de chapitres. *Pourquoi* : `checkedSize` borne déjà le total par l'espace libre, et le listing est borné à 2 Mo.

**Decision** : branche `feat/livres-a-choix-koofr` tirée de `feat/livres-a-choix`. *Pourquoi* : dépend d'`Adventure.kt`, pas encore fusionné (PR #29).

**Decision** : l'écran d'aventure prend la flèche de retour de la bibliothèque, dans sa propre bande en bas, avec des boutons et des textes plus petits. *Pourquoi* : retour de l'essai sur l'émulateur ; le bouton « Retour » en texte détonnait, et en paysage les choix passaient sous la flèche.
