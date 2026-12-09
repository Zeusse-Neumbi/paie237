# Documentation

Point d'entree pour les developpeurs, les utilisateurs, les exploitants et les agents.

| Document | Contenu |
|---|---|
| [Manuel utilisateur](manuel-utilisateur.md) | Installation, comptes, employes, contrats, paie, documents, sauvegarde et depannage. |
| [Exploitation](exploitation.md) | Emplacements, sauvegarde/restauration, mise a jour, journaux, verrou, smoke, signature et surveillance. |
| [Release 1.0](release-1.0.md) | Checklist de sortie, procedure de tag, verification des artefacts, limites et rollback. |
| [Architecture](architecture.md) | Regle de dependance, packages, moteur, persistance, securite. |
| [Domaine paie](domain-paie.md) | Glossaire, chaine de calcul, arrondis, source des taux, cas de reference. |
| [Planning](planning.md) | Roadmap, epics, sous-issues, dependances et protocole d'execution. |
| [Flux PR](pr-flow.md) | Issue -> branche -> gates -> PR -> merge. |
| [Gates](gates.md) | Matrice des gates, commandes, criteres et mapping CI. |
| [CI](ci.md) | Workflows, checks requis, protection de main, tags et hooks. |
| [Securite, roles et audit](securite-roles-audit.md) | Modele de menace, matrice des roles, catalogue d'audit, procedures et preuves. |
| [UI/UX](ui/README.md) | Contrat de design, tokens, ecrans, UX, accessibilite, fidelite. |
| [Presentation 1.0](presentation/paie237-1.0/index.html) | Deck de soutenance 18 slides, captures reelles, notes orateur et PDF. |
| [Versionning](versioning.md) | SemVer, CHANGELOG, releases, tags et rollback. |
| [Runbook release](release-runbook.md) | Installateurs, signature, verification et manifeste de mise a jour. |
| [Smoke paquets](smoke-packages.md) | Mode smoke du lanceur, commandes Linux/Windows/macOS et limites. |
| [Documents de paie](recipes/documents-paie.md) | Generation PDF/Excel, nommage, chemins, apercu, limites et tests. |
| [Recettes](recipes/) | Pas-a-pas pour ajouter une regle, une table, un service ou un ecran. |
| [Recette paie mensuelle](recipes/scenario-paie-mensuelle.md) | Parcours complet : employes, elements, calcul, validation, cloture, documents et audit. |
| [Decisions](adr/) | Decisions d'architecture datees et leurs consequences. |
| [Contribution](../CONTRIBUTING.md) | Branches, commits, verification, revue. |
| [Agent guide](../AGENTS.md) | Commandes, invariants et definition of done pour les agents. |

## Liens GitHub

- Project : https://github.com/users/Zeusse-Neumbi/projects/6
- Issues : https://github.com/Zeusse-Neumbi/paie237/issues
- Pull requests : https://github.com/Zeusse-Neumbi/paie237/pulls

## Regle de mise a jour

- Une modification de comportement met a jour les tests.
- Une modification de regle, taux, bareme ou schema met a jour `domain-paie.md`.
- Une modification d'installation, de sauvegarde, de mise a jour ou d'exploitation met a
  jour `manuel-utilisateur.md` et `exploitation.md`.
- Une decision structurante ajoute un ADR.
- Une nouvelle procedure recurrente ajoute une recette.
- Une modification de gate ou de version met a jour `gates.md` ou `versioning.md`.
