# Gates executables

Chaque gate a un **perimetre explicite**, une **commande unique** et un **verdict
lisible** : `PASS` ou `FAIL`. Le script retourne un code de sortie non nul en cas
d'echec, ce qui permet a un agent de s'arreter et de corriger.

## Matrice

| Gate | Commande | Perimetre | Critere de passage |
|---|---|---|---|
| `compile` | `./scripts/gates.sh compile` | Toutes les sources principales | Compilation Error Prone/NullAway/`-Werror` sans erreur |
| `format` | `./scripts/gates.sh format` | Tous les fichiers Java | `spotless:check` sans violation |
| `tests` | `./scripts/gates.sh tests` | Tests unitaires et d'integration | 0 echec, 0 erreur |
| `architecture` | `./scripts/gates.sh architecture` | Regles ArchUnit | 8 regles vertes |
| `coverage` | `./scripts/gates.sh coverage` | Tests + JaCoCo | Bundle >= 80 % lignes / 65 % branches ; moteur >= 95 % / 85 % |
| `forbidden` | `./scripts/gates.sh forbidden` | Bytecode principal | Aucune API interdite |
| `dependencies` | `./scripts/gates.sh dependencies` | Dependances declarees/utilisees | Aucun probleme |
| `version` | `./scripts/gates.sh version` | `pom.xml`, `CHANGELOG.md`, tag | Version SNAPSHOT sur main, release sur `release/*`, tag coherent |
| `mutation` | `./scripts/gates.sh mutation` | `domain.calculation` et `application.service.PeriodePaieService` | Score PIT >= 90 % |
| `package` | `./scripts/gates.sh package` | Installateur et image applicative de l'OS courant | Installateur attendu + `target/dist/app-image/` presents |
| `smoke` | `./scripts/gates.sh smoke` | Lanceur du paquet de l'OS courant, base temporaire | Code 0, `user_version` attendu, tables du noyau, integrite SQLite |

## Agrégats

| Agrégat | Commande | Contenu |
|---|---|---|
| `fast` | `./scripts/gates.sh fast` | `compile`, `format`, `tests`, `architecture`, `coverage` |
| `ci` | `./scripts/gates.sh ci` | `fast` + `forbidden`, `dependencies`, `version` |
| `all` | `./scripts/gates.sh all` | `ci` + `mutation`, `package` + `smoke` |

## Pourquoi `clean` ?

Les gates qui compilent utilisent `clean` pour eviter un piege connu de compilation
incrementale : les annotations de nullabilite des records peuvent ne pas etre propagees
aux classes de test si `target/classes` est reutilise. Un gate doit etre deterministe,
meme s'il est un peu plus lent.

## Lire le resultat

Exemple :

```text
=== GATE format ===
scope:   tous les fichiers Java, Spotless check
command: ./mvnw -B -ntp spotless:check
GATE format: PASS
```

En cas d'echec :

```text
GATE format: FAIL (exit 1)
```

L'agent doit :

1. lire la premiere erreur, pas la derniere ;
2. corriger la cause ;
3. relancer **le meme gate** ;
4. ne pas passer au gate suivant avant un `PASS`.

## Mapping CI

| Workflow | Commande | Declencheur |
|---|---|---|
| `ci.yml` | `./scripts/gates.sh ci` | PR, push `main`, manuel |
| `cross-platform.yml` | `./mvnw -B -ntp clean test` | push `main`, manuel |
| `pr-title.yml` | regex Conventional Commits | PR |
| `dependency-review.yml` | `actions/dependency-review-action` | PR |
| `mutation.yml` | `./mvnw -B -ntp -Pmutation verify` | lundi 03:00, PR calcul ou cycle de vie periode, manuel |
| `release.yml` | `./mvnw -B -ntp -Pdist verify` | tag `v*`, manuel |
| `smoke-packages.yml` | `./scripts/gates.sh package` puis `./scripts/smoke-package.sh --skip-build` | PR (Linux), push `main`, manuel |

La CI rejoue les gates et bloque la fusion. La protection de `main`, les checks
requis, les tags et le hook local sont documentes dans [`docs/ci.md`](ci.md).

Le workflow de release verifie que le tag correspond a la version Maven, genere
les checksums SHA256 et atteste la provenance des archives.

Le smoke des paquets natifs est documente dans [`smoke-packages.md`](smoke-packages.md) :
il demarre le lanceur avec une base temporaire, verifie le schema puis quitte sans UI.

## Ajouter un gate

1. Ajouter une fonction `gate_<nom>` dans `scripts/gates.sh`.
2. L'ajouter a `list_gates`, `usage`, et si necessaire aux agregats.
3. Documenter sa ligne dans ce fichier.
4. Tester `./scripts/gates.sh <nom>` et verifier le code de sortie.
