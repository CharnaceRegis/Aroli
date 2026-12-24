---
assignee: CRegis
created: 2026-12-23
sensible: oui
status: implemented
feature: reglages-parents
spec: —
adr: —
chantier: —
---

# Code parent : essais limités et comparaison testée

Cycle normal : `pending` → `in-progress` → `implemented`.

## Objectif

Après 3 codes faux, le dialogue du code parent impose une attente qui grandit à chaque nouvel échec. Fermer puis rouvrir le dialogue ne remet pas le compteur à zéro. La décision (code accepté ? attente restante ?) vit dans des fonctions pures testées. Ce plan traite les findings #3 et #4 de l'audit du 2026-12-23.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `app/src/main/java/com/aroli/storybox/data/ParentCode.kt` (à créer) | `codeAccepted` et `CodeAttempts` : la règle, sans Compose ni `android.*` |
| `app/src/main/java/com/aroli/storybox/ui/ParentCodeDialog.kt` | appelle `codeAccepted`, bloque la saisie et « Valider » pendant l'attente, affiche le compte à rebours |
| `app/src/main/java/com/aroli/storybox/AroliApp.kt` | garde l'état `CodeAttempts` (l. 69), le passe au dialogue (l. 338) |
| `app/src/test/java/com/aroli/storybox/data/ParentCodeTest.kt` (à créer) | tests unitaires des deux fonctions |

## Hors-scope

