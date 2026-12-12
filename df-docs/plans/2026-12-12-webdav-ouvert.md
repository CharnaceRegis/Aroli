---
assignee: CRegis
created: 2026-12-12
sensible: oui
status: pending
feature: bibliotheque-en-ligne
adr: df-docs/adr/001-bibliotheque-en-ligne.md
chantier: —
---

# Bibliothèque en ligne ouverte à tout serveur WebDAV

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

Le parent peut enregistrer l'adresse d'un dossier WebDAV quelconque (Koofr, Nextcloud, NAS…) à la place de celle de Koofr. Sans rien saisir, une boîte existante continue de lire Koofr comme aujourd'hui. L'ancien mode web (`manifest.json`) n'est pas concerné.

## Surface d'édition

Chemins relatifs à `app/src/main/java/com/aroli/storybox/`.

| Fichier | Raison | Phase |
|---------|--------|-------|
| `data/Library.kt` | adresse portée par `LibraryCredentials` ; `libraryRequest` verrouillé sur cette adresse ; validation de l'adresse saisie ; messages sans « Koofr » | 1 |
| `data/AppSettings.kt` | clé de l'adresse (défaut Koofr), identifiants lus avec elle, `libraryTarget` | 1 |
| `app/src/test/.../data/LibraryTest.kt` | tests des règles ci-dessus (existant à adapter : `LIBRARY_URL` disparaît) | 1 |
| `ui/ParentSettingsScreen.kt`, `ParentMenu.kt`, `CurrentSettings.kt` | champ « Adresse du dossier » dans la carte, libellé « Identifiant » | 2 |
| `LibraryViewModel.kt`, `ui/LibraryScreen.kt` | adresses des livres tirées des identifiants ; texte « Koofr » → neutre | 2 |
| `README.md` | section bibliothèque : « Koofr ou tout dossier WebDAV en HTTPS » | 2 |
| `livret/livret.html`, `livret/livret_a5.pdf` | une phrase sur les autres WebDAV, PDF régénéré | 3 |

## Hors-scope

- Ancien mode web : `GitHubContentRepository`, `manifest.json`, « Gérer les histoires ».
- HTTP en clair, certificats auto-signés ou à ajouter à la main : HTTPS public seulement.
- Plusieurs serveurs à la fois, ou plusieurs dossiers : une seule adresse.
- Découverte automatique du chemin WebDAV d'un service (le parent colle l'adresse complète).
- Renommer les clés de stockage `koofr_email` / `koofr_password` : elles gardent leur nom pour ne rien migrer.

## Phases

### Phase 1 : logique et sécurité (sans écran)

**Fichiers** : `data/Library.kt`, `data/AppSettings.kt`, `LibraryTest.kt`

**Quoi** :
- `LibraryCredentials(user, password, base)` : l'adresse du dossier voyage avec le mot de passe. `libraryRequest` n'accepte qu'une URL HTTPS de même hôte et même port que `base`. `LIBRARY_URL` devient `DEFAULT_LIBRARY_URL` (Koofr), utilisé seulement quand rien n'est enregistré.
- `parseLibraryUrl(text)` : fonction pure qui normalise l'adresse saisie (barre finale ajoutée) et refuse HTTP, identifiant dans l'adresse (`https://u:p@hôte`), paramètre `?`, ancre `#` et adresse vide.
- `libraryBaseUrl(stored)` : fonction pure, `null` ou vide → Koofr. C'est ce qui garde les boîtes existantes sur Koofr sans migration.
- `checkLibraryAccount` : le mot de passe enregistré n'est réutilisé que si l'hôte et le port de la nouvelle adresse sont ceux de l'adresse enregistrée. Sinon il faut le ressaisir.
- `bookUrl`, `listLibrary`, `fetchCatalogue` partent de `credentials.base`.
- Messages d'erreur neutres (« Identifiant ou mot de passe refusé », « Dossier introuvable à cette adresse », « Pas de connexion au serveur »).
- `AppSettings` : nouvelle clé `LIBRARY_URL`, entrée dans le hash de `libraryTarget`.

