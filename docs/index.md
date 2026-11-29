# Documentation

Point d'entree pour les developpeurs et les agents.

| Document | Contenu |
|---|---|
| [Architecture](architecture.md) | Regle de dependance, packages, moteur, persistance, securite. |
| [Domaine paie](domain-paie.md) | Glossaire, chaine de calcul, arrondis, source des taux, cas de reference. |
| [Recettes](recipes/) | Pas-a-pas pour ajouter une regle, une table, un service ou un ecran. |
| [Decisions](adr/) | Decisions d'architecture datees et leurs consequences. |
| [Contribution](../CONTRIBUTING.md) | Branches, commits, verification, revue. |
| [Agent guide](../AGENTS.md) | Commandes, invariants et definition of done pour les agents. |

## Regle de mise a jour

- Une modification de comportement met a jour les tests.
- Une modification de regle, taux, bareme ou schema met a jour `domain-paie.md`.
- Une decision structurante ajoute un ADR.
- Une nouvelle procedure recurrente ajoute une recette.
