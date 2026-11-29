# Contribuer

## Prerequis

- JDK 21 (`java -version`).
- Aucun Maven a installer : utiliser le wrapper (`./mvnw` ou `mvnw.cmd`).
- Aucun serveur de base de donnees : SQLite est embarque.

## Branches

- `main` est stable et protege.
- Une modification part d'une branche `feat/...`, `fix/...`, `chore/...` ou `docs/...`.
- Une branche = un sujet. Ne pas melanger refactor, formatage et comportement.

## Commits

Format Conventional Commits :

```text
feat(paie): ajoute la prime d'anciennete
fix(cnps): plafonne la base a 750 000
test(irpp): couvre la tranche a 35 %
docs(agents): documente la recette de migration
chore(build): active Error Prone
```

Le corps explique le pourquoi, pas seulement le quoi.

## Verification avant commit

```bash
./mvnw verify
```

Cette commande execute : compilation stricte, tests, ArchUnit, Spotless, JaCoCo,
analyse des dependances. Pour un calcul critique :

```bash
./mvnw -Pmutation verify
```

## Revue

- Le diff est limite au sujet.
- Un test couvre le comportement modifie.
- `docs/domain-paie.md` est a jour si une regle, un taux ou un bareme change.
- Aucun fichier genere, aucune base locale, aucun secret.
- Les regles d'architecture sont respectees.
- Une decision structurante ajoute un ADR.

## Agents IA

- Lire `AGENTS.md` avant toute modification.
- Utiliser les skills installes, ne pas en creer de nouveaux.
- Ne pas affaiblir un test ni modifier un resultat de reference sans demande explicite.
- Ne pas ajouter de dependance sans justification.
