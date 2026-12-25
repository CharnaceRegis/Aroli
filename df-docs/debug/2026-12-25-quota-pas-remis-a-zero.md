# Suivi d'hypothèses — temps par jour pas remis à zéro

**Date :** 2026-12-25
**Symptôme :** limite réglée à 60 min le 2026-12-24 ; le 2026-12-25, sur le téléphone, le temps du jour ne repart pas de zéro.
**Fichiers concernés :** `data/ListeningQuota.kt`, `data/AppSettings.kt`, `player/PlayerViewModel.kt`

```mermaid
flowchart TD
    A[Lecture en cours] --> B["countListening : toutes les 5 s"]
    B --> C["addListening(LocalDate.now(), elapsed)"]
    C --> D[(DataStore : LISTENED_DATE, LISTENED_MS)]
    E["clock : LocalDateTime.now() toutes les 10 s"] --> F
    D --> F["listenedToday(date, ms, aujourd'hui)"]
    F --> G[listenedMs → écran parent « aujourd'hui »]
    F --> H[quotaReached → blocked]
    style E fill:#ffa726
    style F fill:#ff6b6b
```

---

## Hypothèses

### ~~H1 — l'horloge de l'appareil est restée au 24~~

- **Mécanisme supposé :** appareil à la mauvaise date, donc `LocalDate.now()` rend encore le 24.
- **Validation :** `adb shell date`, fuseau, heure auto.
- **Résultat :** ❌ infirmée
- **Preuve :** téléphone `M2004J19C` : `2026-12-25`, `Europe/Paris`, `auto_time=1`.

### ~~H2 — l'appli installée n'a pas la remise à zéro~~

- **Mécanisme supposé :** build ancien (`lastUpdateTime=2026-12-12 21:51`) d'avant la logique de date.
- **Validation :** `git show 63effe0:…/PlayerViewModel.kt`, commit de main le plus proche avant l'installation.
- **Résultat :** ❌ infirmée
- **Preuve :** même `clock`, même `listenedToday` (l. 118-129) depuis `63c17ec` (2026-12-10).

### H3 — le temps affiché a bien été écouté aujourd'hui

- **Mécanisme supposé :** une histoire a joué depuis minuit (ce matin, ou pendant la nuit) : le compteur est daté du 25, il est juste.
- **Validation :** valeur exacte de « aujourd'hui : … » sur l'écran parent, et écoute ou non depuis minuit.
- **Résultat :** ✅ confirmée : le temps est bien du 25, mais joué la nuit, pas le matin
- **Preuve :** écran parent à 12 h 45 : `aujourd'hui : 60:24/60:00`. Processus relancé à 12 h 38 : un compteur daté du 24 afficherait `00:00`, il est donc daté du 25. Plages 08:00-20:00 actives : rien n'a pu jouer entre minuit et 8 h. 24 s au-delà de 60 min : arrêt par l'enfant ou fin de chapitre pendant la grâce de 5 min.


### H4 — la remise à zéro de minuit annule l'arrêt en cours

- **Mécanisme supposé :** limite atteinte juste avant minuit, l'arrêt après 5 min de grâce (`stopAfterGrace`) est lancé dans `collectLatest` (`PlayerViewModel.kt:195`). À minuit le compteur repart de zéro, `blocked` repasse à false : `collectLatest` annule l'arrêt et remet `pauseAtEndOfMediaItems` à false. La lecture continue la nuit et mange le temps du 25 jusqu'à 60 min, puis s'arrête en fin de piste (d'où 60:24 et non ~65:00).
- **Validation :** plages désactivées ou différentes la nuit du 24 (sinon le blocage de 20:00 tient à minuit) ; écoute en cours vers minuit.
- **Résultat :** ✅ confirmée : plages retirées la nuit du 24 puis remises, lecture la nuit (parent)
- **Preuve :** lecture du code ; 60:24 = arrêt en fin de piste 24 s après la limite.

---

## Cause confirmée

**Hypothèse :** H4.
**Mécanisme :** plages retirées, la lecture a continué après minuit. Le compteur s'est bien remis à zéro, puis la nuit a consommé les 60 min du 25. Le code fait ce qu'il dit : le quota est par jour calendaire, ce sont les plages qui protègent la nuit.
**Fix proposé :** pas de correctif de code. Palliatif demandé par le parent : bouton de remise à zéro du compteur dans les réglages parents (feature à planifier à part).