**Acceptance criteria** :
- [ ] `parseLibraryUrl` accepte `https://app.koofr.net/dav/Koofr/aroli` et rend l'adresse avec barre finale → unit : `LibraryTest.kt`
- [ ] `parseLibraryUrl` refuse `http://…`, `https://u:p@hôte/`, `https://hôte/?x=1`, `https://hôte/#a`, le texte vide et un texte qui n'est pas une adresse → unit : `LibraryTest.kt`
- [ ] `libraryBaseUrl(null)` et `libraryBaseUrl("")` rendent l'adresse Koofr d'aujourd'hui, mot pour mot → unit : `LibraryTest.kt`
- [ ] `libraryRequest` pose `Authorization` pour une adresse sur l'hôte et le port de `base`, et lève `IllegalArgumentException` pour HTTP, un autre hôte, un autre port et un hôte qui ne fait que commencer pareil (`hôte.example.org`) → unit : `LibraryTest.kt`
- [ ] Les livres d'un dossier non-Koofr se lisent : `parseListing` sur un dossier `https://nas.example/remote.php/dav/files/u/aroli/` rend les sous-dossiers et refuse un `href` hors de ce dossier → unit : `LibraryTest.kt`
- [ ] `checkLibraryAccount` : adresse d'un autre hôte et mot de passe vide → refus « Saisir le mot de passe », sans appel réseau ; même hôte et mot de passe vide → l'enregistré est utilisé → unit : `LibraryTest.kt`
- [ ] Aucun message de `libraryMessage` / `shelfMessage` ne contient « Koofr » → unit : `LibraryTest.kt`
- [ ] Les tests existants de la bibliothèque passent, adaptés à `LibraryCredentials.base` → unit : `sh ./gradlew testDebugUnitTest`

**Done quand** : `sh ./gradlew testDebugUnitTest` vert et `./gradlew assembleDebug` compile (l'écran n'utilise pas encore le champ).

### Phase 2 : écran, texte et README

**Fichiers** : `ui/ParentSettingsScreen.kt`, `ParentMenu.kt`, `CurrentSettings.kt`, `LibraryViewModel.kt`, `ui/LibraryScreen.kt`, `README.md`

**Quoi** : la carte « Bibliothèque en ligne » gagne un champ « Adresse du dossier », rempli avec l'adresse Koofr par défaut. Le champ e-mail devient « Identifiant (e-mail pour Koofr) ». « Tester la connexion » valide l'adresse, essaie, et n'enregistre que si le serveur accepte. Le texte de `LibraryScreen` parle de « bibliothèque en ligne ». Le README décrit Koofr comme exemple et dit que tout dossier WebDAV en HTTPS convient.

**Acceptance criteria** :
- [ ] Sur une boîte déjà configurée avec Koofr, la carte montre l'adresse Koofr, la connexion est « enregistrée » et le test réussit sans rien retaper → manuel : l'écran se vérifie sur la boîte (`df-docs/tests.md`, `rendu` absent)
- [ ] Une adresse non valide (HTTP, avec identifiant) affiche un message et n'enregistre rien → manuel : idem
- [ ] Changer l'hôte en laissant le mot de passe vide affiche « Saisir le mot de passe » → manuel : idem
- [ ] Un test réussi sur un second serveur WebDAV (Nextcloud ou NAS en HTTPS) liste ses livres ; un livre s'emprunte et se retire → manuel : serveur réel nécessaire, aucun n'existe en test
- [ ] Aucun libellé visible de l'appli ne contient « Koofr » hors du champ d'aide de l'identifiant → manuel : relecture `grep -rn Koofr app/src/main` (messages seulement)
- [ ] `sh ./gradlew testDebugUnitTest` reste vert → unit : `sh ./gradlew testDebugUnitTest`

