---
status: in-progress
sensible: oui
assignee: gougoul88
feature: podcasts
adr: —
chantier: —
---

# Ajouter des podcasts par un fichier podcasts.txt

## Objectif
Le parent ajoute des flux RSS en les écrivant dans `podcasts.txt`, à la racine du dossier choisi (`Documents/aroli`).

## Format
```
# une adresse de flux RSS par ligne
https://feeds.audiomeans.fr/feed/xxxx.xml
```

## Surface
- `data/PodcastRepository.kt` : lecture des lignes (fonction pure), sources ajoutées à `PODCAST_SOURCES`
- `MainActivity.kt` : lire le fichier dans le dossier choisi, au démarrage et au rechargement
- `ui/ParentSettingsScreen.kt` : les afficher et les cocher comme les autres
- `data/LocalFolderRepository.kt` : à confirmer, le `.txt` ne doit pas apparaître comme une histoire
- `app/src/test/java/com/aroli/storybox/data/` : test de la lecture des lignes

## Décisions
- Nom affiché : le titre du flux. Une seule chose à saisir.
- Retrait : effacer la ligne. Aucun bouton à ajouter. - Le fichier est la liste complète, podcasts d’origine compris (demande du parent). Sans fichier lisible, les neuf d’origine reviennent. Modèle : `podcasts.txt` à la racine du dépôt.
- Identifiant : hachage de l'adresse, aucun texte du fichier n'entre dans un chemin.
- `https` seulement, 30 adresses et 64 Ko au plus ; une ligne refusée est ignorée.
- Pas de saisie d'adresse sur le téléphone.

## Critères
- [x] Lignes vides, `#`, `http:`, `file:` et doublons ignorés → unit : sh gradlew testDebugUnitTest
- [x] Au plus 30 adresses retenues → unit : sh gradlew testDebugUnitTest
- [ ] Fichier absent : les podcasts d'origine, sans erreur → manuel : téléphone
- [ ] Adresse ajoutée : le podcast apparaît avec son titre, lecture et téléchargement marchent → manuel : téléphone
- [ ] Ligne effacée : le podcast disparaît au rechargement → manuel : téléphone

## Hors-scope
Pages web d'émissions (seul le flux RSS est lu), filtres d'âge sur les podcasts.
