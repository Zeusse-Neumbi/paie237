# Flux de contribution : issue -> branche -> PR -> merge

Ce depot suit un flux **issue-first** et **PR-only**. Aucune modification n'arrive sur
`main` sans passer par une pull request.

## 1. Issue

Tout travail commence par une issue GitHub :

- un bug : template `bug` ;
- une fonctionnalite : template `feature` ;
- une tache technique : template `task` ;
- un epic : template `epic`, avec des sous-issues.

Une issue est **prete** quand elle contient :

- un objectif mesurable ;
- le perimetre et le hors-perimetre ;
- les fichiers ou zones concernes ;
- les criteres d'acceptation ;
- les gates a executer ;
- les dependances (issues bloquantes) ;
- le milestone et les labels `area:*` / `priority:*`.

Une issue bloquee porte le label `status:blocked` et cite l'issue bloquante.

## 2. Branche

Creer une branche depuis `main` a jour :

```bash
git switch main
git pull --ff-only
git switch -c feat/<issue>-<slug>
```

Conventions :

| Prefixe | Usage |
|---|---|
| `feat/` | fonctionnalite |
| `fix/` | correction |
| `docs/` | documentation |
| `chore/` | build, outillage, gouvernance |
| `release/` | preparation de release (`release/vX.Y.Z`) |

Le nom de branche contient le numero d'issue : `feat/42-crud-employes`.

## 3. Implementation

- Lire `AGENTS.md`, `docs/planning.md` et la section concernee de `docs/domain-paie.md`.
- Respecter l'architecture et les invariants.
- Ajouter ou mettre a jour les tests.
- Mettre a jour la documentation si une regle, un taux, un schema ou un gate change.
- Ne pas melanger plusieurs sujets dans une meme branche.

## 4. Gates

Executer le ou les gates de l'issue :

```bash
./scripts/gates.sh compile tests coverage
./scripts/gates.sh all      # avant une PR sensible ou une release
```

Chaque gate affiche `PASS` ou `FAIL`. Le detail est dans [`docs/gates.md`](gates.md).
Un echec doit etre corrige avant la PR ; ne jamais affaiblir un test ou baisser un seuil
pour faire passer un gate.

## 5. Commit et PR

Commits Conventional Commits :

```text
feat(employes): ajoute la fiche employe
fix(cnps): plafonne la base a 750 000
docs(agents): documente le flux PR
chore(build): ajoute les gates executables
```

Creer la PR :

```bash
git push -u origin HEAD
gh pr create --fill --base main
```

La PR doit :

- contenir `Closes #<issue>` dans le corps ;
- suivre `.github/pull_request_template.md` ;
- indiquer les gates lances et leur verdict ;
- rester limitee a l'issue ;
- ne contenir aucun secret, fichier genere ou base locale.

## 6. Revue et merge

- La PR est relue (humain ou agent reviewer).
- Les commentaires sont resolus.
- Les gates locaux sont verts.
- Le merge se fait **en squash** via GitHub, puis la branche est supprimee.
- L'issue est fermee automatiquement par `Closes #N`.

Regles :

- pas de push direct sur `main` ;
- pas de force-push sur une branche partagee ;
- pas de merge avec un gate en echec ;
- pas de merge d'une PR qui contient des changements hors sujet.

## 7. Release

Une release suit le flux decrit dans [`docs/versioning.md`](versioning.md) :

1. issue de release et milestone ;
2. branche `release/vX.Y.Z` via `./scripts/prepare-release.sh X.Y.Z` ;
3. PR de release ;
4. merge ;
5. tag `vX.Y.Z` via `./scripts/tag-release.sh vX.Y.Z` ;
6. publication des archives par le workflow de release.

## 8. Etat de GitHub Actions

Les workflows CI, mutation et release sont dans le depot. Le compte GitHub utilisé pour
ce depot a un blocage de facturation qui empeche actuellement le demarrage des jobs
Actions. La variable de depot `CI_BILLING_BLOCKED=true` fait donc **sauter** les jobs
au lieu de produire des echecs rouges.

Tant que ce blocage existe :

- les gates locaux (`./scripts/gates.sh`) sont la source de verite ;
- les resultats des gates sont copies dans la PR ;
- la protection de `main` exige une PR mais pas encore les checks CI.

Des que la facturation est retablie :

```bash
gh variable set CI_BILLING_BLOCKED --body false
```

Puis ajouter les checks `Verification (ubuntu-latest)` et
`Verification (windows-latest)` aux checks obligatoires de la protection de branche.
