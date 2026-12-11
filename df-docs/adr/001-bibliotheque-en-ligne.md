---
feature: bibliotheque-en-ligne
chantiers: []
---

# 001 — Bibliothèque en ligne

**Statut : accepté** (2026-12-11)

## Contexte

Aroli, boîte à histoires en mode kiosque offerte à un enfant, lit un dossier du téléphone.
Le mode web actuel remplace ce dossier au lieu de le compléter, et pointe par défaut vers le dépôt d'origine.
Il faut pouvoir alimenter la boîte à distance, simplement, sans compte Google.
Aucun hébergement ni NAS n'existe aujourd'hui.

## Décision

Aroli ajoute au dossier local une bibliothèque en ligne en HTTPS protégé, où l'enfant choisit les livres à prendre sur la boîte.

La bibliothèque est un dossier `aroli` sur Koofr, lu en WebDAV avec un mot de passe d'application ; chaque livre y est un sous-dossier (audio et jaquette).

Les livres pris dans la bibliothèque sont téléchargés dans `Documents/aroli` ; la suppression ne retire que ceux-là, et l'original reste en ligne. La position d'écoute d'un livre supprimé est conservée.

On y accède par un bouton « Bibliothèque » séparé, et le mode web actuel est supprimé.

## Alternatives écartées

- **Mode web actuel, à la place du local** : les deux doivent être actifs en même temps.
- **Synchro d'un dossier Google Drive** : pas de compte Google sur la boîte.
- **Syncthing** : le Mac et la boîte doivent être allumés en même temps.
- **HTTPS simple avec un fichier catalogue, comme le mode web actuel** : il faudrait régénérer le catalogue à chaque livre, alors qu'avec WebDAV déposer le dossier suffit.
- **SFTP** : demande une bibliothèque SSH dans l'appli.
- **kDrive (Infomaniak), pourtant déjà disponible** : pas de WebDAV avec l'offre kSuite Standard ([FAQ Infomaniak](https://www.infomaniak.com/en/support/faq/2419/synchronize-kdrive-via-webdav-on-windows)).
- **Copie automatique de tout le contenu en ligne** : l'enfant doit choisir et pouvoir supprimer.

## Conséquences

- Rien à héberger soi-même : publier un livre, c'est déposer son dossier sur Koofr. Accès WebDAV vérifié depuis le Mac le 2026-12-11, pas encore depuis la boîte.
- La boîte dépend de l'offre Koofr ; WebDAV étant un standard, changer d'hébergeur reste possible.
- Le mot de passe d'application ouvre tout le compte Koofr, pas le seul dossier `aroli` : ce compte est réservé à Aroli.
- L'appli doit pouvoir écrire dans le dossier, qu'elle ne fait que lire aujourd'hui (`MainActivity.kt:29`) : il faudra le rechoisir une fois.
- Le mot de passe d'application est stocké en clair dans l'espace privé de l'appli, jamais dans le code ni le dépôt ; la sauvegarde Android est désactivée (`allowBackup`) pour qu'il n'en sorte pas.
- Emprunter un livre demande du Wi-Fi, l'écouter ensuite n'en demande pas.
- Ne mettre en ligne que des histoires qu'on a le droit de diffuser.
- Le dépôt reste privé tant que cette partie web n'est pas revue.