- Le code de secours reste fixe et en dur (finding #2 en Won't fix, décision du 2026-12-23).
- Pas de persistance du compteur (DataStore) : il repart à zéro au redémarrage de l'app.
- Pas de changement du code par défaut `000000` ni de la longueur du code.
- Les autres findings de l'audit (#1, #7, #8, #15, #21).

## Phases

### Phase 1 : logique pure et tests

**Fichiers** : `data/ParentCode.kt`, `ParentCodeTest.kt`

**Quoi** :
- `codeAccepted(input: String, expected: String): Boolean` : vrai si `input == expected` ou `input == BACKUP_PARENT_CODE`. Un `input` vide est toujours refusé.
- `data class CodeAttempts(val failures: Int = 0, val lockedUntil: Long = 0L)`, avec :
  - `fun remainingMs(now: Long): Long` : `lockedUntil - now`, jamais négatif ; un reste supérieur au plafond de 5 min signale un état restauré après un redémarrage (`elapsedRealtime` reparti de zéro) : il vaut 0, l’état est périmé ;
  - `fun afterFailure(now: Long): CodeAttempts` : `failures + 1`, puis `lockedUntil = max(lockedUntil, now + lockoutMillis(failures + 1))`. Un échec ne raccourcit jamais l'attente ;
  - `fun check(input: String, expected: String, now: Long): CodeResult` (`enum class CodeResult { Accepted, Rejected, Locked }`) : `Locked` si `remainingMs(now) > 0`, **avant** toute comparaison ; sinon `Accepted` ou `Rejected` selon `codeAccepted`. C'est la seule porte : le bouton désactivé n'est qu'un affichage ;
  - la réussite repart d'un `CodeAttempts()` neuf (aucune méthode, l'appelant remet l'état par défaut).
- `fun lockoutMillis(failures: Int): Long` : 0 jusqu'à 3 échecs, puis 30 s au 4ᵉ, et le double à chaque échec suivant, plafonné à 5 min.
- `now` vient de l'appelant (`SystemClock.elapsedRealtime()`), jamais lu dans la logique.

**Acceptance criteria** :
- [x] `codeAccepted` accepte le code réglé et le code de secours ; il refuse un code faux, un code incomplet et une chaîne vide, même quand `expected` est vide → unit : `data/ParentCodeTest.kt` (à créer)
- [x] `lockoutMillis` renvoie 0 pour 0 à 3 échecs, 30 000 pour 4, 60 000 pour 5, 120 000 pour 6, puis plafonne à 300 000 (y compris pour 50 échecs, sans débordement) → unit : `ParentCodeTest.kt`
- [x] `afterFailure` incrémente le compteur et place `lockedUntil` à `now + lockoutMillis(n)` ; un échec pendant une attente active ne diminue pas `lockedUntil` → unit : `ParentCodeTest.kt`
- [x] `remainingMs` décroît avec `now`, ne descend pas sous 0 et ne dépasse pas 300 000 ; un reste supérieur (redémarrage) vaut 0 → unit : `ParentCodeTest.kt`
- [x] `check` renvoie `Locked` pendant l'attente pour le code réglé comme pour le code de secours ; l'état n'est pas remis à zéro ; à la fin de l'attente, le bon code renvoie `Accepted` → unit : `ParentCodeTest.kt`
- [x] Les tests existants passent toujours → unit : `sh ./gradlew testDebugUnitTest`

**Done quand** : tests verts, `lintDebug` vert.

### Phase 2 : branchement du dialogue

**Fichiers** : `ui/ParentCodeDialog.kt`, `AroliApp.kt`

**Quoi** :
- `AroliApp` tient `var codeAttempts by rememberSaveable(stateSaver = …) { mutableStateOf(CodeAttempts()) }`, ou deux `rememberSaveable` simples (`failures`, `lockedUntil`), pour éviter un `Saver` sur mesure. Il le passe au dialogue avec deux rappels : `onFailure` (applique `afterFailure(now)`) et `onSuccess` (remet `CodeAttempts()` puis ouvre les réglages).
- `ParentCodeDialog` reçoit `attempts: CodeAttempts` et remplace sa comparaison inline par `attempts.check(input, expectedCode, SystemClock.elapsedRealtime())`. L'horloge est relue à chaque clic, jamais tirée de l'état `remaining` affiché. Pas d'`onKeyboardAction` ajouté : « Valider » reste la seule entrée. Un `LaunchedEffect(attempts.lockedUntil)` met à jour chaque seconde un état `remaining` tant qu'il est > 0.
- Pendant l'attente : champ désactivé, « Valider » désactivé, libellé « Trop d'essais, réessayer dans m:ss ». « Annuler » reste actif.
- Un échec efface la saisie (le compteur avance à chaque « Valider » refusé, pas à chaque chiffre).

**Acceptance criteria** :
- [x] Sur « Locked », l’appelant ne touche pas à l’état : un code juste pendant l’attente ne remet pas le compteur à zéro (I2) → manuel : pas de test de rendu ; `check` ne rend qu’un `CodeResult`, l’appelant seul modifie l’état
- [x] Le dialogue n'appelle plus `BACKUP_PARENT_CODE` directement ; seul `ParentCode.kt` le lit → unit : `git grep -n BACKUP_PARENT_CODE -- app/src/main` ne liste que `AppSettings.kt` et `ParentCode.kt`
- [x] Sur la boîte : 3 codes faux affichent « Code incorrect », le 4ᵉ bloque la saisie avec un compte à rebours de 0:30 qui descend → manuel : pas de test de rendu dans le projet (`df-docs/tests.md`)
- [x] Fermer puis rouvrir le dialogue pendant l'attente garde le compte à rebours → manuel : idem
- [x] À la fin de l'attente, le bon code ouvre les réglages, et un nouvel échec relance une attente de 1:00 → manuel : idem
- [x] Après une réussite, 3 nouveaux échecs ne bloquent pas → manuel : idem

**Done quand** : critères cochés sur la boîte, `testDebugUnitTest` et `lintDebug` verts.

## Wireframes

```
┌──────────────────────────────┐      ┌──────────────────────────────┐
│ Code parent                  │      │ Code parent                  │
│ ┌──────────────────────────┐ │      │ ┌──────────────────────────┐ │
│ │ ••••••                   │ │  →   │ │ (champ grisé)            │ │
│ └──────────────────────────┘ │      │ └──────────────────────────┘ │
│ Code incorrect               │      │ Trop d'essais, réessayer     │
│                              │      │ dans 0:28                    │
│        Annuler   Valider     │      │        Annuler  (Valider)    │
│ v1.x                         │      │ v1.x                         │
└──────────────────────────────┘      └──────────────────────────────┘
```

## Risques et points d'attention

- Horloge : `System.currentTimeMillis()` saute si l'heure change ; `SystemClock.elapsedRealtime()` est monotone et compte aussi la veille. C'est lui qu'on passe à la logique.
- Parent bloqué par l'enfant : au pire 5 min d'attente, ou un redémarrage de la boîte remet le compteur à zéro. C'est voulu (décision A).
- Le code de secours est soumis à la même attente : sinon l'attente ne protège rien, puisque le secours est un code à deviner comme un autre.

## Angles morts

| Catégorie | Sévérité | Question |
|-----------|----------|----------|
| `UX degrade` | 🟡 | Le compte à rebours continue-t-il de s'afficher correctement si l'écran s'éteint pendant l'attente puis se rallume (mode nuit, veille) ? |

## Decisions

- **Compteur dans `AroliApp`, non persisté** : choix A de l'utilisateur. *Pourquoi* : survit à la fermeture du dialogue (sinon l'attente est contournée), et l'enfant ne peut pas relancer l'app en kiosque ; un redémarrage sert de secours au parent.
- **3 essais gratuits, puis 30 s doublées, plafond 5 min** : *Pourquoi* : une faute de frappe du parent ne coûte rien ; un enfant qui tape au hasard est ralenti à quelques essais par quart d'heure sur un espace de 10⁶ codes.
- **`rememberSaveable` plutôt que `remember`** : *Pourquoi* : une recréation de l'activité (rotation, changement de configuration) ne doit pas remettre le compteur à zéro ; coût nul.
- **`now` injecté** : *Pourquoi* : la logique reste pure et se teste sans horloge.
- **Le code de secours subit aussi l'attente** : *Pourquoi* : voir Risques.
- **Invariants (cadrage du security-reviewer)** : I1, les réglages ne s'ouvrent que sur `check(...) == Accepted`, avec une horloge lue au clic ; I2, un code juste pendant l'attente ne remet pas le compteur à zéro ; I3, `lockedUntil` ne décroît jamais sur un échec ; I4, `remainingMs` ne dépasse jamais 5 min (un reste plus grand est périmé et vaut 0) ; I5, le code de secours n'apparaît ni dans les logs ni à l'écran.
- **Un seul chemin vers les réglages** : vérifié, `showSettings = true` n'existe qu'au succès du dialogue (`AroliApp.kt:344`) ; les trois ouvertures (l. 216, 292, 307) passent par `showCodeDialog`. Rien d'autre à verrouiller.

## Rétrospective

- Phase 1 : 7 tests verts, et 4 mutations des gardes font chacune rougir un test. Agent vierge : pass.
- Phase 2 : les 6 critères sont vérifiés sur l'émulateur, pas encore sur la boîte. Agent vierge : pass avec réserves 🟡. `/df-review` : approve. `/df-review-securite` : ✅ RAS.
- Un reste d'attente > 5 min vaut 0 (état périmé après redémarrage). Un simple plafond aurait affiché 5:00 pendant des heures.
- Un seul rappel `onAttempts(CodeAttempts)` remplace `onFailure`/`onSuccess` : l'état passe d'un bloc.
- Le compte à rebours s'affiche à 0:29 au lieu de 0:30, à cause du temps de la capture : l'attente réelle n'est pas raccourcie.
