# AGENTS.md — PAIE 237

Application desktop de paie camerounaise. Java 21 + JavaFX 21 + Maven + SQLite.
Code, packages et documentation en francais. Montants en FCFA.

## Flux obligatoire

1. Partir d'une issue GitHub (label `type:*`, `area:*`, `priority:*`).
2. Creer une branche depuis `main` a jour : `feat/<issue>-<slug>`, `fix/...`,
   `docs/...` ou `chore/...`.
3. Implementer, tester, documenter.
4. Lancer les gates de l'issue avec `./scripts/gates.sh`.
5. Commit Conventional Commits, push, PR avec `Closes #<issue>`.
6. Merge uniquement via PR (squash), puis supprimer la branche.

Interdits : push direct sur `main`, force-push, merge avec un gate en echec, PR hors
sujet. Details : `docs/pr-flow.md`.

## Commandes

- Gates : `./scripts/gates.sh list` puis `./scripts/gates.sh <gate>`
- Verification complete : `./scripts/gates.sh all`
- Verification CI locale : `./scripts/gates.sh ci`
- Installer les hooks : `./scripts/install-hooks.sh`
- Tests rapides : `./mvnw test`
- Un test : `./mvnw test -Dtest=MoteurPaieStandardTest`
- Formater : `./mvnw spotless:apply`
- Lancer l'application : `./mvnw javafx:run`
- Paquet natif : `./scripts/gates.sh package`
- Mutation testing : `./scripts/gates.sh mutation`

Sur Windows, utiliser `mvnw.cmd` et Git Bash pour les scripts.

## Architecture (non negociable)

```text
ui -> application -> domain <- infrastructure ; config assemble.
```

- `domain` : aucune dependance technique (pas de JavaFX, SQLite, slf4j).
- `application` : ports du domaine uniquement, jamais infrastructure ni UI.
- `infrastructure` : implemente les ports, ne depend pas de l'UI.
- `ui` : services et DTO, jamais les repositories JDBC.
- `config` : seule racine de composition.

Details : `docs/architecture.md`. Regles executees par `ArchitectureTest`.

## Invariants metier

- Argent : `BigDecimal` uniquement, arrondi `HALF_UP` au franc. Jamais `double`/`float`.
- Taux, plafonds et baremes : toujours depuis `ReferentielPaie` / `parametre_paie` /
  `bareme_irpp`. Ne jamais coder un taux en dur.
- Resultats de reference (300 000 -> net 267 269, cout 346 350) : ne pas les modifier
  sans specification explicite.
- SQL : `PreparedStatement` uniquement, jamais de concatenation.
- Schema : toute modification passe par une migration versionnee + test.
- Ne jamais affaiblir un test pour le faire passer.
- Ne jamais journaliser un mot de passe, un hash ou un secret.
- Toute operation sensible verifie la session et alimente le journal d'audit.

## Gates et definition of done

Matrice complete : `docs/gates.md`. Chaque gate affiche `PASS`/`FAIL` et retourne un code
non nul en cas d'echec. Ne jamais declarer une tache terminee sans avoir lance le gate et
lu son verdict.

Definition of done :

1. Le ou les gates de l'issue sont `PASS`.
2. Test ajoute ou mis a jour pour le comportement modifie.
3. `docs/domain-paie.md` mis a jour si une regle, un taux ou un bareme change.
4. Documentation et `CHANGELOG.md` mis a jour si necessaire.
5. Aucun fichier genere, aucune base locale, aucun secret dans le diff.

## Versionning

- `main` reste en `X.Y.Z-SNAPSHOT`.
- Une release part de `release/vX.Y.Z`, passe par une PR, puis est taguee `vX.Y.Z`.
- `jpackage` derive sa version de `pom.xml` ; ne pas maintenir de version en double.
- Gate de coherence : `./scripts/gates.sh version`.
- Procedure complete : `docs/versioning.md`.

## Planning

- Plan de route, epics et sous-issues : `docs/planning.md`.
- Project GitHub : https://github.com/users/Zeusse-Neumbi/projects/6
- Une issue doit contenir objectif, perimetre, fichiers, criteres d'acceptation, gates,
  dependances et milestone.
- Une PR ferme une issue (`Closes #N`). Une issue bloquee porte `status:blocked`.

## Ou chercher

- Glossaire et formules : `docs/domain-paie.md`
- Architecture : `docs/architecture.md`
- Recettes : `docs/recipes/`
- Decisions : `docs/adr/`
- Gates : `docs/gates.md`
- Contrat UI/UX : `docs/ui/` et `design/DESIGN.md`
- Flux PR : `docs/pr-flow.md`
- Versionning : `docs/versioning.md`
- Exemples canoniques : `CalculateurIRPP`, `JdbcEmployeRepository`, `EmployeService`,
  `EmployeDto`, `MoteurPaieStandardTest`.

## Skills et MCP installes

Utiliser les skills reels deja installes, ne pas en creer de nouveaux :

- `java-development`, `java-junit`, `java-docs`, `java-diagnostics` (awesome-copilot).
- `maven-dependency-audit`, `java-code-review`, `test-quality` (decebals).

MCP : `context7` (documentation de bibliotheques), `javadocs` (Javadoc et sources Maven
Central), `maven-indexer` (cache Maven local, active). Configuration : `opencode.json`.

## Limites d'action

- Ne pas modifier `target/`, `*.db`, `.env*` ni les secrets.
- Ne pas ajouter ou changer une dependance sans justification et verification.
- Ne pas changer l'architecture sans ADR.
- Ne pas modifier les resultats de reference sans demande explicite.
- Ne pas pousser directement sur `main` ni contourner une PR.
- La CI GitHub est obligatoire : `main` exige une PR, les checks `Gates`,
  `Conventional Commits`, `Dependency review` et `CodeQL`, un historique lineaire et
  aucun contournement admin. Voir `docs/ci.md`.
- Si GitHub Actions est indisponible, `main` reste bloque. Les gates locaux preparent
  la PR ; ne jamais affirmer qu'un check CI est vert s'il n'a pas tourne.
