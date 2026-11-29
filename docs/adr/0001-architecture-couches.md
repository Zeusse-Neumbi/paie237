# ADR-0001 — Architecture en couches et ports/adapters

- Date : 2026-11-28
- Statut : accepte

## Contexte

L'application doit rester testable sans JavaFX ni base de donnees, et l'adaptateur de
persistance doit pouvoir changer (JDBC aujourd'hui, Hibernate ou une API plus tard) sans
toucher au metier.

## Decision

Le code est organise en quatre couches :

```text
ui -> application -> domain <- infrastructure
                         ^
                    config (composition root)
```

- `domain` ne depend d'aucune technologie.
- `application` orchestre les cas d'usage via les ports du domaine.
- `infrastructure` implemente les ports.
- `ui` depend des services applicatifs et des DTO.
- `config` est la seule racine de composition.

Les regles sont executees par `ArchitectureTest` (ArchUnit) et documentees dans
`docs/architecture.md`.

## Consequences

- Un changement de SGBD ne modifie que `infrastructure`.
- Les tests du moteur sont rapides et deterministes.
- Toute violation de dependance fait echouer `./mvnw verify`.
- Une nouvelle couche ou un nouveau sens de dependance exige un nouvel ADR.
