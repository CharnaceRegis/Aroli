---
assignee: CRegis
created: 2026-12-25
sensible: non
status: in-progress
feature: retour-episode-en-cours
spec: —
adr: —
chantier: —
---

# Bouton pour revenir à l'épisode en cours

## Objectif

Dans une longue bande (une centaine d'épisodes de podcast, de chapitres),
l'enfant fait défiler et perd de vue ce qu'il écoute. Une pochette ronde de
l'élément en cours apparaît dans la barre du bas quand il est hors de l'écran ;
un appui ramène la bande dessus, centrée.

## Surface d'édition

| Fichier | Pourquoi |
|---------|----------|
| `app/src/main/java/com/aroli/storybox/ui/StoryStrip.kt` | Bouton pochette dans la barre du bas, défilement vers `currentIndex` ; le `LaunchedEffect(currentIndex)` réutilise la règle pure |
| `app/src/main/java/com/aroli/storybox/ui/StripVisibility.kt` (à créer) | Règle pure : l'élément en cours est-il hors de l'écran ? |
| `app/src/test/java/com/aroli/storybox/ui/StripVisibilityTest.kt` (à créer) | Tests unitaires de la règle |

## Phase 1 — Règle et bouton

- Extraire `isCurrentOffScreen(currentIndex: Int, visibleIndices: List<Int>): Boolean` :
  vrai si `currentIndex >= 0`, la liste visible n'est pas vide et ne contient pas `currentIndex`.
  Le `LaunchedEffect(currentIndex)` existant l'appelle au lieu de sa condition en ligne.
- `val showJump by remember { derivedStateOf { isCurrentOffScreen(currentIndex, listState.layoutInfo.visibleItemsInfo.map { it.index }) } }`.
- Barre du bas : la pochette (72 dp, ronde, `offset(x = -110.dp)`) s'ajoute à
  gauche du bouton du milieu, dans les trois cas (flèche retour, bibliothèque,
  espace réservé). Image : `imageUri` via `AsyncImage`, sinon la première lettre
  du titre, comme sur la carte. Apparition et disparition en fondu (`AnimatedVisibility`).
- Appui : `scope.launch { listState.animateScrollToItem(currentIndex, centering) }`.
- `contentDescription = "Revenir à l'histoire en cours"`.

### Critères

- [x] 1. `isCurrentOffScreen` : vrai si l'index en cours manque des visibles ; faux s'il y est, si `currentIndex = -1`, si la liste visible est vide → unit : `StripVisibilityTest.kt`
- [x] 2. Lint et tests passent → unit : `sh ./gradlew testDebugUnitTest lintDebug`
- [ ] 3. Dans un podcast de ~100 épisodes, en lecture, faire défiler loin : la pochette apparaît ; un appui recentre l'épisode en cours et la pochette disparaît → manuel : écran Android, pas de niveau rendu
- [ ] 4. L'épisode en cours visible à l'écran : pas de pochette ; rien en lecture : pas de pochette → manuel : idem
- [ ] 5. À la racine (bibliothèque au milieu) et dans un dossier (flèche au milieu), la pochette ne chevauche ni la flèche ni la loupe ni la bibliothèque → manuel : idem

## Décisions

- **Option B plutôt qu'un épisode épinglé** : la bande garde toute sa place, pas de doublon quand l'épisode est visible. Choix de l'utilisateur le 2026-12-25.
- **Pas de recentrage automatique après inactivité** : l'enfant qui hésite verrait la bande lui échapper.
- **Même règle de visibilité que le suivi automatique** : une carte en partie visible compte comme visible. Une seule définition, réutilisée.
- **Bande du niveau courant seulement** : si l'élément en cours est dans un autre dossier ou caché par un filtre (`currentIndex = -1`), pas de pochette. Ramener vers un autre dossier changerait la navigation, hors périmètre.
- **Pochette, pas une icône** : l'enfant ne lit pas forcément, il reconnaît l'image.

## Angles morts

- 🟡 `UX degrade` — Sur un écran étroit (< 360 dp), la pochette à -110 dp et la loupe à +110 dp tiennent-elles avec la flèche au milieu ?

## Hors-scope

- Retour vers l'épisode en cours depuis un autre dossier.
- Toute modification du lecteur ou de la sauvegarde des positions.