**Done quand** : essai sur la boîte (ou l'émulateur) avec Koofr, puis avec un second serveur si disponible.

### Phase 3 : livret

**Fichiers** : `livret/livret.html`, `livret/livret_a5.pdf`

**Quoi** : une phrase sur la page Koofr : « Tout autre dossier WebDAV en HTTPS convient aussi : coller son adresse dans « Adresse du dossier ». » Le PDF est régénéré avec `livret/build.sh`. Phase séparée : le PDF pèse 7,7 Mo et reste dans l'historique à chaque version, donc elle peut être reportée sans bloquer le code.

**Acceptance criteria** :
- [ ] La page Koofr tient toujours sur sa feuille avec la phrase ajoutée → manuel : contrôle visuel de la page (capture Chrome), pas d'outil de rendu PDF
- [ ] Le PDF compte 16 pages → `grep -a -o "/Count [0-9]*" livret/livret_a5.pdf | tail -1` rend `/Count 16`

**Done quand** : contrôle visuel fait, PDF régénéré.

## Wireframes

Carte « Bibliothèque en ligne » (phase 2) :

```
┌ Bibliothèque en ligne ───────────────┐
│ ● Connexion enregistrée              │
│ ┌ Adresse du dossier ───────────────┐ │
│ │ https://app.koofr.net/dav/Koofr/… │ │
│ └───────────────────────────────────┘ │
│ ┌ Identifiant (e-mail pour Koofr) ──┐ │
│ │                                   │ │
│ └───────────────────────────────────┘ │
│ ┌ Mot de passe d'application ───────┐ │
│ │ ••••••••   Enregistré. Vide = garder│ │
│ └───────────────────────────────────┘ │
│ [ Tester la connexion ]              │
└──────────────────────────────────────┘
```

## Risques et points d'attention

- **Le mot de passe suit l'adresse.** Sans garde, changer l'adresse en laissant le mot de passe vide enverrait le mot de passe Koofr au nouveau serveur. Mitigation : réutilisation seulement si l'hôte et le port sont inchangés (phase 1, testé).
- **`libraryRequest` est le seul endroit qui pose `Authorization`** : il reste verrouillé, mais sur l'adresse enregistrée au lieu de Koofr. Les jaquettes (Coil) et les téléchargements passent déjà par lui.
- **Redirections** : `followSslRedirects(false)` reste en place (jamais de retour vers HTTP). OkHttp retire `Authorization` d'une redirection vers un autre hôte.
- **ADR 001** nomme Koofr dans sa décision, mais prévoit en conséquence que « changer d'hébergeur reste possible ». Pas de nouvel ADR : ce plan applique cette conséquence. Un ADR accepté ne se modifie que par un nouvel ADR ; à voir si tu veux en écrire un.
- Plan `sensible: oui` (mot de passe, authentification) : `security-reviewer` sur ce plan avant de coder, puis `/df-review-securite` sur le diff.

## Angles morts

| Categorie | Severite | Question |
|-----------|----------|----------|
| `erreurs & cas limites` | 🟠 | Que voit le parent quand le certificat du serveur est refusé (auto-signé, expiré) ? Aujourd'hui toute `IOException` donne « Pas de connexion au serveur ». |
| `UX degrade` | 🟡 | Que voit le parent qui colle l'adresse de la page web de son Nextcloud au lieu de l'adresse WebDAV ? (réponse HTML : « Réponse illisible (code 200) ») |
| `donnees/etat` | 🟡 | Que deviennent les livres déjà empruntés quand le parent change de serveur ? (ils restent sur la boîte, retirables, et sont listés comme « empruntés seulement ») |

## Decisions

**Decision** : l'adresse voyage avec les identifiants (`LibraryCredentials.base`), pas dans un réglage lu à part. *Pourquoi* : `libraryRequest` n'a alors qu'une source de vérité pour l'hôte autorisé ; aucun appelant ne peut oublier de la passer.

**Decision** : un champ « Adresse du dossier » toujours visible, prérempli avec Koofr, plutôt qu'un interrupteur « Autre serveur ». *Pourquoi* : un seul état d'écran, et l'adresse Koofr reste lisible comme modèle de format.

**Decision** : l'adresse désigne le dossier des livres lui-même (comme `…/Koofr/aroli/` aujourd'hui), pas la racine du serveur. *Pourquoi* : c'est ce que `childName` et `fetchCatalogue` supposent déjà, et les chemins WebDAV varient trop d'un serveur à l'autre pour deviner.

**Decision** : HTTPS obligatoire, sans exception. *Pourquoi* : le mot de passe part en clair avec chaque requête (authentification Basic) ; un parent qui veut du HTTP doit d'abord mettre un certificat.

**Decision** : les clés de stockage gardent leur nom `koofr_*`, seul le code Kotlin est renommé. *Pourquoi* : zéro migration pour les boîtes existantes.

**Decision** : le livret est une phase 3 séparée. *Pourquoi* : le PDF est un binaire de 7,7 Mo ; on peut livrer le code sans le régénérer.
