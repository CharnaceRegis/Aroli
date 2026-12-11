---
assignee: CRegis
created: 2026-12-11
sensible: non
status: implemented
feature: presentation-aroli
adr: —
chantier: —
---

# Présentation d'Aroli au premier lancement

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

Au premier lancement, après l'écran d'ouverture (le renard, « Aroli », « la
boîte à histoires »), un second écran écrit un texte de bienvenue lettre à
lettre. Les icônes de l'accueil apparaissent ensuite une à une, chacune avec
une courte description : l'enfant les retrouvera sur le vrai écran. Ces icônes
se rouvrent par un bouton « i » à droite, à côté des réglages. Un réglage du
menu parent remet la présentation au lancement suivant.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `data/Presentation.kt` (nouveau) | Règles pures : quand la présentation s'affiche, quelles actions elle décrit |
| `app/src/test/java/com/aroli/storybox/data/PresentationTest.kt` (nouveau) | Preuve des deux règles |
| `data/AppSettings.kt` | Clé « présentation au prochain lancement », lecture et écriture |
| `CurrentSettings.kt` | Le réglage dans les réglages courants |
| `ParentMenu.kt`, `ui/ParentSettingsScreen.kt` | Case à cocher dans le bloc des options d'affichage |
| `ui/PresentationScreen.kt` (nouveau) | Texte qui s'écrit, puis icônes avec leur description |
| `AroliApp.kt` | Branche d'affichage entre la bibliothèque et l'accueil, état de la présentation et du bouton « i » |
| `KidScreen.kt`, `ui/StoryBoxScreen.kt` | Bouton « i » à côté des réglages, rappel vers `AroliApp` |
| `res/drawable-nodpi/aroli_info.jpg` (nouveau) | Image du bouton, copiée depuis `Download/info.jpeg` |
| `MainActivity.kt` (à confirmer) | `readInitialSettings` lit les réglages au démarrage : le nouveau réglage doit y figurer |

## Hors-scope

- Un tour avec projecteur sur les vrais éléments : écarté, les icônes décrites suffisent.
- Dessiner l'illustration à la main : l'écran est composé avec les icônes déjà
  dans l'appli, tu pourras le remplacer par une image.
- Rejouer le texte qui s'écrit depuis « i » : il n'ouvre que les icônes.
- Modifier l'écran d'ouverture existant.
- Traductions : textes en français seulement.

## Phases

### Phase 1 : présentation au lancement et réglage parent

**Fichiers** : `data/Presentation.kt`, `PresentationTest.kt`, `data/AppSettings.kt`,
`CurrentSettings.kt`, `ParentMenu.kt`, `ui/ParentSettingsScreen.kt`,
`ui/PresentationScreen.kt`, `AroliApp.kt`, `MainActivity.kt`

**Quoi** : au lancement, quand le réglage est à « oui » et que l'écran
d'ouverture a fini de s'effacer, le texte s'écrit, les icônes apparaissent,
puis la flèche « suivant » ramène à l'accueil. Le réglage tombe à « non » à ce
moment-là seulement. La valeur lue au démarrage décide : cocher la case
pendant la session ne déclenche rien avant le lancement suivant.

**Acceptance criteria** :
- [x] La présentation s'affiche seulement si elle est activée, que le chargement est fini et que la boîte n'est pas fermée par les horaires → unit : `app/src/test/java/com/aroli/storybox/data/PresentationTest.kt` (à créer)
- [x] Après l'écran d'ouverture, le texte s'écrit lettre à lettre → manuel : écran Android, vérifié sur la boîte
- [x] Le texte fini, les icônes apparaissent une à une avec leur description, puis la flèche « suivant » → manuel : écran Android, vérifié sur la boîte
- [ ] Toucher l'écran pendant l'écriture ou l'apparition affiche tout d'un coup → manuel : écran Android, vérifié sur la boîte
- [ ] La flèche « suivant » ramène à l'accueil et le lancement suivant ne remontre pas la présentation → manuel : écran Android, vérifié sur la boîte
- [ ] Quitter en pleine présentation la remet au lancement suivant → manuel : écran Android, vérifié sur la boîte
- [ ] La case « Montrer la présentation au prochain lancement » du menu parent la remet au lancement suivant, sans la montrer pendant la session → manuel : écran Android, vérifié sur la boîte
- [ ] Les horaires d'écoute qui ferment la boîte pendant la présentation affichent l'écran de nuit ; elle repart du début ensuite → manuel : écran Android, vérifié sur la boîte

