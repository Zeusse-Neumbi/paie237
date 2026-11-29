# Pull request

## Issue liee

Closes #

## Resume

Decrire le changement et le pourquoi.

## Type

- [ ] `feat` — fonctionnalite
- [ ] `fix` — correction
- [ ] `refactor` — refactorisation
- [ ] `test` — tests
- [ ] `docs` — documentation
- [ ] `chore` — build / CI / gouvernance

## Gates executes

Indiquer la commande et le verdict. Ne pas cocher sans sortie reelle.

- [ ] `./scripts/gates.sh compile` — PASS
- [ ] `./scripts/gates.sh format` — PASS
- [ ] `./scripts/gates.sh tests` — PASS
- [ ] `./scripts/gates.sh architecture` — PASS
- [ ] `./scripts/gates.sh coverage` — PASS
- [ ] `./scripts/gates.sh forbidden` — PASS
- [ ] `./scripts/gates.sh dependencies` — PASS
- [ ] `./scripts/gates.sh version` — PASS
- [ ] `./scripts/gates.sh mutation` — PASS (si calcul critique)
- [ ] `./scripts/gates.sh package` — PASS (si packaging)

## Versionning

- [ ] La branche part de `main` et ne contient pas de changement de version non prevu.
- [ ] `CHANGELOG.md` est a jour si le changement est notable.
- [ ] Une release eventuelle suivra `docs/versioning.md`.

## Checklist

- [ ] Le diff est limite a l'issue.
- [ ] Un test couvre le comportement modifie.
- [ ] `docs/domain-paie.md` est a jour si une regle, un taux ou un bareme change.
- [ ] Aucun fichier genere, aucune base locale, aucun secret.
- [ ] Les regles d'architecture sont respectees.
- [ ] Une decision structurante ajoute un ADR.

## Note CI

Les workflows GitHub Actions sont configures mais peuvent etre bloques par la
facturation du compte. Les gates locaux ci-dessus sont la source de verite. Ne pas
affirmer qu'un check CI est vert s'il n'a pas tourne.
