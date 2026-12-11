# Rendre le dépôt public

Étapes à faire à la main, dans cet ordre.

**Pas avant la revue de la partie web** (bibliothèque en ligne) : le dépôt reste
privé jusque-là.

## 1. CI

Fusionner la PR qui ajoute `.github/workflows/ci.yml` : tests unitaires, lint et
build debug (job `verification`), sur chaque PR et sur `main`.

La CI ne signe pas d'APK release : le keystore reste sur le Mac.

## 2. Visibilité

Settings → General → Danger Zone → Change repository visibility → Public.

Le code parental de secours devient lisible par tous (choix assumé).

## 3. Secrets

Settings → Advanced Security : activer **Secret scanning** et **Push protection**.

## 4. Protection de `main`

Settings → Rules → Rulesets → New ruleset → New branch ruleset.

- Name : `protection main`
- Enforcement status : `Active`
- Bypass list : vide
- Target branches : Include default branch
- Cocher :
  - Restrict deletions
  - Block force pushes
  - Require a pull request before merging, avec Required approvals = 0
  - Require status checks to pass, avec le check `verification` (proposé
    seulement après un premier passage de la CI)

## 5. Tag

Une fois la version 2.0 et la CI sur `main` :

```bash
git switch main && git pull
git tag -a v2.0 -m "Aroli 2.0"
git push origin v2.0
```
