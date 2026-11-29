# Versionning et releases

PAIE 237 suit [Semantic Versioning](https://semver.org/lang/fr/) :
`MAJEUR.MINEUR.CORRECTIF`.

## Regles

- `main` porte toujours une version de developpement `X.Y.Z-SNAPSHOT`.
- Une branche `release/vX.Y.Z` porte la version de release `X.Y.Z`.
- Un tag de release est `vX.Y.Z` et pointe sur le commit de merge de la PR de release.
- `CHANGELOG.md` est la source humaine des changements ; il contient toujours une
  section `[Unreleased]` sur `main`.
- `jpackage` derive sa version de `pom.xml` via `build-helper:parse-version` ; il n'y a
  pas de version a maintenir en double.

## Sources de verite

| Element | Source |
|---|---|
| Version Maven | `pom.xml` (`project.version`) |
| Version du paquet natif | `parsedVersion` derive de `project.version` |
| Historique | `CHANGELOG.md` |
| Release publiee | tag Git `vX.Y.Z` + GitHub Release |
| Gate de coherence | `./scripts/gates.sh version` |

## Cycle de developpement

1. Une issue est planifiee dans un milestone (`v0.2.0`, etc.).
2. La PR associee est mergee sur `main`.
3. `main` reste en `X.Y.Z-SNAPSHOT`.
4. Le `CHANGELOG.md` est mis a jour dans la PR (section `Unreleased`).

## Preparer une release

Prerequis : `main` propre, a jour, gates verts.

1. Mettre a jour `CHANGELOG.md` : completer `Unreleased`.
2. Lancer :

```bash
./scripts/prepare-release.sh 0.2.0
```

Le script :

- verifie l'arbre propre et `main` a jour ;
- lance `./scripts/gates.sh all` ;
- passe `pom.xml` en `0.2.0` ;
- insere `## [0.2.0] - AAAA-MM-JJ` dans le CHANGELOG ;
- cree `release/v0.2.0`, commit, push et ouvre la PR de release.

3. Faire relire et merger la PR (squash).
4. Tagger depuis `main` :

```bash
git switch main
git pull --ff-only
./scripts/tag-release.sh v0.2.0
```

5. Le workflow `release.yml` construit les archives Linux, Windows et macOS et les
   attache a la GitHub Release.

## Apres la release

`main` est maintenant en version `0.2.0` (sans `-SNAPSHOT`). Ouvrir une PR de
reprise :

```bash
./scripts/next-iteration.sh 0.3.0-SNAPSHOT
```

Le script passe `pom.xml` en `0.3.0-SNAPSHOT`, ajoute une section `[Unreleased]` si
necessaire, cree `chore/next-iteration`, commit, push et ouvre la PR.

Le gate `version` refuse une version de release sur une branche qui n'est pas
`release/*` ou un tag.

## Correctifs

Pour un correctif sur une version publiee :

1. creer une issue `fix:` et un milestone de correctif (`v0.2.1`) ;
2. brancher depuis `main` (ou depuis le tag si un backport est necessaire) ;
3. appliquer le correctif, tests et gates ;
4. PR, merge, puis `./scripts/tag-release.sh v0.2.1`.

## Rollback

- Ne jamais supprimer un tag publie.
- En cas de regression, publier un correctif `X.Y.Z+1`.
- Conserver les archives de release precedentes sur GitHub.
- Documenter l'incident dans `CHANGELOG.md` (section `Fixed`).

## CI et release

Le workflow de release verifie :

```text
tag Git vX.Y.Z == pom.xml X.Y.Z
CHANGELOG.md contient ## [X.Y.Z]
```

Le compte GitHub actuel a un blocage de facturation qui empeche le demarrage des jobs
Actions. La variable `CI_BILLING_BLOCKED=true` fait sauter les jobs. Les scripts locaux
restent la source de verite ; une fois la facturation retablie, passer la variable a
`false` et rendre les checks CI obligatoires dans la protection de `main`.
