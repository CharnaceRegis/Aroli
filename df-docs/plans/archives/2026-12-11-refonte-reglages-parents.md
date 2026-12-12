---
assignee: CRegis
created: 2026-12-11
sensible: non
status: implemented
feature: reglages-parents
adr: —
chantier: —
---

# Refonte visuelle des réglages parents

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

La page « Réglages parents » prend le style de la maquette Gemini : fond sombre
dégradé, cartes arrondies à bordure fine, une icône à gauche de chaque ligne,
puces de durée d'écoute avec la puce choisie en dégradé violet → orange, curseur
de volume à points avec valeur en pastille. Les options, leurs réglages et leurs
callbacks restent exactement ceux d'aujourd'hui : visuel seulement.

Maquette : `~/Downloads/Gemini_Generated_Image_abhr13abhr13abhr.jpeg` (non versionnée).

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `ui/ParentSettingsScreen.kt` | L'écran : fond, en-tête, cartes, boutons d'action restylés. Signature inchangée |
| `ui/ParentSettingsStyle.kt` (nouveau) | Briques partagées : palette, `SettingsCard`, ligne à icône, puce en dégradé, couleurs de `Switch`, `Checkbox`, `Slider` |
| `ui/ListeningHoursCard.kt` | Carte « Plages d'écoute » dans le même style (icône, interrupteur, lignes de jours) |
| `res/drawable/ic_*.xml` (nouveaux, ~16) | Icônes vectorielles Material Symbols (Apache 2.0) : bouclier-cadenas, fermer, disque, casque, chrono, haut-parleur, batterie, horloge, sablier, calendrier, flèche déroulante, clé, Wi-Fi, corbeille, sortie, livres, info |
| `ParentMenu.kt` | **Non touché** : la signature de `ParentSettingsScreen` ne bouge pas, la compilation le prouve |

## Hors-scope

- Tout changement fonctionnel : aucun réglage ajouté, retiré ou déplacé, aucun callback modifié.
- Les `AlertDialog` du menu parent (code, kiosque, plages) : leur défaut kiosque (la barre de navigation réapparaît) existe déjà, un chantier à part les passera en `KioskDialog`.
- Le mode web (champ URL, « Gérer les histoires ») : conservé tel quel, il prend seulement le thème de l'écran. Sa suppression reste la phase 4 du plan de la bibliothèque.
- `AroliTheme` et les autres écrans (accueil, lecture, présentation).
- `material-icons-extended` : pas de nouvelle dépendance.

## Phases

### Phase 1 : refonte de l'écran

**Fichiers** : `ui/ParentSettingsScreen.kt`, `ui/ParentSettingsStyle.kt`, `ui/ListeningHoursCard.kt`, `res/drawable/ic_*.xml`

**Quoi** : un `MaterialTheme` sombre local à l'écran (couleurs de la maquette) sous un fond dégradé vertical ; en-tête bouclier + titre gras + bouton fermer rond ; chaque bloc devient une carte arrondie à bordure fine avec icône à gauche ; `Slider` aux 18 positions existantes dessinées en points, pouce orange, valeur en pastille ; puces de durée en `FilterChip` dont la sélectionnée est en dégradé ; cases et interrupteurs recolorés. Les éléments absents de la maquette (bibliothèque en ligne, présentation, code, Wi-Fi, cache, quitter, retirer le kiosque) gardent leur place et prennent le style : bibliothèque et option présentation en cartes, actions en lignes à icône, « Retirer le mode kiosque » en rouge.

**Acceptance criteria** :
- [x] Le projet compile et les tests existants restent verts avec `ParentMenu.kt` inchangé (signature préservée) → unit : `sh ./gradlew testDebugUnitTest assembleRelease lintDebug`
- [x] Aucune nouvelle alerte lint sur les fichiers touchés → manuel : le rapport lint est un HTML à lire, pas de commande qui échoue
- [x] Fond dégradé sombre, titre avec bouclier et bouton fermer rond qui ferme bien le menu → manuel : rendu sur la boîte, pas d'outil de rendu Android (`rendu` absent)
- [x] Dossier des histoires : « Choisir le dossier » et chemin du dossier fonctionnent comme avant (interrupteur retiré, voir Retrospective) → manuel : rendu et action sur la boîte
- [x] Podcasts : interrupteur, « Émissions : n/m » déroulant et cases par émission fonctionnent comme avant → manuel : rendu et action sur la boîte
- [x] Mise en veille : saisie en minutes, unité « min » affichée à droite, valeur enregistrée comme avant → manuel : rendu et action sur la boîte
- [x] Volume maximum : points, pouce orange, valeur en pastille, la valeur suit le curseur et reste enregistrée → manuel : rendu et action sur la boîte
- [x] Options d'affichage : batterie, heure et présentation se cochent et agissent comme avant → manuel : rendu et action sur la boîte
- [x] Durée d'écoute : la puce choisie est en dégradé, « aujourd'hui : mm:ss/limite » est affiché, le choix est enregistré → manuel : rendu et action sur la boîte
- [x] Plages d'écoute : interrupteur, liste des jours et édition d'un jour fonctionnent comme avant → manuel : rendu et action sur la boîte
- [x] Bibliothèque en ligne (avec état de la connexion), code parental, Wi-Fi, cache, quitter et retrait du kiosque restent présents et fonctionnels dans le nouveau style → manuel : rendu et action sur la boîte
- [x] L'écran défile jusqu'en bas sans rien couper, le menu reste en portrait → manuel : rendu sur la boîte

**Done quand** : build release signé installé sur la boîte, chaque bloc parcouru par l'utilisateur, aucun réglage modifié par la seule ouverture de l'écran.

## Wireframes

