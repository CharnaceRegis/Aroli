---
status: in-progress
sensible: oui
assignee: CharnaceRegis
feature: livres-a-choix
adr: —
chantier: —
---

# 2026-12-20 · Livres à choix (étape 1)

## Objectif
Lire un dossier d'aventure : chapitres selon le parcours, choix à l'écran, fins, reprise.

## Format vérifié sur le gabarit reçu (hors dépôt)
- 10 identifiants (`chapitre-01`, `03a`, `08b`…), 2 choix, 4 parcours ; chaque chapitre a un lien, un choix ou une fin. `chapters/` est vide.

## Écarts avec le code actuel
- Un livre = tous les audios d'un dossier en liste ExoPlayer, dans l'ordre numérique : toutes les branches s'enchaîneraient.
- Les chapitres sont à la racine du livre ; le gabarit les range dans `chapters/`, qui s'afficherait comme un sous-livre.
- Le marque-page ne garde qu'un chapitre, pas le chemin suivi.
- La durée totale et la coche « lu » supposent que toutes les pistes sont écoutées.
- Couverture annoncée en `cover.webp` (à produire), format non reconnu par l'app.
- `manifest.json` ne sert à rien à l'app : noms et pronoms des personnages sont figés.
- Koofr ne télécharge que l'audio et les images directs : ni JSON ni `chapters/`.

## Décisions proposées
- Une aventure = dossier contenant `choices.json` ; les autres livres ne changent pas.
- Navigation en Kotlin pur (`data/Adventure.kt`), JSON lu avec kotlinx-serialization déjà présent : aucune dépendance.
- `choices.json` est le seul fichier lu (`titre` facultatif, sinon nom du dossier) ; l'audio d'un chapitre est `chapters/<id>.mp3`.
- Ajouter `webp` aux images reconnues.
- Un seul chapitre dans le lecteur ; à sa fin : lien, écran de choix ou fin.
- Sauvegarde : liste des chapitres traversés (DataStore) ; position : mécanisme actuel.
- Toucher un choix lance la suite, sauf horaire ou quota bloquant ; le choix reste enregistré.
- Fin : « Retour » ou « Recommencer ». Coche à la première fin atteinte, sans durée totale.
- Fichier désigné = nom exact trouvé dans `chapters/`, jamais un chemin construit ; JSON limité à 64 Ko.
- Erreur (JSON illisible, choix sans option, destination ou audio manquant, boucle de liens) : message simple, retour possible.

## Invariants de sécurité (revue du plan)
- Aucun démarrage (lien, choix, Recommencer, reprise) sans `blocked == false`.
- JSON borné à la lecture ; une erreur de lecture ou d'imbrication ne fait pas planter.
- Parcours enregistré revalidé contre le graphe ; une boucle revient à la première visite.
- Un choix ne vaut qu'une fois, et seulement si l'écran l'attend.
- `chapters/` n'est ni listé ni cherché : l'aventure a son propre écran.

## Hors-scope
Koofr, variables dans les textes, production des MP3, lecture des scripts, retour sur un choix précédent.

## Étapes après validation
1. Copier la fiche dans `df-docs/plans/`, revue sécurité du plan.
2. Modèle, navigation et tests. 3. Lecteur et reprise. 4. Écran de choix et fins. 5. Revue.

## Critères
- [x] Les 4 parcours d'un gabarit factice de même structure atteignent une fin (test unitaire) ; l'histoire fournie reste hors du dépôt, vérifié à la main. Ni commit ni push.
- [x] La reprise restaure chapitre et parcours ; un parcours devenu invalide repart du début (test)
- [x] Choix absent et destination manquante donnent une erreur sans plantage (test)
- [x] Les livres ordinaires se lisent comme avant (tests existants)
- [x] Sur téléphone, avec des MP3 factices : choisir, quitter, reprendre, finir (manuel) — fait sur émulateur (API 37) le 2026-12-21, pas sur un vrai téléphone
- [x] `sh ./gradlew testDebugUnitTest assembleDebug lintDebug` passe
