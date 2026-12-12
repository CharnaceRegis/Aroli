---
assignee: CRegis
created: 2026-12-12
sensible: non
status: implemented
feature: bibliotheque-en-ligne
adr: —
chantier: —
---

# Onglet « Podcasts » dans la bibliothèque

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

L'accueil ne montre que ce que l'enfant a emprunté, livres comme podcasts : plus
de 10 livres et 40 émissions en vrac. La bibliothèque devient le catalogue des
deux. Un onglet « Podcasts » liste les émissions disponibles avec Emprunter /
Retirer. Le catalogue d'émissions vit sur Koofr (`podcasts.txt` à la racine de
`aroli/`) : le parent le met à jour depuis son ordinateur, sans copier de fichier
dans le téléphone ni passer par adb.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `data/PodcastBorrow.kt` (nouveau) | Fonctions pures : émissions empruntées (avec migration), emprunter / retirer, catalogue à partir du texte reçu |
| `app/src/test/java/com/aroli/storybox/data/PodcastBorrowTest.kt` (nouveau) | Preuve de ces règles |
| `data/PodcastList.kt` | `parsePodcastList` accepte un nom optionnel après l'adresse et un plafond en paramètre |
| `app/src/test/java/com/aroli/storybox/data/PodcastListTest.kt` | Cas du nom optionnel et du plafond |
| `data/AppSettings.kt` | Nouveau réglage `borrowedPodcasts` (ensemble d'adresses, `null` tant que rien n'est enregistré) ; `hiddenPodcasts` et `setPodcastShown` ne servent plus |
| `CurrentSettings.kt` | Porte `borrowedPodcasts` à la place de `hiddenPodcasts` |
| `data/PodcastRepository.kt` | L'accueil et `refreshPodcastFeeds` suivent les empruntées ; `episodesSize` et `freeEpisodes` (libérer l'espace d'une émission) |
| `app/src/test/java/com/aroli/storybox/data/PodcastRepositoryTest.kt` | Adapté : seules les empruntées s'affichent ; taille et libération des épisodes |
| `RepositoryFactory.kt` | Passe les empruntées au dépôt |
| `data/PodcastRepository.kt` (`STARTER_PODCASTS`) | Les 3 émissions en dur, sous-ensemble de `PODCAST_SOURCES` |
| `LibraryViewModel.kt` | `open()` ne refuse plus sans compte ni dossier : l'onglet Livres le dit ; état de l'onglet : catalogue, empruntées, lecture de `podcasts.txt` sur Koofr, emprunter / retirer |
| `ui/LibraryScreen.kt` | Onglets Livres / Podcasts, cartes d'émission avec « Libérer … Mo » |
| `AroliApp.kt` | Le bouton bibliothèque ne dépend plus du compte ni du dossier (`libraryAvailable`) ; les effets de rechargement et de rafraîchissement suivent `borrowedPodcasts` ; retire `parentPodcasts` |
| `ParentMenu.kt`, `ui/ParentSettingsScreen.kt` | Retire le menu « Émissions n/m » et ses cases ; l'interrupteur global « Podcasts pour enfants » reste |
| `README.md` | Section podcasts (l. 23 et 41) : `podcasts.txt` se pose aussi à la racine de `aroli/` sur Koofr, nom optionnel après l'adresse, emprunt depuis la bibliothèque |
| `data/Library.kt` | À confirmer : lecture d'un fichier texte borné sur Koofr (réutilise `libraryRequest`) |

## Hors-scope

- Retirer le mode web et ses paramètres inutilisés (phase 4 de la bibliothèque).
- Modifier la liste des 9 émissions intégrées (elle sert encore à la migration) ou la logique des épisodes (téléchargement, limites 150 Mo / 200 Mo).
- Un écran pour éditer le catalogue depuis la boîte : le parent édite `podcasts.txt` sur Koofr.
- Supprimer la clé `hidden_podcasts` du DataStore : elle reste lue une fois pour la migration, puis dormante.

## Phases

### Phase 1 : règles et réglage

**Fichiers** : `data/PodcastBorrow.kt`, `PodcastBorrowTest.kt`, `data/PodcastList.kt`, `PodcastListTest.kt`, `data/AppSettings.kt`, `CurrentSettings.kt`

