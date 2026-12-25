---
assignee: CRegis
created: 2026-12-25
sensible: non
status: in-progress
feature: duree-ecoute
spec: —
adr: —
chantier: —
---

# Durée d'écoute : bonus du jour et remise à zéro

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

Le parent peut ajouter 15 ou 30 min à la limite d'aujourd'hui (le réglage ne bouge pas), ou remettre à zéro le temps écouté du jour, depuis la carte
« Durée d'écoute par jour » des réglages parents. Aujourd'hui, seule une
limite plus haute (ou « Sans limite ») débloque l'enfant une fois le
quota atteint (voir `df-docs/debug/2026-12-25-quota-pas-remis-a-zero.md`).

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `app/src/main/java/com/aroli/storybox/data/ListeningQuota.kt` | règle pure `limitToday(limit, bonusDate, bonus, today)` |
| `app/src/test/java/com/aroli/storybox/data/ListeningQuotaTest.kt` | test de `limitToday` |
| `app/src/main/java/com/aroli/storybox/data/AppSettings.kt` | clés `bonus_date` et `bonus_minutes`, flow `bonus`, `addBonus(today, minutes)` et `resetListening(today)` |
| `app/src/main/java/com/aroli/storybox/player/PlayerViewModel.kt` | quota et minutes restantes calculés sur la limite du jour ; `limitTodayMinutes` exposé |
| `app/src/main/java/com/aroli/storybox/AroliApp.kt` | passe `limitTodayMinutes` au menu parent |
| `app/src/main/java/com/aroli/storybox/ui/ParentSettingsScreen.kt` | « aujourd'hui : x/limite du jour », ligne « +15 min », « +30 min » (si une limite est réglée) et « Remettre à zéro » (si le compteur n'est pas à 0) |
| `app/src/main/java/com/aroli/storybox/ParentMenu.kt` | câblage `onAddBonus`, `onResetListening`, avec `LocalDate.now()` |

## Hors-scope

- Les plages horaires : une remise à zéro ne débloque pas hors plage.
- Un historique ou un compteur cumulé des remises à zéro.
- La position du podcast ou livre en cours dans les longues listes (sujet à part, plan séparé).

## Phases

### Phase 1 : bonus du jour et remise à zéro

**Fichiers** : `ListeningQuota.kt`, `ListeningQuotaTest.kt`, `AppSettings.kt`, `PlayerViewModel.kt`, `AroliApp.kt`, `ParentSettingsScreen.kt`, `ParentMenu.kt`

**Quoi** : nouvelle fonction de réglage, bouton dans la carte durée, câblage.

**Acceptance criteria** :
- [x] Le bonus du jour s'ajoute à la limite, celui d'un autre jour non, et ne crée pas de limite si « Sans limite » → unit : `app/src/test/java/com/aroli/storybox/data/ListeningQuotaTest.kt`
- [x] Le build et les tests existants passent → unit : `sh ./gradlew testDebugUnitTest lintDebug`
- [ ] Sous « Durée d'écoute par jour », « +15 min » fait passer « aujourd'hui » de 60:24/60:00 à 60:24/75:00 sans changer le réglage 1 h ; « Remettre à zéro » met 00:00 ; sans confirmation → manuel : écran Android, pas de niveau rendu
- [ ] Quota atteint (écran de nuit), après remise à zéro et sortie des réglages, l'enfant peut relancer une histoire → manuel : téléphone réel
- [ ] Le lendemain, la limite repart à 60:00 (bonus perdu) → manuel : écran Android
- [ ] Hors plage horaire, la remise à zéro ne débloque pas la lecture → manuel : téléphone réel

**Done quand** : critères cochés, commit sur `feat/remise-a-zero-ecoute`.

## Wireframes

```
┌ Durée d'écoute par jour ─────────────────┐
│ ⌛ aujourd'hui : 60:24/60:00             │
│ [Sans limite] [30 min] [45 min] [1 h] [2 h]
│ [+15 min] [+30 min] [Remettre à zéro]    │
└──────────────────────────────────────────┘
```

## Risques et points d'attention

- Remise à zéro pendant que la lecture tourne en grâce (`stopAfterGrace`) :
  `blocked` repasse à false, `collectLatest` annule l'arrêt et remet
  `pauseAtEndOfMediaItems` à false. C'est le comportement voulu.
- Icône : réutiliser un drawable existant (`ic_set_hourglass` à défaut) plutôt qu'en ajouter un.

## Decisions

**Pas de confirmation** : un appui remet à zéro. *Pourquoi* : l'écran est déjà
derrière le code parent, c'est le parent qui décide (choix de l'utilisateur, 2026-12-25).

**Bouton dans la carte « Durée d'écoute par jour »**. *Pourquoi* : là où le
compteur s'affiche (choix de l'utilisateur).

**Bonus daté, ajouté à la limite du jour** (choix de l'utilisateur : « ça ajoute du temps à la limite journalière »). *Pourquoi* : le réglage 1 h reste, le bonus tombe à minuit. Remplace une première version qui retirait du temps au compteur.

**Boutons masqués plutôt que grisés** (+15/+30 sans limite réglée, remise à zéro à 00:00). *Pourquoi* : `GradientChip` n'a pas d'état désactivé.

**`limitTodayFlow` froid pour le blocage**, `StateFlow` seulement pour l'écran. *Pourquoi* : une valeur initiale à 0 ferait passer `blocked` à false avant la lecture des réglages.

**Date passée en paramètre** (`today`), comme `addListening`. *Pourquoi* :
même source de date que le compteur, pas d'horloge cachée dans `AppSettings`.
