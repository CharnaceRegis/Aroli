---
assignee: CRegis
created: 2026-12-12
sensible: non
status: in-progress
feature: podcasts
spec: —
adr: —
chantier: —
---

# Séries des podcasts et recherche

## Objectif

Dans un podcast, les épisodes d'une même série sont rangés dans un sous-dossier. À partir du niveau 2, une loupe à côté de la flèche permet à l'enfant de chercher un titre au clavier.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `data/Series.kt` (à créer) | règle des séries et comparaison des titres, pures |
| `data/PodcastRepository.kt` | niveau « série » et liste complète pour la recherche |
| `player/PlayerViewModel.kt` | recherche en cours, retour, liste de lecture d'un livre |
| `ui/SearchDialog.kt` (à créer) | saisie au clavier |
| `ui/StoryStrip.kt`, `ui/StoryBoxScreen.kt`, `KidScreen.kt` | loupe à côté de la flèche |
| `res/drawable-nodpi/aroli_loupe.jpg` (à créer) | icône fournie par l'utilisateur |
| `test/…/SeriesTest.kt` (à créer), `PodcastRepositoryTest.kt` | preuves |

## Hors-scope

- Récupérer les séries de l'appli Radio France (absentes du flux RSS).
- Dédoublonner les rediffusions.
- Recherche à l'accueil (niveau 1) et recherche vocale.

## Phases

### Phase 1 : séries

**Acceptance criteria** :
- [x] « Série : épisode » et « Série 1/5 : épisode » donnent « Série » ; « Bande-annonce » et « Épisode 12 » ne font pas de série → unit : `SeriesTest.kt`
- [x] Une série d'au moins 2 épisodes devient un sous-dossier, les autres restent en vrac ; le retour remonte d'un niveau ; les identifiants d'épisodes ne changent pas → unit : `PodcastRepositoryTest.kt`

**Done quand** : `sh ./gradlew testDebugUnitTest` est vert.

### Phase 2 : recherche

**Acceptance criteria** :
- [x] La recherche ignore accents, majuscules et apostrophes ; tous les mots doivent y être → unit : `SeriesTest.kt`
- [x] Au niveau du podcast elle trouve aussi les épisodes rangés dans les séries ; dans une série, seulement ceux de la série → unit : `PodcastRepositoryTest.kt`
- [x] La loupe est à côté de la flèche, absente à l'accueil ; la flèche ferme d'abord la recherche → manuel : écran vérifié sur l'émulateur, pas de test de rendu

**Done quand** : tests verts et parcours joué sur l'émulateur.

## Wireframes

```
 🔋                                  18:50  ⓘ ⚙
 [Louvre 0/15] [Passion foot 1/4] [Épisode seul] …
                   ← retour   🔍
```

## Risques et points d'attention

- Les chapitres d'un livre s'enchaînent : une recherche ne doit pas raccourcir la liste de lecture.
- Des titres peuvent imiter une série (Olma : « Episode 20 : … »), d'où l'exclusion.

## Angles morts

| Catégorie | Sévérité | Question |
|-----------|----------|----------|
| `UX degrade` | 🟡 | Au niveau du podcast, la série écoutée en dernier n'est pas mise en avant : gênant ? |

## Décisions

- **Seuil** : 2 épisodes. *Pourquoi* : un dossier d'un seul épisode ajoute un toucher pour rien.
- **Place d'une série** : à celle de son épisode le plus récent ; les séries numérotées se lisent de 1 à n. *Pourquoi* : le neuf reste en tête.
- **Portée de la recherche** : le dossier ouvert, livres comme podcasts. *Pourquoi* : « niveau 2 et 3 ».
- **Saisie** : boîte de dialogue, validée par la touche loupe du clavier. *Pourquoi* : en paysage le clavier cacherait les cartes.