**Quoi** : `borrowedPodcasts: Set<String>?` stocke des adresses ; l'identifiant (donc le cache et les téléchargements) se retrouve par `parsePodcastList`, qui garde l'identifiant des adresses intégrées. Fonction pure `borrowedSources(stored, enabled, hidden, known)` : si `stored != null`, ce qu'il contient ; sinon migration, soit les connues moins les masquées quand les podcasts sont activés, aucune sinon. `borrow` / `unborrow` plafonnés à 30. Une ligne de `podcasts.txt` devient `adresse [nom]` ; plafond de lecture en paramètre (30 pour le fichier local, 100 pour le catalogue Koofr).

**Acceptance criteria** :
- [x] Rien d'enregistré, podcasts activés : les émissions connues non masquées sont empruntées → unit : `app/src/test/java/com/aroli/storybox/data/PodcastBorrowTest.kt` (à créer)
- [x] Rien d'enregistré, podcasts désactivés : aucune emprunté → unit : `PodcastBorrowTest.kt`
- [x] Un réglage enregistré (même vide) l'emporte sur la migration → unit : `PodcastBorrowTest.kt`
- [x] Emprunter est limité à 30 ; retirer une absente ne change rien → unit : `PodcastBorrowTest.kt`
- [x] `adresse nom` donne la source avec ce nom ; une ligne sans nom est lue comme avant ; l'adresse intégrée garde son identifiant et son nom → unit : `app/src/test/java/com/aroli/storybox/data/PodcastListTest.kt`
- [x] Le plafond de lecture est respecté (30 par défaut, 100 pour le catalogue) → unit : `PodcastListTest.kt`
- [x] Le projet compile et les tests restent verts → unit : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug`

**Done quand** : build vert, logique prouvée, aucun écran modifié.

### Phase 2 : l'onglet et l'accueil

**Fichiers** : `data/PodcastRepository.kt`, `PodcastRepositoryTest.kt`, `RepositoryFactory.kt`, `LibraryViewModel.kt`, `ui/LibraryScreen.kt`, `AroliApp.kt`, `ParentMenu.kt`, `ui/ParentSettingsScreen.kt`

**Quoi** : l'accueil et le rafraîchissement des flux ne portent que les empruntées. Retirer ne fait que masquer l'émission : flux en cache, épisodes téléchargés et positions d'écoute restent sur la boîte. L'enfant télécharge des épisodes tant que l'émission est à l'accueil. L'onglet liste le catalogue (ici : `podcastSources` du dossier, sinon les 3 émissions Radio France en dur) plus les empruntées absentes du catalogue, triées par nom, avec la même carte que les livres. Le parent n'a plus de cases d'émissions. **La bibliothèque s'ouvre sans compte Koofr ni dossier** : sur une boîte neuve l'accueil est vide (texte d'invitation, plan du sélecteur de dossier), le bouton bibliothèque est visible, l'onglet Podcasts propose les 3 émissions en dur et l'onglet Livres invite à connecter Koofr dans les réglages. Emprunter une émission active l'interrupteur « Podcasts pour enfants » (sinon l'accueil ne la montrerait pas, il est désactivé par défaut).

**Acceptance criteria** :
- [x] Boîte neuve, sans dossier ni compte Koofr : le bouton bibliothèque est visible, l'onglet Podcasts propose 3 émissions Radio France, emprunter l'une la met à l'accueil (interrupteur activé) ; l'onglet Livres invite à connecter Koofr → manuel : écran Android, boîte aux données effacées
- [x] Le dépôt n'ajoute à l'accueil que les émissions empruntées ; sans aucune, l'accueil ne contient que les histoires → unit : `PodcastRepositoryTest.kt`
- [x] Un épisode téléchargé depuis l'accueil reste lisible sans Wi-Fi → manuel : écran Android, vérifié sur l'émulateur (comportement actuel, à ne pas casser)
- [x] L'onglet Podcasts liste les émissions ; Emprunter l'ajoute à l'accueil à la sortie de la bibliothèque → manuel : écran Android, vérifié sur l'émulateur
- [x] Emprunter une émission (ex. Les Odyssées) donne, à l'accueil, un seul dossier qui ouvre tous les épisodes du flux, lisibles en continu en Wi-Fi sans rien télécharger à l'emprunt → manuel : écran Android, vérifié sur l'émulateur en Wi-Fi
- [x] Retirer l'enlève de l'accueil sans effacer ses épisodes téléchargés ; la ré-emprunter les restitue avec les positions d'écoute → manuel : écran Android, vérifié sur l'émulateur
- [x] Boîte déjà en service avec podcasts activés, mise à jour : les mêmes émissions sont à l'accueil, rien de perdu → manuel : sur l'émulateur, installer la version actuelle (podcasts activés), puis mettre à jour par-dessus
- [x] Données effacées, podcasts activés : l'accueil n'a aucun podcast → manuel : écran Android, vérifié sur l'émulateur
- [x] Le menu parent n'a plus « Émissions n/m » ; l'interrupteur « Podcasts pour enfants » reste et coupe les podcasts de l'accueil → manuel : écran Android, vérifié sur l'émulateur
- [x] Le projet compile et les tests restent verts → unit : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug`

