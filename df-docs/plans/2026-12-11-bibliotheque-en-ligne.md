---
assignee: CRegis
created: 2026-12-11
sensible: oui
status: in-progress
feature: bibliotheque-en-ligne
adr: df-docs/adr/001-bibliotheque-en-ligne.md
chantier: —
---

# Bibliothèque en ligne

## Objectif

Depuis la boîte, l'enfant voit les livres déposés dans le dossier `aroli` de
Koofr, en emprunte et en retire. Les livres empruntés s'écoutent sans Wi-Fi,
comme ceux copiés à la main. Le mode web actuel disparaît.

## Surface d'édition

Chemins relatifs à `app/src/main/java/com/aroli/storybox/`.

| Fichier | Raison | Phase |
|---------|--------|-------|
| `data/Library.kt` (nouveau) | WebDAV : lister, lire la réponse XML, télécharger, règles sur les noms | 1, 2 |
| `data/AppSettings.kt`, `CurrentSettings.kt` | identifiants Koofr | 1 |
| `ui/ParentSettingsScreen.kt`, `ParentMenu.kt` | carte « Bibliothèque en ligne » et bouton de test | 1 |
| `app/src/main/AndroidManifest.xml` | `allowBackup="false"` | 1 |
| `app/src/test/.../data/LibraryTest.kt` (nouveau) | tests des fonctions pures | 1, 2, 3 |
| `data/LibraryStorage.kt` (nouveau) | écriture et suppression dans le dossier choisi | 2, 3 |
| `LibraryViewModel.kt`, `ui/LibraryScreen.kt` (nouveaux) | écran et téléchargement, qui survit à la sortie de l'écran | 2, 3 |
| `AroliApp.kt`, `KidScreen.kt`, `ui/StoryBoxScreen.kt`, `ui/StoryStrip.kt` | bouton « Bibliothèque », choix de l'écran, rechargement | 2 |
| `MainActivity.kt` | droit d'écriture sur le dossier | 2 |
| `data/LocalFolderRepository.kt` | ignorer les dossiers dont le nom commence par `.` | 2 |
| `player/PlayerViewModel.kt` | arrêter la lecture d'un livre qu'on retire ; ôter `FilteredStoryRepository` | 3, 4 |
| `data/GitHubContentRepository.kt`, `ui/ManageStoriesScreen.kt`, `data/FilteredStoryRepository.kt` | supprimés avec le mode web | 4 |
| `RepositoryFactory.kt`, réglages, `content/`, `README.md` | retrait des références au mode web | 4 |

## Hors-scope

- Mettre à jour un livre déjà emprunté dont la version en ligne a changé (le
  retirer puis le reprendre).
- Sous-dossiers à l'intérieur d'un livre de la bibliothèque.
- Podcasts et leur téléchargement : inchangés.
- Reprise d'un téléchargement interrompu au milieu : on recommence le livre.
- Mettre des livres en ligne depuis la boîte.
- Autre hébergeur que Koofr, adresse réglable.

## Cadrage sécu

Menaces, par priorité :

1. Un livre copié à la main est supprimé par erreur.
2. Le mot de passe Koofr part vers un tiers (hébergeur de podcasts, redirection).
3. Le mot de passe est lu sur la boîte ou dans une sortie.
4. Boîte perdue : le mot de passe d'application ouvre tout le compte, écriture
   et suppression comprises. Parade : le révoquer dans Koofr.
5. L'écran Bibliothèque contourne le mode nuit ou le quota.
6. Réponse ou fichier anormal : livre tronqué, disque plein, écriture hors du
   dossier.

Les invariants qui en découlent sont les critères marqués 🔒.

## Phases

### Phase 1 : connexion à Koofr depuis la boîte

**Fichiers** : `data/Library.kt`, `data/AppSettings.kt`, `CurrentSettings.kt`,
`ui/ParentSettingsScreen.kt`, `ParentMenu.kt`, `AndroidManifest.xml`,
`LibraryTest.kt`

**Quoi** : le parent saisit l'e-mail du compte Koofr et le mot de passe
d'application, touche « Tester la connexion » et lit le nombre de livres.
`PROPFIND` avec OkHttp, réponse lue avec `javax.xml.parsers`. Aucune
bibliothèque ajoutée. Aucun écran enfant.

