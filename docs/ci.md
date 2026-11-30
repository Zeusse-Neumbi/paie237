# CI, protection de branche et hooks

Ce document decrit la chaine de qualite qui protege `main`. Les gates locaux
restent la reference d'execution ; la CI les rejoue et bloque la fusion.

## 1. Workflows

| Workflow | Fichier | Declencheur | Role |
|---|---|---|---|
| `CI` | `.github/workflows/ci.yml` | PR, push `main`, manuel | `./scripts/gates.sh ci` sur Ubuntu |
| `Cross-platform` | `.github/workflows/cross-platform.yml` | push `main`, manuel | tests Windows et macOS |
| `PR title` | `.github/workflows/pr-title.yml` | PR | Conventional Commits |
| `Dependency review` | `.github/workflows/dependency-review.yml` | PR | vulnerabilites hautes |
| `Mutation testing` | `.github/workflows/mutation.yml` | lundi 03:00, PR calcul, manuel | PIT >= 90 % |
| `Release` | `.github/workflows/release.yml` | tag `v*`, manuel | jpackage, checksums, attestations |

Les actions sont epinglees par SHA de commit. Dependabot met a jour les pins
(`github-actions`) et les dependances Maven chaque semaine.

## 2. Checks requis sur `main`

La protection de branche exige :

- une pull request (aucun push direct, **proprietaire inclus**) ;
- les checks `Gates`, `Conventional Commits`, `Dependency review` et `CodeQL` ;
- une branche a jour (`strict`) ;
- la resolution des conversations ;
- un historique lineaire ;
- aucun force-push et aucune suppression ;
- `enforce_admins: true`, sans acteur de contournement.

Les checks `Cross-platform (...)` et `PIT sur le moteur de paie` ne sont pas
requis sur chaque PR : ils tournent sur `main`, en hebdomadaire ou sur les
chemins de calcul.

### Pourquoi 0 approbation ?

Le depot est mono-mainteneur : exiger une approbation externe bloquerait le
proprietaire, qui ne peut pas approuver sa propre PR. La PR reste obligatoire.
Des qu'un second mainteneur existe, passer `required_approving_review_count`
a 1.

## 3. Protection des tags

Un ruleset protege `refs/tags/v*` : pas de suppression, pas de mise a jour, pas
de force-update. La creation reste possible pour `scripts/tag-release.sh`.

## 4. Hook local

```bash
./scripts/install-hooks.sh
```

Le hook `.githooks/pre-push` :

- refuse un push sur `main` ;
- lance `./scripts/gates.sh fast` avant le push.

Derogation ponctuelle pour un WIP :

```bash
SKIP_GATES=1 git push
```

Ne jamais utiliser `SKIP_GATES=1` pour merger : la CI reste obligatoire.

## 5. Facturation GitHub Actions

L'ancien contournement `CI_BILLING_BLOCKED=true` est supprime : il faisait
sauter les jobs et rendait les checks requis inutiles. Si les minutes Actions
sont indisponibles, la CI ne peut pas demarrer et `main` reste **volontairement**
bloque. Les gates locaux permettent de preparer la PR, pas de la merger.

Diagnostic :

```bash
gh run list --limit 20
gh variable list
```

## 6. Commandes utiles

```bash
./scripts/gates.sh list
./scripts/gates.sh ci
./scripts/gates.sh all
gh pr checks <numero>
```

## 7. Ajouter ou modifier un check requis

1. Modifier le workflow et verifier le nom exact du job.
2. Ouvrir une PR de test et laisser le check tourner.
3. Mettre a jour la protection :

```bash
gh api -X PUT repos/Zeusse-Neumbi/paie237/branches/main/protection \
  --input protection.json
```

4. Mettre a jour ce document et `docs/gates.md`.
