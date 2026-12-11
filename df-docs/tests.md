# Tests du projet

Mapping lu par `/df-plan`, `/df-assert` et l'agent `test-writer` : comment
chaque niveau de preuve s'exécute ici. Une commande doit tourner telle
quelle depuis la racine du dépôt ; `{fichier}` est remplacé par le fichier
de test cité dans le critère. Un critère qui cite une commande complète la
lance telle quelle (sauf effet distant ou destructif), sans passer par
ce tableau.

| Niveau | Commande | Emplacement des tests |
|--------|----------|-----------------------|
| unit | `sh ./gradlew testDebugUnitTest` | `app/src/test/java/com/aroli/storybox/` |
| integration | absent | — |
| rendu | absent | — |
| manuel | — | — |

`rendu` est absent : `/df-browser-qa` vise le web, pas une appli Android.
L'écran se vérifie sur la boîte (`manuel`).

## Conventions

- Nommage des fichiers de test : `<Module>Test.kt` (JUnit 4)
- Mocks et fixtures partagés : aucun
- Les tests tournent sur la JVM du Mac : pas d'API Android (`android.*`) dans
  la logique testée