**Acceptance criteria** :
- [x] Une réponse `PROPFIND` (avec espaces de noms XML) donne les seuls enfants directs du dossier demandé, avec nom décodé, type et taille ; le dossier lui-même est exclu → unit : `LibraryTest.kt` (à créer)
- [x] 🔒 Une réponse trop grosse ou contenant `<!DOCTYPE` est refusée → unit : `LibraryTest.kt`
- [x] 🔒 Un `href` est comparé sur schéma, hôte, port et segments décodés un à un ; hors du dossier demandé, il est écarté → unit : `LibraryTest.kt`
- [x] 🔒 Un nom vide, commençant par `.`, ou contenant `/`, `\` ou un caractère de contrôle est refusé après décodage (`%2F`, `%2e%2e`) → unit : `LibraryTest.kt`
- [x] 🔒 `Authorization` n'est posé que pour `https://app.koofr.net:443`, requête par requête → unit : `LibraryTest.kt`
- [x] 🔒 Aucun intercepteur OkHttp dans l'appli → unit : `sh -c '! grep -rnE "add(Network)?Interceptor" app/src/main'`
- [x] 🔒 La bibliothèque a son propre client, avec `followSslRedirects(false)`, et aucun identifiant dans une URL → manuel : relecture du diff
- [x] 🔒 `CurrentSettings` ne contient pas le mot de passe (son `toString()` le montrerait), seulement « configurée ou non » → manuel : relecture du diff
- [x] 🔒 Champ masqué, hors `rememberSaveable` ; le mot de passe enregistré n'est jamais réaffiché → manuel : relecture et boîte
- [x] 🔒 Le mot de passe n'apparaît dans aucun message ni journal ; aucun e-mail ni mot de passe réel dans les tests et `df-docs` → manuel : relecture du diff
- [x] 🔒 `allowBackup` vaut `false` → unit : `grep -q 'android:allowBackup="false"' app/src/main/AndroidManifest.xml`
- [x] Sur la boîte, « Tester la connexion » annonce le nombre de livres du dossier `aroli` ; mauvais mot de passe et Wi-Fi coupé donnent chacun un message distinct → manuel : vrai compte et vraie boîte

**Done quand** : tests verts et connexion constatée sur la boîte. Si elle
échoue depuis la boîte, on s'arrête là et on revoit l'ADR.

### Phase 2 : emprunter un livre

**Fichiers** : `data/Library.kt`, `data/LibraryStorage.kt`,
`LibraryViewModel.kt`, `ui/LibraryScreen.kt`, `AroliApp.kt`, `KidScreen.kt`,
`ui/StoryBoxScreen.kt`, `ui/StoryStrip.kt`, `MainActivity.kt`,
`data/LocalFolderRepository.kt`, `LibraryTest.kt`

**Quoi** : bouton « Bibliothèque » à l'accueil, liste des livres avec jaquette,
téléchargement d'un livre à la fois dans le dossier choisi.