**Done quand** : build release compilé, migration vérifiée sur l'émulateur, emprunter et retirer vus à l'écran.

### Phase 3 : libérer l'espace d'une émission

**Fichiers** : `data/PodcastRepository.kt`, `PodcastRepositoryTest.kt`, `LibraryViewModel.kt`, `ui/LibraryScreen.kt`

**Quoi** : sur la carte de chaque émission de l'onglet, un second bouton « Libérer 340 Mo » apparaît quand elle a des épisodes téléchargés, qu'elle soit empruntée ou non. Il supprime les fichiers `audio/<id>/` de cette émission (épisodes et `.part`), et seulement eux : le flux en cache, les positions d'écoute, les autres émissions et les livres ne bougent pas. Même confirmation que pour retirer un livre (`RemoveDialog`, déjà dans la bibliothèque). Deux fonctions dans `PodcastRepository.kt`, à côté de `purgeEpisodes` : `episodesSize(directory, sourceId): Long` et `freeEpisodes(directory, sourceId)`. L'espace libre du bandeau se met à jour.

**Acceptance criteria** :
- [x] `episodesSize` additionne les fichiers de l'émission, 0 si le dossier n'existe pas → unit : `PodcastRepositoryTest.kt` (dossier temporaire)
- [x] `freeEpisodes` supprime les épisodes et les `.part` de cette émission, pas ceux d'une autre ni son flux `<id>.xml` → unit : `PodcastRepositoryTest.kt` (dossier temporaire)
- [x] Le bouton n'apparaît que si l'émission a des épisodes ; il affiche leur taille → manuel : écran Android, vérifié sur l'émulateur
- [x] Libérer l'espace d'une émission retirée de l'accueil rend de l'espace (bandeau mis à jour) ; la ré-emprunter montre ses épisodes à retélécharger, positions conservées → manuel : écran Android, vérifié sur l'émulateur
- [x] Le projet compile et les tests restent verts → unit : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug`

**Done quand** : build release signé installé, un téléchargement libéré vu à l'écran avec l'espace rendu.

### Phase 4 : le catalogue sur Koofr

**Fichiers** : `data/Library.kt`, `data/PodcastBorrow.kt`, `PodcastBorrowTest.kt`, `LibraryViewModel.kt`, `ui/LibraryScreen.kt`, `README.md`

**Quoi** : à l'ouverture de la bibliothèque, lecture de `podcasts.txt` à la racine de `aroli/` sur Koofr (borné à 64 Ko, https seulement, 100 émissions). Fonction pure `catalogue(response, fallback)` : fichier absent (404) → catalogue local ou intégré ; réponse en erreur ou illisible → seulement les empruntées, avec un message sous les cartes comme pour les livres ; fichier lu → son contenu. Une émission empruntée que le parent retire ensuite de `podcasts.txt` reste affichée, donc retirable.

**Acceptance criteria** :
- [x] Catalogue : fichier lu → ses émissions ; 404 → repli local ou intégré ; erreur ou texte sans adresse valide → seulement les empruntées et un message → unit : `PodcastBorrowTest.kt`
- [x] Une adresse non https ou une ligne illisible du fichier Koofr est ignorée → unit : `PodcastListTest.kt`
- [x] Un `podcasts.txt` posé sur Koofr apparaît dans l'onglet à l'ouverture suivante de la bibliothèque, sans rien copier dans le téléphone → manuel : écran Android, vérifié sur l'émulateur
- [x] Sans `podcasts.txt` sur Koofr, l'onglet montre les 3 émissions Radio France en dur → manuel : écran Android, vérifié sur l'émulateur
- [x] Koofr injoignable (Wi-Fi coupé) : l'onglet montre les empruntées et un message, sans planter → manuel : écran Android, vérifié sur l'émulateur
- [x] Le README décrit `podcasts.txt` sur Koofr (racine de `aroli/`, `adresse [nom]`, 100 émissions) et l'onglet Podcasts de la bibliothèque → manuel : relecture du README (pas de test possible sur de la prose)
- [x] Le mot de passe n'est envoyé qu'à l'hôte Koofr déjà utilisé par la bibliothèque → manuel : lecture du diff, `libraryRequest` seul construit la requête

**Done quand** : build release signé installé, un `podcasts.txt` de test posé sur Koofr lu par la boîte.

## Wireframes

```
Onglet Podcasts (paysage, bandeau de 64 dp comme les livres)
┌──────────────────────────────────────────────────────────┐
│  [ Livres ]  [ Podcasts ]                    1,2 Go libres│
├──────────────────────────────────────────────────────────┤
│ ┌───────┐ ┌───────┐ ┌───────┐ ┌───────┐ ┌───────┐        │
│ │ image │ │ image │ │ image │ │ image │ │ image │  →     │
│ │Odyssées│ │Frissons│ │Salut  │ │P'tits │ │franceinfo│    │
│ │✓ Retirer│ │   ↓   │ │  ↓   │ │✓ Retirer│ │   ↓    │    │
│ │Libérer 340 Mo│ │Libérer 90 Mo│ │ (rien à libérer) │     │
│ └───────┘ └───────┘ └───────┘ └───────┘ └───────┘        │
│                       ◀ retour                            │
└──────────────────────────────────────────────────────────┘
```

## Risques et points d'attention

- **Migration :** `borrowedPodcasts == null` sert de marqueur « pas encore migré ». Le premier emprunt ou retrait enregistre l'ensemble complet ; ensuite `hiddenPodcasts` n'est plus lu.
- **Image d'une émission non encore reçue :** le flux n'est téléchargé qu'une fois empruntée ; avant, la carte montre l'initiale, comme un livre sans couverture.
- **Boîte sans compte Koofr :** elle choisit ses émissions parmi les 3 en dur ; seuls les livres et le catalogue élargi demandent Koofr. Une boîte déjà configurée garde les siennes par la migration ; une boîte neuve n'a aucune émission à l'accueil avant l'emprunt.
- **ADR 001** décrit une bibliothèque de livres ; `podcasts.txt` à la racine de Koofr en est un complément, pas une contradiction : pas d'ADR, la doc suffit (décision).

## Decisions

- **Émission retirée de `podcasts.txt` mais empruntée : elle reste à l'accueil jusqu'à ce que l'enfant la retire** (comme les livres). *Pourquoi* : décision de l'utilisateur, l'enfant ne perd rien parce que le parent a édité le catalogue.
- **Libérer l'espace pendant un téléchargement ou une lecture : risque accepté, pas de traitement dédié.** *Pourquoi* : décision de l'utilisateur, cas très improbable (la bibliothèque est ouverte, donc l'accueil ne lit rien).

- **Pas d'ADR pour le catalogue Koofr** : l'ADR 001 reste tel quel (accepté, on ne le modifie pas) ; `podcasts.txt` sur Koofr est documenté dans le README, en phase 4. *Pourquoi* : décision de l'utilisateur ; même hôte, même authentification, même bibliothèque, seul un fichier texte s'ajoute.
- **Libérer l'espace se fait dans la bibliothèque, par émission** : bouton sur la carte, avec la taille, sur les émissions empruntées ou non ; supprime les épisodes seulement. *Pourquoi* : décision de l'utilisateur ; Retirer garde les épisodes, il faut donc un geste explicite pour rendre l'espace, au même endroit que l'emprunt.

- **La bibliothèque s'ouvre sans Koofr, avec 3 émissions Radio France en dur (remplace « Koofr obligatoire », B)** : Les Odyssées, Frissons, Les aventures du professeur Caillou (choix confirmé par l'utilisateur ; déjà dans `PODCAST_SOURCES`, mêmes identifiants). Koofr apporte les livres et un catalogue d'émissions élargi. *Pourquoi* : décision de l'utilisateur ; à la première connexion l'accueil est vide, l'enfant peut déjà emprunter des émissions, et le parent remplit ensuite Koofr sans copier de fichier dans la boîte.
- **Le catalogue est `podcasts.txt` à la racine de `aroli/` sur Koofr** : une adresse https par ligne, nom optionnel après l'adresse. *Pourquoi* : même format que le fichier local, déjà analysé et borné ; la liste des livres ne lit que les sous-dossiers, ce fichier ne la gêne pas.
- **Emprunter une émission = tous ses épisodes, par Wi-Fi** : l'emprunt n'ajoute que le dossier de l'émission ; ses épisodes viennent du flux (aucun plafond de nombre), lus en continu ou téléchargés un à un comme aujourd'hui. *Pourquoi* : l'enfant ne choisit pas des épisodes, il choisit une série ; le téléchargement par épisode et ses limites (150 Mo, 200 Mo libres) ne changent pas.
- **Les empruntées sont stockées en adresses** : l'identifiant se recalcule (`parsePodcastList`). *Pourquoi* : l'accueil fonctionne sans réseau ni Koofr, et les identifiants (cache, téléchargements, positions) restent ceux d'aujourd'hui.
- **Migration à la lecture, pas au démarrage** : `null` = pas encore migré. *Pourquoi* : pas d'écriture au lancement, la fonction se prouve en `unit`.
- **Retirer = ne plus afficher, rien d'effacé** : flux, épisodes téléchargés et positions restent. *Pourquoi* : décision du parent ; ré-emprunter est instantané et sans nouveau téléchargement. Contrepartie : l'espace n'est jamais rendu (voir angle mort).
- **Koofr en erreur : seulement les empruntées et un message ; 404 : repli local ou intégré** : *Pourquoi* : une panne ne doit pas montrer un catalogue différent du vrai.
- **Plafonds : 100 au catalogue, 30 empruntées** : *Pourquoi* : le but est de désencombrer l'accueil, et 30 reste le plafond déjà en vigueur.
- **`sensible: non`** : le mot de passe passe par `libraryRequest` comme les appels existants, l'hôte est fixe, le texte reçu est borné, https seulement et les identifiants hachés. À contester si tu veux un `/df-review-securite`.
- **Branche** : `feat/onglet-podcasts-bibliotheque`, créée à la validation, après le sélecteur de dossier.

## Retrospective

### Divergences vs plan
- `CurrentSettings` garde `hiddenPodcasts` (lu une fois pour la migration) ; seul `setPodcastShown` est retiré.
- Accueil vide : étoiles à la place de l'icône ; onglets Livres / Podcasts en médaillons de l'accueil (`FilterButton`) au lieu de puces. Demandes de l'utilisateur.
- Phase 3 : `FreeSpaceDialog` (dans `ui/PositionDialog.kt`) à la place de `RemoveDialog` ; `PodcastEntry` porte `downloadedBytes`.
- Phase 4 : la fonction pure s'appelle `knownPodcasts(response, fallback)` (et non `catalogue`, déjà pris par `catalogue(known, borrowed)`) ; `CatalogueResponse`, `fetchCatalogue` dans `data/Library.kt`.
- Hors plan, demandés : liseret doré autour de la sélection, nouvelle icône réglages, README refait.
- Après code-review : l'accueil trie les émissions par nom (`byName`) ; `LibraryUiState.configured` devient `Boolean?` (onglet d'ouverture sans clignotement) ; spinner sur l'onglet Podcasts ; README précise la lecture de `podcasts.txt` à l'ouverture de la bibliothèque.
- Vérifications sur l'émulateur ; `/df-assert` en Agent vierge sauté (choix de l'utilisateur).

### Découvertes
- Sans `podcasts.txt` sur Koofr : 3 émissions Radio France en repli ; Wi-Fi coupé : message rouge sans plantage.
- Le nettoyage des vieux épisodes se fait au rafraîchissement du flux : suspendu tant qu'une émission est retirée de l'accueil.
- Les 3 derniers critères manuels (retirer garde épisodes et positions, données effacées sans podcast, libérer une émission retirée) ont été joués et validés par l'utilisateur le 2026-12-12.
