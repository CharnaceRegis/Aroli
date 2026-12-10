---
status: in-progress
sensible: oui
assignee: gougoul88
feature: kiosque
adr: —
chantier: —
---

# Revenir en téléphone normal depuis l'appli

## Objectif
Le parent ne doit jamais rester bloqué : depuis le menu parent (derrière le code), renoncer au Device Owner.

## Surface
- `MainActivity.kt` : `removeDeviceOwner()` (rend l'accueil, arrête le lock task, `clearDeviceOwnerApp`)
- `ui/ParentSettingsScreen.kt` : bouton « Remove kiosk mode » et confirmation

## Décisions
- Bouton visible seulement si Aroli est Device Owner : sinon « Quit Application » suffit.
- Confirmation obligatoire : réactiver le kiosque exige un ordinateur (adb).

## Critères
- [ ] Le bouton n'apparaît pas sans Device Owner → manuel : téléphone
- [ ] Avec Device Owner, après confirmation, `dpm list-owners` ne liste plus Aroli → manuel : téléphone, activation à valider
- [ ] Build, tests et lint passent → unit : sh gradlew testDebugUnitTest assembleDebug lintDebug

## Hors-scope
Activation du Device Owner, changement du code de secours.

## Cadrage sécurité (relecture du 2026-12-10, après code)
- Invariant : aucun chemin vers `clearDeviceOwnerApp` sans code parent puis confirmation.
- Invariant : un échec de `stopLockTask()` n'empêche pas le retrait (corrigé).
- Ouvert : le menu parent reste ouvert si le téléphone est posé ; l'enfant y accède alors sans code.
- Avant d'activer le Device Owner : changer `000000` ; débogage USB autorisé ; mise à jour par `adb install -r` vérifiée, APK signé avec la même clé. Si l'appli plante au démarrage, c'est la seule issue avant réinitialisation.
- Risque connu : le code de secours `568749` est public (changement hors-scope).
- Critères manuels en plus : redémarrer après retrait, appuyer sur Accueil.