```
┌──────────────────────────────┐
│ 🛡 Réglages parents      (✕) │   fond dégradé sombre
│ ┌──────────────────────────┐ │
│ │ ▭ Mode local      (○──)  │ │   carte arrondie, bordure fine
│ │ [   Choisir le dossier ] │ │
│ │ 📁 Documents/aroli       │ │
│ └──────────────────────────┘ │
│ ┌ 🎧 Podcasts   (──●)      ┐ │
│ │ [Émissions : 16/16 ⌄]    │ │
│ ├ ⏱ Mise en veille  [10 min]┤ │
│ ├ 🔊 Volume max : [100 %]  ┤ │   valeur en pastille orange
│ │ ·················· ●    │ │   curseur à points
│ ├ 🔋 Batterie ☑ · 🕐 Heure ☑┤ │
│ ├ ⌛ Durée d'écoute         ┤ │
│ │ [Sans limite] 30 45 1h 2h│ │   choisie : dégradé violet→orange
│ ├ 📅 Plages d'écoute (──●) ┤ │
│ │ Lundi        07:00–20:00 │ │
│ └──────────────────────────┘ │
│  Hors maquette, même style : │
│  Bibliothèque, présentation, │
│  Code, Wi-Fi, Cache, Quitter │
└──────────────────────────────┘
```

## Risques et points d'attention

- **Contraste** : texte blanc sur le dégradé orange de la puce, et gris sur fond sombre. Lisible sur la maquette, à confirmer sur l'écran du Redmi 9.
- **Thème local** : l'écran porte son propre `MaterialTheme`. Les `AlertDialog` ouverts depuis l'écran en héritent (probablement sans mal, à vérifier) ; `AroliTheme` n'est pas modifié.
- **Icônes à la main** : chaque vector drawable est copié d'un tracé Material Symbols. Un tracé mal recopié se voit tout de suite à l'écran, d'où l'essai sur la boîte.
- **Diff volumineux** : `ParentSettingsScreen.kt` fait 509 lignes. Le gros du diff est du style ; la logique d'état (champs de saisie, dialogues) ne bouge pas.

## Angles morts

| Categorie | Severite | Question |
|-----------|----------|----------|
| `UX degrade` | 🟠 | Que se passe-t-il quand un dialogue (code, plages) s'ouvre sur ce fond sombre : il garde le thème de l'écran ou retombe sur le gris de `AroliTheme` ? |
| `hors-scope implicite` | 🟡 | Les icônes de ligne sont-elles décoratives (`contentDescription = null`) tandis que le bouton fermer garde « Fermer » ? |

## Decisions

- **Icônes** : vector drawables XML copiés des Material Symbols, sans nouvelle dépendance. *Pourquoi* : choix de l'utilisateur ; `material-icons-extended` est lourd pour une quinzaine d'icônes.
- **Thème** : `MaterialTheme` sombre local à l'écran, pas de changement d'`AroliTheme`. *Pourquoi* : la palette de la maquette (dégradé, violet, orange) n'a pas sa place sur l'accueil nocturne noir et gris.
- **Curseur** : `Slider` Material existant (18 positions déjà en place, `steps = 17`), restylé. *Pourquoi* : les points de la maquette sont les crans actuels, aucun curseur maison à maintenir.
- **Éléments hors maquette** : ils gardent leur place et reçoivent le style des cartes. *Pourquoi* : la maquette ne dessine pas tout, mais la demande est « mêmes options qu'aujourd'hui ».
- **Branche** : `feat/reglages-parents`, créée à partir de `feat/presentation-aroli`. *Pourquoi* : l'écran contient déjà la case présentation ajoutée dans le commit `d5d840d`, non poussé.
- **Preuves** : `manuel` pour le rendu. *Pourquoi* : aucune logique ne change, donc rien à prouver en `unit` ; `rendu` est absent d'une appli Android.

## Retrospective

### Divergences vs plan
- Palette ivoire sur noir (jaune des polices de l'app) et ciel étoilé, au lieu du dégradé violet → orange : demandé par l'utilisateur pour être raccord avec l'écran de chargement. Puce choisie = ivoire plein, texte noir ; pouce du curseur ivoire.
- `Starfield` de `LoadingScreen.kt` réutilisé : `Star` devient `internal`, `Starfield` et `drawStars` prennent une liste d'étoiles (défaut inchangé). Le fond du menu a ses 30 étoiles portrait, petites et à 55 % d'opacité.
- Interrupteur Mode web / local et tous les champs du mode web retirés de l'écran. La carte devient « Dossier des histoires » (bouton, icône dossier, `Documents/aroli`). Un `LaunchedEffect` repasse en LOCAL un appareil resté en WEB. Le retrait complet du mode web reste la phase 4 de la bibliothèque (paramètres `contentUrl`, `onContentUrlChange`, `onManageStories` maintenant inutilisés).
- Carte bibliothèque : ligne d'état « Connexion enregistrée » / « Aucune connexion » (identifiants enregistrés, pas un test réseau).
- « aujourd'hui » affiche `mm:ss/limite` (ex. 00:02/60:00) : `ParentMenu.kt` change donc d'une ligne (`listenedSeconds` à la place de `listenedMinutes`), contrairement au plan.
- Ajout de `ic_set_folder.xml`.

### Decouvertes
- `Slider(thumb = …)` est expérimental en material3 1.3.0 : `@OptIn(ExperimentalMaterial3Api::class)`.
- Les `AlertDialog` (code, kiosque, plages) héritent bien du thème ivoire local.
- Demander l'accès au stockage : l'appli utilise le sélecteur de dossier SAF, sans permission manifeste ; un sélecteur lancé au premier démarrage reste à faire (tâche séparée).

### Clôture
- Plan clos à la demande de l'utilisateur ; `/df-review` non lancé.
