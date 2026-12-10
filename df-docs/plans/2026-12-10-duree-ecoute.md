---
assignee: CRegis
created: 2026-12-10
sensible: oui
status: in-progress
feature: duree-ecoute
adr: —
chantier: —
---

# Durée d'écoute par jour

## Objectif

Le parent limite le temps d'écoute quotidien de l'enfant.

## Surface

- `data/ListeningQuota.kt` (nouveau) : les règles, en fonctions pures.
- `data/AppSettings.kt` : durée choisie, date et temps écouté.
- `player/PlayerViewModel.kt` : compte le temps pendant que le son joue, écran éteint compris.
- `MainActivity.kt`, `ui/ParentSettingsScreen.kt` : écran de blocage et réglage.
- `ListeningQuotaTest.kt` (nouveau).

## Phase unique

- [x] Le temps d'un autre jour ne compte pas ; la limite 0 ne bloque jamais ; la limite atteinte bloque → unit : `sh gradlew testDebugUnitTest`
- [x] La limite atteinte ou la plage horaire commencée, l'histoire en cours a 5 min au plus, puis le son baisse et s'arrête ; rien d'autre ne démarre → manuel : lecture réelle sur le téléphone
- [x] L'enfant est prévenu à 30, 15, 5 et 1 min, puis qu'il a 5 min pour finir (annonce à l'écran de 10 s) → manuel : lecture réelle ; unit pour les paliers
- [x] Une histoire interrompue reprend où elle en était, une histoire finie repart du début → manuel : lecture réelle ; unit pour la règle
- [ ] Le compteur est conservé après redémarrage → manuel : appareil réel

## Invariants (cadrage `security-reviewer`)

- Le blocage vit dans `PlayerViewModel` : aucun démarrage tant que le compteur n'est pas lu ou si le temps est épuisé.
- Temps mesuré avec `elapsedRealtime`, écrit toutes les 5 s et à chaque arrêt.
- Limite atteinte pendant une pause : l'histoire ne reprend pas.

Contournements acceptés : changement de date, effacement des données ou réinstallation (fermés par le mode Device Owner), code parent resté à sa valeur par défaut.

## Hors-scope

Durées différentes selon le jour, plusieurs plages horaires.

## Décisions

- **Seul le temps de lecture compte** (choix utilisateur) ; pause et navigation non.
- **L'histoire en cours a 5 minutes de marge au plus** (choix utilisateur), comme pour la plage horaire.
- **La position de chaque histoire est mémorisée** (choix utilisateur).
- **Illimité par défaut**, puis 30, 45, 60 ou 120 min. *Pourquoi* : aucun changement sans action du parent.
- **Remise à zéro au changement de date** du téléphone.
