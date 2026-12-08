# Plan de route

Ce document est la carte de execution. Les issues GitHub sont la source de verite ;
ce document explique l'ordre, les dependances et le protocole.

## Principes

- Une issue = un sujet = une branche = une PR.
- Chaque issue a un objectif, un perimetre, des fichiers, des tests, des gates,
  des criteres d'acceptation et des dependances.
- Les epics sont decoupees en sous-issues liees dans GitHub.
- Un agent ne commence une issue que si ses dependances sont closes.
- Un gate en echec bloque la PR.

## Milestones

| Milestone | Objectif | Statut |
|---|---|---|
| v0.1.0 | Fondation agent-ready, gouvernance, build strict. | Livre |
| v0.2.0 | CRUD employes et contrats. | Livre |
| v0.3.0 | Saisie de paie et cycle des periodes. | Livre |
| v0.4.0 | Bulletins PDF et exports Excel. | Livre |
| v0.5.0 | Administration, audit et securite. | Livre (#17, #122) |
| v1.0.0 | Release de production et exploitation. | En preparation (#125), non publie |

Project GitHub : https://github.com/users/Zeusse-Neumbi/projects/6

## Vue d'ensemble

| Epic | Issue | Milestone | Sous-issues |
|---|---|---|---|
| E1 | [#14](https://github.com/Zeusse-Neumbi/paie237/issues/14) | v0.2.0 | 6 |
| E2 | [#15](https://github.com/Zeusse-Neumbi/paie237/issues/15) | v0.3.0 | 5 |
| E3 | [#16](https://github.com/Zeusse-Neumbi/paie237/issues/16) | v0.4.0 | 4 |
| E4 | [#17](https://github.com/Zeusse-Neumbi/paie237/issues/17) | v0.5.0 | 5 |
| E5 | [#18](https://github.com/Zeusse-Neumbi/paie237/issues/18) | v1.0.0 | 4 |
| E6 | [#2](https://github.com/Zeusse-Neumbi/paie237/issues/2) | v0.1.0 | 8 |
| E7 | [#55](https://github.com/Zeusse-Neumbi/paie237/issues/55) | v0.2.0 -> v0.5.0 | 8 |

## Protocole d'execution d'une issue

1. Lire l'issue et ses dependances.
2. Verifier que les dependances sont closes.
3. Creer la branche depuis `main` : `feat/<issue>-<slug>`.
4. Lire `AGENTS.md`, `docs/domain-paie.md` et les fichiers concernes.
5. Implementer par petits pas, avec un test par comportement.
6. Lancer les gates listes dans l'issue.
7. Mettre a jour la documentation et le CHANGELOG si necessaire.
8. Commit Conventional Commits, push, PR avec `Closes #<issue>`.
9. Repondre aux revues, relancer les gates, merger en squash.

## Definition of Ready

- [ ] Objectif et perimetre explicites.
- [ ] Fichiers ou zones identifies.
- [ ] Criteres d'acceptation verifiables.
- [ ] Gates identifies.
- [ ] Dependances identifiees.
- [ ] Milestone et labels renseignes.

## Definition of Done

- [ ] Gates de l'issue `PASS`.
- [ ] Tests ajoutes ou mis a jour.
- [ ] Documentation a jour.
- [ ] `CHANGELOG.md` a jour si notable.
- [ ] PR mergee et issue fermee.
- [ ] Branche supprimee.

## E1 - epic: CRUD employes et contrats

Issue : [#14](https://github.com/Zeusse-Neumbi/paie237/issues/14) · Milestone `v0.2.0` · Priorite `P1`

Rendre la gestion des employes et des contrats complete et fiable dans l'application.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E1.1 feat(domain): figer les invariants Employe et Contrat | [#19](https://github.com/Zeusse-Neumbi/paie237/issues/19) | Domain | P1 | S | - | `compile`, `tests`, `coverage`, `mutation` |
| E1.2 feat(persistence): CRUD complet des employes | [#20](https://github.com/Zeusse-Neumbi/paie237/issues/20) | Persistence | P1 | M | E1.1 | `compile`, `tests`, `coverage`, `dependencies` |
| E1.3 feat(persistence): CRUD complet des contrats | [#21](https://github.com/Zeusse-Neumbi/paie237/issues/21) | Persistence | P1 | M | E1.1 | `compile`, `tests`, `coverage`, `dependencies` |
| E1.4 feat(ui): ecran liste et fiche employe | [#22](https://github.com/Zeusse-Neumbi/paie237/issues/22) | UI | P1 | M | E1.2, E1.3 | `compile`, `tests`, `coverage` |
| E1.5 feat(ui): formulaire contrat et historique | [#23](https://github.com/Zeusse-Neumbi/paie237/issues/23) | UI | P1 | M | E1.3, E1.4 | `compile`, `tests`, `coverage` |
| E1.6 test: scenario CRUD employe et contrat | [#24](https://github.com/Zeusse-Neumbi/paie237/issues/24) | Docs | P1 | S | E1.2, E1.3, E1.4, E1.5 | `format`, `version` |

## E2 - epic: saisie de paie et cycle des periodes

Issue : [#15](https://github.com/Zeusse-Neumbi/paie237/issues/15) · Milestone `v0.3.0` · Priorite `P1`

Permettre la saisie des elements variables et le pilotage complet d'une periode de paie.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E2.1 feat(domain): regles de saisie des elements de paie | [#25](https://github.com/Zeusse-Neumbi/paie237/issues/25) | Domain | P1 | M | - | `compile`, `tests`, `coverage`, `mutation` |
| E2.2 feat(persistence): CRUD ElementPaie et verrouillage | [#26](https://github.com/Zeusse-Neumbi/paie237/issues/26) | Persistence | P1 | M | E2.1 | `compile`, `tests`, `coverage`, `dependencies` |
| E2.3 feat(service): cycle de vie complet d'une periode | [#27](https://github.com/Zeusse-Neumbi/paie237/issues/27) | Domain | P1 | M | E2.1, E2.2 | `compile`, `tests`, `coverage`, `mutation` |
| E2.4 feat(ui): ecran de saisie des elements | [#28](https://github.com/Zeusse-Neumbi/paie237/issues/28) | UI | P1 | L | E2.2, E2.3 | `compile`, `tests`, `coverage` |
| E2.5 test: scenario de paie complet et documentation | [#29](https://github.com/Zeusse-Neumbi/paie237/issues/29) | Docs | P1 | S | E2.1, E2.2, E2.3, E2.4 | `format`, `version` |

## E3 - epic: bulletins PDF et exports Excel

Issue : [#16](https://github.com/Zeusse-Neumbi/paie237/issues/16) · Milestone `v0.4.0` · Priorite `P1`

Produire les documents de paie et les exports attendus par les utilisateurs.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E3.1 feat(document): port et generation PDF des bulletins | [#30](https://github.com/Zeusse-Neumbi/paie237/issues/30) | Packaging | P1 | M | - | `tests`, `coverage`, `dependencies` |
| E3.2 feat(document): export Excel de l'etat des paies | [#31](https://github.com/Zeusse-Neumbi/paie237/issues/31) | Packaging | P1 | M | E3.1 | `tests`, `coverage`, `dependencies` |
| E3.3 feat(ui): apercu et telechargement des documents | [#32](https://github.com/Zeusse-Neumbi/paie237/issues/32) | UI | P1 | M | E3.1, E3.2 | `compile`, `tests`, `coverage` |
| E3.4 test: contenu, nommage et chemins des documents | [#33](https://github.com/Zeusse-Neumbi/paie237/issues/33) | Docs | P1 | S | E3.1, E3.2, E3.3 | `format`, `version` |

## E4 - epic: administration, audit et securite

Issue : [#17](https://github.com/Zeusse-Neumbi/paie237/issues/17) · Milestone `v0.5.0` · Priorite `P1` · Livre

Donner aux administrateurs le controle des comptes, des parametres et du journal d'audit.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E4.1 feat(security): gestion des utilisateurs et des roles | [#34](https://github.com/Zeusse-Neumbi/paie237/issues/34) | Security | P1 | M | - | `compile`, `tests`, `coverage`, `forbidden` |
| E4.2 feat(admin): ecran des baremes et parametres | [#35](https://github.com/Zeusse-Neumbi/paie237/issues/35) | UI | P1 | M | E4.1 | `compile`, `tests`, `coverage` |
| E4.3 feat(audit): consultation et filtres du journal | [#36](https://github.com/Zeusse-Neumbi/paie237/issues/36) | Security | P1 | M | E4.1 | `tests`, `coverage`, `forbidden` |
| E4.4 feat(security): politique de mot de passe et session | [#37](https://github.com/Zeusse-Neumbi/paie237/issues/37) | Security | P1 | M | E4.1 | `tests`, `coverage`, `forbidden` |
| E4.5 test: securite, roles et audit | [#38](https://github.com/Zeusse-Neumbi/paie237/issues/38) | Docs | P1 | S | E4.1, E4.2, E4.3, E4.4 | `tests`, `coverage`, `mutation` |

Toutes les sous-issues E4.1 a E4.5 sont livrees et fermees ; l'ecran Parametres et les
modales/etats sont completes par E7.8 (#63). L'epic #17 est clos avec la v0.5.0.

## E5 - epic: release 1.0 et exploitation

Issue : [#18](https://github.com/Zeusse-Neumbi/paie237/issues/18) · Milestone `v1.0.0` · Priorite `P0`

Rendre l'application exploitable en production sur Linux, Windows et macOS.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E5.1 feat(persistence): sauvegarde et restauration SQLite | [#39](https://github.com/Zeusse-Neumbi/paie237/issues/39) | Persistence | P0 | M | - | `tests`, `coverage`, `package` |
| E5.2 chore(packaging): installateurs signes et mise a jour | [#40](https://github.com/Zeusse-Neumbi/paie237/issues/40) | Packaging | P0 | L | E5.1 | `package`, `version` |
| E5.3 test: smoke tests des paquets natifs | [#41](https://github.com/Zeusse-Neumbi/paie237/issues/41) | Build | P0 | M | E5.2 | `package` |
| E5.4 docs: manuel utilisateur, exploitation et release 1.0 | [#42](https://github.com/Zeusse-Neumbi/paie237/issues/42) | Docs | P0 | M | E5.1, E5.2, E5.3 | `format`, `version` |

E5.1 a E5.4 sont livrees et fermees. E5.4 (#42) a ete livree par la PR documentaire
[#128](https://github.com/Zeusse-Neumbi/paie237/pull/128) : manuel, exploitation, checklist
Go/No-Go, runbook de release, README, CHANGELOG et ce planning. L'epic #18 reste ouvert
jusqu'au tag `v1.0.0` et a la verification des huit assets ; la release est pilotee par
#125.

## E7 - Design system et refonte UI/UX

Epic : [#55](https://github.com/Zeusse-Neumbi/paie237/issues/55) · Milestones `v0.2.0` a `v0.5.0`

La maquette `CHARGE PAIE.pdf` est la direction visuelle. Le contrat est
[`docs/ui/`](ui/README.md). OpenDesign produit une reference HTML, pas du code
JavaFX. Les chiffres viennent du moteur ; aucune affordance factice.

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de | Gates |
|---|---|---|---|---|---|---|
| E7.1 docs(ui): contrat de design, tokens et ecrans | [#56](https://github.com/Zeusse-Neumbi/paie237/issues/56) | Docs | P0 | M | - | `format`, `version` |
| E7.2 feat(ui): fondation du design system JavaFX | [#57](https://github.com/Zeusse-Neumbi/paie237/issues/57) | UI | P0 | L | E7.1 | `compile`, `tests`, `architecture`, `format` |
| E7.3 chore(design): projet OpenDesign et prototype | [#58](https://github.com/Zeusse-Neumbi/paie237/issues/58) | UI/Docs | P1 | S | E7.1 | `format`, `version` |
| E7.4 chore(demo): fixture 42 employes, 6 mois | [#59](https://github.com/Zeusse-Neumbi/paie237/issues/59) | Persistence | P1 | M | E1.1, E1.2, E2.1 | `compile`, `tests`, `coverage` |
| E7.5 feat(ui): shell, connexion, tableau de bord | [#60](https://github.com/Zeusse-Neumbi/paie237/issues/60) | UI | P0 | L | E7.2, E7.4 | `compile`, `tests`, `coverage`, `format` |
| E7.6 test(ui): captures, fidelite, accessibilite | [#61](https://github.com/Zeusse-Neumbi/paie237/issues/61) | UI | P1 | S | E7.5 | `compile`, `tests`, `format` |
| E7.7 feat(ui): calcul, etat des paies, validation | [#62](https://github.com/Zeusse-Neumbi/paie237/issues/62) | UI | P1 | M | E7.2, E7.5, E2.3 | `compile`, `tests`, `coverage`, `format` |
| E7.8 feat(ui): parametres, modales, etats | [#63](https://github.com/Zeusse-Neumbi/paie237/issues/63) | UI | P1 | M | E7.2, E7.5, E4.2 | `compile`, `tests`, `coverage`, `format` |

Les issues UI existantes #22, #23, #28, #32 et #35 consomment ce contrat.

Le perimetre UI/UX de la v0.5.0 est livre : design system, shell, ecrans, captures
finales, fidelite et accessibilite. E7.6 (#61) et E7.8 (#63) sont livrees et fermees ;
l'epic #55 est clos.

## E6 - Gouvernance, gates et planning

Epic existante : [#2](https://github.com/Zeusse-Neumbi/paie237/issues/2) · Milestone `v0.1.0`

| Sous-issue | Issue | Zone | Priorite | Taille | Depend de |
|---|---|---|---|---|---|
| E6.1 docs: documenter le flux issue -> branche -> PR -> merge | [#43](https://github.com/Zeusse-Neumbi/paie237/issues/43) | Docs | P0 | S | - |
| E6.2 docs: documenter la matrice des gates | [#44](https://github.com/Zeusse-Neumbi/paie237/issues/44) | Docs | P0 | S | E6.3 |
| E6.3 build: scripts de gates executables | [#45](https://github.com/Zeusse-Neumbi/paie237/issues/45) | Build | P0 | M | - |
| E6.4 build: versionning SemVer, CHANGELOG et release par PR | [#46](https://github.com/Zeusse-Neumbi/paie237/issues/46) | Build | P0 | M | - |
| E6.5 chore: templates d'issues, protection de main et conventions | [#47](https://github.com/Zeusse-Neumbi/paie237/issues/47) | Build | P0 | S | - |
| E6.6 build: activer et prechauffer maven-indexer | [#48](https://github.com/Zeusse-Neumbi/paie237/issues/48) | Build | P0 | S | - |
| E6.7 docs: plan de route detaille et Project GitHub | [#49](https://github.com/Zeusse-Neumbi/paie237/issues/49) | Docs | P0 | M | E6.1, E6.2 |
| E6.8 chore: nettoyage final du depot et des branches | [#50](https://github.com/Zeusse-Neumbi/paie237/issues/50) | Build | P0 | S | E6.1, E6.2, E6.3, E6.4, E6.5, E6.6, E6.7 |

## Maintenance transverse

| Sujet | Issue | Milestone | Priorite |
|---|---|---|---|
| Audit et mise a jour controlee des dependances | [#51](https://github.com/Zeusse-Neumbi/paie237/issues/51) | v0.2.0 | P2 |

## Ordre recommande

1. E6 (gouvernance) - termine.
2. E7.1 (contrat de design), puis E7.2 et E7.4 en parallele de E1.
3. E7.5 (shell, connexion, tableau de bord), puis E7.6.
4. E1 (employes/contrats) et #22/#23.
5. E2 (saisie et periodes), #28, puis E7.7.
6. E3 (documents) et #32.
7. E4 (administration/securite), puis E7.8.
8. E5 (release 1.0) : documentation livree (#42) ; executer la release #125 et le tag
   `v1.0.0`.

## Regle de mise a jour

Toute modification de perimetre, de dependance ou de milestone met a jour ce document
et l'issue correspondante dans la meme PR.
