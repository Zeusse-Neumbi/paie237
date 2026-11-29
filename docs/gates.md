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
| `mutation` | `./scripts/gates.sh mutation` | `domain.calculation` | Score PIT >= 90 % |
| `package` | `./scripts/gates.sh package` | Image jpackage de l'OS courant | `target/dist/` contient un artefact |

## Agrégats

| Agrégat | Commande | Contenu |
|---|---|---|
| `fast` | `./scripts/gates.sh fast` | `compile`, `format`, `tests`, `architecture`, `coverage` |
| `ci` | `./scripts/gates.sh ci` | `fast` + `forbidden`, `dependencies`, `version` |
| `all` | `./scripts/gates.sh all` | `ci` + `mutation`, `package` |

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
| `ci.yml` | `./mvnw -B -ntp verify` | push `main`, PR |
| `mutation.yml` | `./mvnw -B -ntp -Pmutation verify` | lundi 03:00, manuel |
| `release.yml` | `./mvnw -B -ntp -Pdist verify` | tag `v*`, manuel |

Le workflow de release verifie que le tag correspond a la version Maven avant de
construire les archives Linux, Windows et macOS.

## Etat actuel de la CI

Le compte GitHub a un blocage de facturation : les jobs Actions ne demarrent pas. La
variable de depot `CI_BILLING_BLOCKED=true` fait sauter les jobs pour eviter des echecs
rouges. Les gates locaux restent la source de verite. Voir
[`docs/pr-flow.md`](pr-flow.md#8-etat-de-github-actions) et
[`docs/versioning.md`](versioning.md#ci-et-release).

Pour reactiver la CI :

```bash
gh variable set CI_BILLING_BLOCKED --body false
```

## Ajouter un gate

1. Ajouter une fonction `gate_<nom>` dans `scripts/gates.sh`.
2. L'ajouter a `list_gates`, `usage`, et si necessaire aux agregats.
3. Documenter sa ligne dans ce fichier.
4. Tester `./scripts/gates.sh <nom>` et verifier le code de sortie.