**Acceptance criteria** :
- [ ] Seuls les fichiers audio et image d'un livre sont retenus ; un livre sans audio n'est pas proposé → unit : `LibraryTest.kt`
- [ ] 🔒 Un livre est refusé avant tout téléchargement si une taille manque ou vaut zéro, si la somme déborde ou ne laisse pas 200 Mo libres → unit : `LibraryTest.kt`
- [ ] 🔒 L'écriture s'arrête au-delà de la taille annoncée, et le livre n'est renommé que si chaque fichier reçu fait exactement sa taille → unit : `LibraryTest.kt`
- [ ] L'état d'un livre (à prendre, en cours, emprunté, déjà sur la boîte, sans tenir compte de la casse) se calcule à partir de la liste en ligne et des dossiers présents avec ou sans marque → unit : `LibraryTest.kt`
- [ ] 🔒 La purge ne vise que des dossiers `.<nom>.part` à la racine, portant la marque, et jamais le téléchargement en cours → unit : `LibraryTest.kt`
- [ ] 🔒 La bibliothèque n'envoie ni `PUT`, ni `DELETE`, ni `MOVE`, ni `MKCOL` → unit : `sh -c '! grep -rnE "\"(PUT|DELETE|MOVE|MKCOL)\"" app/src/main'`
- [ ] 🔒 L'en-tête des jaquettes est posé sur la seule requête d'image Koofr, jamais sur le chargeur Coil commun → manuel : relecture du diff
- [ ] 🔒 Un téléchargement est annulé si le dossier ou le compte change → manuel : vraie boîte
- [ ] 🔒 Hors plage horaire ou quota atteint, la Bibliothèque ne s'affiche pas → manuel : vraie boîte avec une plage fermée
- [ ] Les dossiers `.nom` sont ignorés à l'accueil, dans les durées et la remise à zéro → manuel : SAF, vraie boîte
- [ ] Le bouton n'apparaît qu'à la racine, avec la bibliothèque configurée et un dossier local choisi → manuel : écran Compose
- [ ] Un livre emprunté apparaît à l'accueil avec sa jaquette et se lit en mode avion → manuel : vraie boîte
- [ ] Wi-Fi coupé en plein téléchargement : message d'échec, aucun livre à moitié à l'accueil, un nouvel essai aboutit → manuel : vraie boîte
- [ ] Sans droit d'écriture sur le dossier, l'écran demande à un adulte de le rechoisir → manuel : vraie boîte
- [ ] La boîte ne s'endort pas pendant un téléchargement → manuel : minuterie réelle

**Done quand** : un livre emprunté depuis la boîte s'écoute hors ligne.

### Phase 3 : retirer un livre

**Fichiers** : `data/LibraryStorage.kt`, `LibraryViewModel.kt`,
`ui/LibraryScreen.kt`, `player/PlayerViewModel.kt`, `LibraryTest.kt`

**Quoi** : bouton « Retirer » sur un livre emprunté, avec confirmation, dans le
seul écran Bibliothèque. L'appui long à l'accueil ne change pas.

**Acceptance criteria** :
- [ ] 🔒 « Retirer » n'est proposé que pour un dossier portant la marque, jamais pour un dossier copié à la main, même sous le même nom → unit : `LibraryTest.kt`
- [ ] 🔒 La suppression ne vise qu'un enfant direct de la racine, jamais la racine, et relit la marque juste avant → unit : `LibraryTest.kt`
- [ ] Hors ligne, les livres empruntés restent listés et retirables, avec « Pas de Wi-Fi » → unit : `LibraryTest.kt`
- [ ] Retirer le livre en cours de lecture arrête le son → manuel : vraie boîte
- [ ] Repris après retrait, le livre retrouve les temps de ses chapitres → manuel : dépend des identifiants SAF de la boîte
- [ ] L'original est toujours dans Koofr après le retrait → manuel : vrai compte

**Done quand** : emprunter, écouter, retirer, reprendre marche sur la boîte.

### Phase 4 : retrait du mode web

**Fichiers** : `GitHubContentRepository.kt`, `ManageStoriesScreen.kt`,
`FilteredStoryRepository.kt` (supprimés), `player/PlayerViewModel.kt`,
`RepositoryFactory.kt`, `AppSettings.kt`, `CurrentSettings.kt`,
`ParentSettingsScreen.kt`, `ParentMenu.kt`, `AroliApp.kt`, `MainActivity.kt`,
`content/`, `README.md`

**Quoi** : le dossier local devient la seule source. Partent avec le mode web :
interrupteur, adresse des histoires, « Gérer les histoires », filtres âge et
langue (réglables nulle part ailleurs), outils `content/`.

**Acceptance criteria** :
- [ ] Plus aucune référence à l'adresse `gougoul88` dans le code de l'appli → unit : `sh -c '! grep -rn "gougoul88" app/src/main'`
- [ ] 🔒 Aucune requête vers une `content_url` enregistrée par la version précédente → unit : `sh -c '! grep -rniE "content_?url" app/src/main'`
- [ ] Compilation et tests verts → unit : `sh ./gradlew testDebugUnitTest`
- [ ] Sans dossier choisi, l'accueil dit de le choisir dans le menu parent → manuel : installation neuve
- [ ] Après mise à jour de l'appli installée, le dossier, les temps d'écoute et les podcasts sont conservés → manuel : vraie boîte

