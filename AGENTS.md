# AGENTS.md — PAIE 237

Application desktop de paie camerounaise. Java 21 + JavaFX 21 + Maven + SQLite.
Code, packages et documentation en francais. Montants en FCFA.

## Commandes

- Verifier tout : `./mvnw verify`
- Tests rapides : `./mvnw test`
- Un test : `./mvnw test -Dtest=MoteurPaieStandardTest`
- Formater : `./mvnw spotless:apply`
- Lancer l'application : `./mvnw javafx:run`
- Paquet natif (OS courant) : `./mvnw -Pdist package`
- Mutation testing : `./mvnw -Pmutation verify`

Sur Windows, remplacer `./mvnw` par `mvnw.cmd`.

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

## Conventions

- Noms de classes, methodes et packages en francais.
- Tests : JUnit 5 + AssertJ ; cas du rapport nommes `t7_...`, `t8_...`.
- Un test par regle critique ; aucun test n'ouvre de fenetre JavaFX.
- DTO dans `application.dto` ; pas d'entites de persistance dans l'UI.
- Documentation et commentaires en francais, sans accent dans les identifiants.

## Definition of done

1. `./mvnw verify` vert (compilation stricte, tests, ArchUnit, Spotless, JaCoCo).
2. Test ajoute ou mis a jour pour le comportement modifie.
3. `docs/domain-paie.md` mis a jour si une regle, un taux ou un bareme change.
4. Aucun fichier genere, aucune base locale, aucun secret dans le diff.

## Ou chercher

- Glossaire et formules : `docs/domain-paie.md`
- Architecture : `docs/architecture.md`
- Recettes : `docs/recipes/`
- Decisions : `docs/adr/`
- Exemples canoniques : `CalculateurIRPP`, `JdbcEmployeRepository`, `EmployeService`,
  `EmployeDto`, `MoteurPaieStandardTest`.

## Skills et MCP installes

Utiliser les skills reels deja installes, ne pas en creer de nouveaux :

- `java-development` : Java standard, Maven, Spotless, Error Prone, jpackage, CI.
- `java-junit` : tests JUnit 5/AssertJ/Mockito, JaCoCo, PIT.
- `java-docs` : Javadoc et documentation Java.
- `java-diagnostics` : diagnostic JVM (jcmd, JFR, fuites memoire).
- `maven-dependency-audit` : audit des dependances et vulnerabilites.
- `java-code-review` : revue de code Java structuree.
- `test-quality` : qualite des tests JUnit 5/AssertJ.

MCP disponibles : `context7` (documentation de bibliotheques), `javadocs`
(Javadoc et sources Maven Central). `maven-indexer` est optionnel et desactive par
defaut (indexation du cache Maven local). Configuration : `opencode.json`.

## Limites d'action

- Ne pas modifier `target/`, `*.db`, `.env*` ni les secrets.
- Ne pas ajouter ou changer une dependance sans justification et verification.
- Ne pas changer l'architecture sans ADR.
- Ne pas modifier les resultats de reference sans demande explicite.