**Done quand** : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug -q`
passe, l'APK est installé sur la boîte et les critères manuels sont vus.

### Phase 2 : bouton « i »

**Fichiers** : `KidScreen.kt`, `ui/StoryBoxScreen.kt`, `ui/PresentationScreen.kt`,
`AroliApp.kt`, `res/drawable-nodpi/aroli_info.jpg`, `data/Presentation.kt`,
`PresentationTest.kt`

**Quoi** : le bouton rond « i » s'ajoute à droite de l'heure et des réglages.
Il ouvre par-dessus l'accueil la liste des icônes, déjà toutes affichées, sans
le texte qui s'écrit. Une croix la referme. Rien n'est écrit dans les réglages.

**Acceptance criteria** :
- [x] La liste des icônes n'a une ligne « bibliothèque » que si l'accueil a le bouton bibliothèque → unit : `app/src/test/java/com/aroli/storybox/data/PresentationTest.kt`
- [x] Le bouton « i » est à droite, avec l'image `info.jpeg`, et ouvre la liste des icônes → manuel : écran Android, vérifié sur la boîte
- [ ] La flèche de retour ramène à l'accueil, sans changer le réglage du menu parent → manuel : écran Android, vérifié sur la boîte
- [ ] Toucher « i » repousse la mise en veille comme les autres gestes → manuel : écran Android, vérifié sur la boîte

**Done quand** : même commande de build qu'en phase 1, APK sur la boîte,
critères manuels vus.

## Wireframes

Écran d'ouverture existant, inchangé, puis fondu vers le texte qui s'écrit :
```
┌───────────────────────────────────────────────────────┐
│                                                       │
│     Voici Aroli, ta boîte à histoires interactives.   │
│     Choisis un livre ou un podcast, touche, et        │
│     écoute. Voici comment ça marche▌                  │
│                                                       │
└───────────────────────────────────────────────────────┘
```

Le texte monte à gauche, les icônes apparaissent à droite une à une :
```
┌───────────────────────────────────────────────────────┐
│ Voici Aroli, ta     [cover]     Touche pour écouter   │
│ boîte à histoires   [livres]    Trie tes histoires    │
│ interactives.       [📚]        Emprunte des livres   │
│ Choisis un livre…   [graine]    L'énergie de la boîte │
│                     [⚙]         Pour les parents      │
│                     [ⓘ]         Revoir cette aide     │
│                                      C'est parti ▶    │
└───────────────────────────────────────────────────────┘
```
Derrière « i » : les mêmes lignes, déjà affichées, sans le texte, avec une
croix en haut à droite à la place de « C'est parti ».

## Risques et points d'attention

- Les textes (bienvenue et descriptions) sont de moi : à relire pour un enfant de 10 ans.
- La liste des icônes est composée avec celles de l'appli : si une icône change,
  elle suit toute seule.
- Un `Dialog` ferait réapparaître la barre de navigation en kiosque : la
  présentation est une branche d'écran, pas une fenêtre.

## Decisions

- **Enchaînement** : écran d'ouverture existant, puis texte qui s'écrit, puis icônes sur le même écran. *Pourquoi* : c'est ton déroulé ; l'écran d'ouverture dit déjà « Aroli, la boîte à histoires », une page de bienvenue de plus ferait doublon.
- **Toucher pendant l'animation** : affiche tout d'un coup. *Pourquoi* : un enfant qui lit vite ne doit pas attendre, et une personne qui rouvre la liste non plus.
- **Déclencheur** : le premier accueil affiché après l'ouverture, pas le premier livre lu. *Pourquoi* : c'est le premier moment où l'enfant voit l'appli.
- **Valeur par défaut du réglage** : « oui ». *Pourquoi* : une boîte neuve montre la présentation sans rien régler. Ta boîte déjà en service la verra une fois après la mise à jour : tu la passes, puis tu recoches la case juste avant d'offrir la boîte.
- **Moment de la valeur** : lue une fois au démarrage. *Pourquoi* : cocher la case dans le menu parent ne doit pas faire sauter la présentation à la fermeture du menu.
- **Fin de la présentation** : le réglage tombe à « non » au clic sur « C'est parti ». *Pourquoi* : une appli tuée en route doit la remontrer.
- **Bouton « i »** : n'ouvre que les icônes. *Pourquoi* : le texte de bienvenue n'a de sens qu'à la première fois.
- **Icônes** : composées avec celles déjà dans l'appli plutôt qu'une image dessinée. *Pourquoi* : l'enfant les reconnaîtra à l'identique sur le vrai écran, et rien n'est à fournir.
- **Barre de navigation** : branche d'écran dans la chaîne de `AroliApp.kt`, avant l'accueil et après l'écran de nuit. *Pourquoi* : le kiosque, et la nuit passe devant.
- **Orientation** : rien à prévoir, l'appli est verrouillée en paysage (`sensorLandscape`).

## Retrospective

### Divergences vs plan
- Ligne COVER retirée de la liste (l'image n'est pas celle des histoires, demande de l'utilisateur).
- Pas de bouton « C'est parti » : la flèche de retour retournée (`aroli_retour_arrow`, scaleX = -1) fait « suivant ».
- Pas de croix pour « i » : la flèche de retour dans son sens d'origine, en bas à gauche.
- « i » rejoue la liste avec son animation (pop, descriptions lettre à lettre) sans le texte d'accueil.
- Ligne `INFO` (« Revoir cette présentation ») ajoutée à la liste, entre la graine et les réglages.
- Étoiles de l'ouverture réutilisées derrière les deux écrans (`Starfield`), pause du texte portée à 4,5 s.
- `aroli_info.jpg` réduit à 256 px.

### Decouvertes
- La fenêtre démarre ~75 px à droite du bord gauche (encoche paysage) : `PresentationScreen` lit `getLocationOnScreen` pour centrer sur l'écran.

### Clôture
- Plan clos à la demande de l'utilisateur avec 7 critères manuels non vus sur la boîte (toucher qui saute à la fin, lancement suivant sans présentation, quitter en route, case du menu parent, nuit pendant la présentation, « i » qui repousse la veille, retour de « i » sans changer le réglage). `/df-review` non lancé.
- Avant d'offrir la boîte : recocher « Montrer la présentation » (défaut « oui »).