**Done quand** : version de mise à jour installée par-dessus la 2.0 sans perte.

## Livraison

Trois PR : phase 1 ; phases 2 et 3 ; phase 4. La boîte tourne avec l'APK
release et un code parental différent de `000000`. Le dépôt reste privé tant
que la partie web n'est pas revue.

## Wireframes

```
ACCUEIL
┌──────────────────────────────────────────────┐
│ 🔋 (Livres)(Podcasts)              14:32  ⚙  │
│    ┌──────┐    ┌──────┐    ┌──────┐          │
│    │ pomme│    │L'île │    │Lupin │          │
│    └──────┘    └──────┘    └──────┘          │
│               [ Bibliothèque ]               │
└──────────────────────────────────────────────┘

BIBLIOTHÈQUE
┌──────────────────────────────────────────────┐
│ ← Retour                     1,2 Go libres   │
│    ┌──────┐    ┌──────┐    ┌──────┐          │
│    │Appel │    │L'île │    │Lupin │          │
│    └──────┘    └──────┘    └──────┘          │
│     [ ⬇ ]       ◔ 45 %    ✓ [Retirer]        │
└──────────────────────────────────────────────┘

MENU PARENT
┌────────────────────────────┐
│ Bibliothèque en ligne      │
│ E-mail      [____________] │
│ Mot de passe [••••••••••]  │
│ [ Tester la connexion ]    │
│ ✓ 1 livre trouvé           │
└────────────────────────────┘
```

## Risques et points d'attention

- Koofr pourrait rediriger les téléchargements vers un autre hôte : OkHttp
  retire alors `Authorization`. À constater en phase 2 sur un vrai fichier.
- Renommer le dossier `.nom.part` et lire le fichier de marque caché par SAF ne
  sont pas essayés sur MIUI : à vérifier au premier téléchargement.
- Android peut changer un nom à la création (`: ? * " < > |` remplacés, suffixe
  ` (1)`) : relire le nom réel après renommage.
- Le mot de passe est saisi sur le clavier de la boîte, en kiosque : vérifier
  en phase 1 qu'il s'affiche et que le collage n'est pas nécessaire.
- `allowBackup="false"` ne bloque pas forcément le transfert d'appareil à
  appareil sur Android 12+ (la boîte est en Android 11) : l'ADR le formule trop
  largement.

## Angles morts

| Catégorie | Sévérité | Question |
|-----------|----------|----------|
| `securite/permissions` | 🟠 | Que se passe-t-il pour le compte Koofr si la boîte est perdue : savez-vous révoquer le mot de passe d'application depuis Koofr ? |

## Decisions

- **Retrait** : depuis l'écran Bibliothèque seulement. *Pourquoi* : l'appui long à l'accueil remet déjà le temps à zéro (validé le 2026-12-11).
- **Adresse** : `https://app.koofr.net/dav/Koofr/aroli/` en constante. *Pourquoi* : un seul hébergeur décidé, un champ de moins à saisir.
- **Livres empruntés** : chaque dossier créé par l'appli contient un fichier de marque `.aroli`, écrit en premier. *Pourquoi* : une liste de noms dans les réglages ferait prendre pour emprunté un dossier recopié à la main sous le même nom ; sans marque, rien n'est supprimable.
- **Téléchargement incomplet** : dossier `.<nom>.part`, masqué à l'accueil, renommé à la fin ; les restes sont effacés à l'ouverture de la Bibliothèque. *Pourquoi* : jamais de livre à moitié.
- **Même nom déjà présent** : affiché « Déjà sur la boîte », ni écrasé ni retirable. *Pourquoi* : pas de perte de données.
- **Livre sans audio** : pas proposé. *Pourquoi* : dossier vide ou envoi Koofr en cours.
- **Un téléchargement à la fois**, écran maintenu éveillé. *Pourquoi* : même règle que les podcasts, et pas de coupure par la mise en veille.
- **Bouton** : à la place vide de la flèche retour, à la racine. *Pourquoi* : en haut, il passerait pour un troisième filtre.
- **Titres** : `cleanTitle` de `Titles.kt`, comme à l'accueil.
