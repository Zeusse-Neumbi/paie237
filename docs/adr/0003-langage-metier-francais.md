# ADR-0003 — Langage metier francais

- Date : 2026-11-28
- Statut : accepte

## Contexte

Le domaine, le rapport de conception, les utilisateurs et les documents reglementaires
sont en francais (CNPS, CFC, IRPP, CAC, brut, net, bulletin). Traduire les concepts en
anglais cree des ambiguites et des faux-amis.

## Decision

- Les classes, records, methodes, packages, tests et documents metier sont en francais.
- Les termes techniques standards restent en anglais (`Repository`, `Service`, `Dto`,
  `BigDecimal`, `Optional`).
- Les identifiants Java restent sans accent ; les documents et commentaires peuvent en
  contenir.

## Consequences

- Le code se lit comme le rapport et le vocabulaire utilisateur.
- Les agents doivent conserver ce vocabulaire, pas le traduire.
- Un nouveau concept metier est ajoute au glossaire `docs/domain-paie.md`.
