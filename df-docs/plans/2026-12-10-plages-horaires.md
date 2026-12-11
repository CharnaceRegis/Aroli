---
assignee: gougoul88
created: 2026-12-10
sensible: oui
status: in-progress
feature: duree-ecoute
adr: —
chantier: —
---

# Plages d'écoute par jour

## Objectif

Le parent définit, pour chaque jour de la semaine, une ou deux plages pendant
lesquelles l'enfant peut écouter. Elles remplacent le mode nuit (une seule plage
interdite, identique tous les jours).

## Surface d'édition

Sources sous `app/src/main/java/com/aroli/storybox/`.

| Fichier | Raison |
|---------|--------|
| `data/ListeningHours.kt` (à créer) | Règle pure : lecture/écriture du réglage, plage en cours, minutes restantes, reprise de l'ancien mode nuit |
| `data/ListeningQuota.kt` | `isInWindow` et la partie nuit de `remainingMinutes` remplacées |
| `data/AppSettings.kt` | Stockage des plages ; anciens réglages de nuit seulement lus |
| `player/PlayerViewModel.kt` | Blocage et annonces calculés sur le jour et l'heure |
| `ui/ListeningHoursCard.kt` (à créer) | Saisie des plages dans le menu parent |
| `ui/ParentSettingsScreen.kt` | La carte « Night mode » est remplacée |
| `MainActivity.kt` | Branchement du réglage |
| `app/src/test/java/com/aroli/storybox/data/ListeningHoursTest.kt` (à créer) | Preuves unitaires |
| `app/src/test/java/com/aroli/storybox/data/ListeningQuotaTest.kt` | Cas de la nuit déplacés |

## Hors-scope

- Plages à cheval sur minuit.
- Jour sans aucune écoute, vacances scolaires, jours fériés.
- Durée maximale différente selon le jour (elle reste unique).
- Nouvel écran de blocage : l'image du mode nuit est conservée.

## Phases

### Phase 1 : règle et stockage

**Fichiers** : `data/ListeningHours.kt`, `data/ListeningQuota.kt`, `data/AppSettings.kt`, `player/PlayerViewModel.kt`, tests

**Acceptance criteria** :
- [x] Une heure est autorisée dans la plage 1 ou 2 du jour, début inclus et fin exclue ; les autres jours n'ont pas d'effet → unit : `sh gradlew testDebugUnitTest`
- [x] Les minutes restantes sont le plus court entre le temps du jour et la fin de la plage en cours → unit : `sh gradlew testDebugUnitTest`
- [x] Sans plages enregistrées, un mode nuit actif `21:00`→`07:00` donne `07:00`–`21:00` tous les jours ; inactif, aucune restriction → unit : `sh gradlew testDebugUnitTest`
- [x] La reprise couvre aussi un ancien mode nuit de jour (`12:00`→`14:00` donne `00:00`–`12:00` et `14:00`–`24:00`), début = fin (aucune écoute) et les heures par défaut → unit : `sh gradlew testDebugUnitTest`
- [x] La reprise est calculée à la lecture, sans écriture, et seulement si le nouveau réglage est absent ; des plages désactivées restent désactivées → unit : `sh gradlew testDebugUnitTest`
- [x] Un réglage illisible retombe sur l'ancien mode nuit et ne fait pas planter l'appli → unit : `sh gradlew testDebugUnitTest`
- [x] Jour et heure viennent d'un seul `LocalDateTime.now()` → manuel : lecture de `player/PlayerViewModel.kt`
- [ ] Tant que les réglages ne sont pas lus, rien ne démarre ; hors plage, aucune histoire ne peut être lancée, et la grâce de 5 min reste bornée → manuel : sur le téléphone

**Done quand** : tests, build et lint verts.

### Phase 2 : menu parent

**Fichiers** : `ui/ListeningHoursCard.kt`, `ui/ParentSettingsScreen.kt`, `MainActivity.kt`

**Acceptance criteria** :
- [ ] Un interrupteur active les plages ; chaque jour montre sa plage 1 et, au choix, une plage 2 → manuel : pas de test d'interface dans le projet
- [ ] Les heures se choisissent avec l'horloge Android ; une fin avant le début, ou une plage 2 qui ne commence pas strictement après la fin de la 1, est refusée ; `00:00` en fin veut dire minuit → unit : `sh gradlew testDebugUnitTest` (règle), manuel : horloge
- [x] « Copier sur tous les jours » recopie les plages d'un jour sur les six autres → unit : `sh gradlew testDebugUnitTest`
- [ ] Hors plage, l'écran de nuit s'affiche et le menu parent reste accessible → manuel : sur le téléphone

**Done quand** : tests, build et lint verts, essai sur le téléphone.

## Wireframes

```
Listening hours                    [ on ]
 Monday      07:00–08:00  17:00–20:00  ✎
 Tuesday     07:00–08:00  17:00–20:00  ✎
 Wednesday   09:00–20:30               ✎
 ...

 ✎ Wednesday
   From [09:00]  to [20:30]
   + Second slot
   [ Copy to all days ]        [ OK ]
```

## Risques et points d'attention

- L'heure et le jour viennent du téléphone : un enfant qui sort de l'épinglage peut changer l'heure, ce qui contourne les plages et remet le compteur du jour à zéro. Le contrôle n'est fiable qu'avec le Device Owner, pas encore activé.
- Entre deux plages, l'image de nuit s'affiche en pleine journée. Accepté.

## Décisions

- **Remplacement du mode nuit** : une seule notion, les plages autorisées. *Pourquoi* : deux réglages horaires qui se superposent sont illisibles.
- **Deux plages par jour, la seconde facultative** : validé par l'utilisateur.
- **Stockage** : une seule chaîne dans DataStore (7 jours). *Pourquoi* : aucune dépendance à ajouter.
- **Fin de plage** : même comportement que le début du mode nuit aujourd'hui.
- **Réglage illisible** : repli sur l'ancien mode nuit. *Pourquoi* : avec une saisie à l'horloge, une chaîne illisible vient d'un bug et ne doit pas ouvrir toute la semaine. Aucune valeur invalide n'est enregistrée.
- **Heures internes** : en minutes du jour, 0 à 1440, pour exprimer « jusqu'à minuit ».
- **Première activation sans ancien mode nuit** : `07:00`–`20:00` tous les jours.
