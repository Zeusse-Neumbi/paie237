# Contribuer

## Prerequis

- JDK 21 (`java -version`).
- Aucun Maven a installer : utiliser le wrapper (`./mvnw` ou `mvnw.cmd`).
- Aucun serveur de base de donnees : SQLite est embarque.

## Regle d'or

Tout travail part d'une **issue** et arrive sur `main` par une **pull request**.
Aucune poussee directe sur `main`.

```text
issue -> branche -> commits -> gates -> PR -> revue -> squash merge -> tag (release)
```

Details : [`docs/pr-flow.md`](docs/pr-flow.md).

## Branches

- `main` est stable et protege.
- Creer depuis `main` a jour : `feat/<issue>-<slug>`, `fix/<issue>-<slug>`,
  `docs/<issue>-<slug>`, `chore/<issue>-<slug>`.
- Release : `release/vX.Y.Z`.
- Une branche = une issue = un sujet.

## Commits

Format Conventional Commits :

```text
feat(employes): ajoute la fiche employe
fix(cnps): plafonne la base a 750 000
docs(agents): documente le flux PR
chore(build): ajoute les gates executables
```

Le corps explique le pourquoi, pas seulement le quoi.

## Gates avant PR

```bash
./scripts/gates.sh list
./scripts/gates.sh <gate-de-l-issue>
./scripts/gates.sh all      # avant une PR sensible ou une release
```

Chaque gate affiche `PASS`/`FAIL`. La matrice complete est dans
[`docs/gates.md`](docs/gates.md). Un gate en echec doit etre corrige, pas contourne.

## PR

- Titre Conventional Commits.
- Corps base sur `.github/pull_request_template.md`.
- `Closes #<issue>` obligatoire.
- Indiquer les gates lances et leur verdict.
- Diff limite a l'issue.
- Aucun secret, fichier genere ou base locale.

## Revue

- Le diff est limite au sujet.
- Un test couvre le comportement modifie.
- `docs/domain-paie.md` est a jour si une regle, un taux ou un bareme change.
- Les regles d'architecture sont respectees.
- Une decision structurante ajoute un ADR.
- Le `CHANGELOG.md` est mis a jour si le changement est notable.

## Release

Voir [`docs/versioning.md`](docs/versioning.md) :

```bash
./scripts/prepare-release.sh 0.2.0   # branche release + PR
./scripts/tag-release.sh v0.2.0      # apres merge
```

## Agents IA

- Lire `AGENTS.md`, l'issue et `docs/planning.md`.
- Utiliser les skills installes, ne pas en creer de nouveaux.
- Ne pas affaiblir un test ni modifier un resultat de reference sans demande explicite.
- Ne pas ajouter de dependance sans justification.
- Ne pas affirmer qu'un gate ou un check CI est vert sans l'avoir execute.

## Etat de la CI

La CI GitHub Actions est active et obligatoire : `Gates`, `Conventional Commits`,
`Dependency review` et `CodeQL` doivent etre verts avant un merge. Les gates locaux
preparent la PR ; ne jamais affirmer qu'un check est vert s'il n'a pas tourne. Voir
[`docs/ci.md`](docs/ci.md).
