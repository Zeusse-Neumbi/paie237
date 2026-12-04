# ADR-0002 — Argent en BigDecimal et entiers FCFA

- Date : 2026-11-28
- Statut : accepte

## Contexte

La paie manipule des taux decimaux, des plafonds et des arrondis reglementaires. Un
`double` introduit des erreurs binaires invisibles et des bulletins faux au franc pres.

## Decision

- En Java, tous les montants sont des `BigDecimal`.
- Les calculs intermediaires conservent quatre decimales.
- Les montants presentes sont arrondis au franc avec `RoundingMode.HALF_UP`.
- En base SQLite, les montants sont des entiers FCFA (`INTEGER`).
- Aucun calculateur n'utilise `double` ou `float`.

`ArrondiMonetaire` est le point unique d'arrondi.

## Consequences

- Les totaux sont exacts et reproductibles.
- Les tests comparent avec `isEqualByComparingTo`, pas `equals`.
- Une conversion vers `double` dans l'UI ou un calcul est interdite.
- Amendement ADR-0005 : la serialisation XLSX convertit un entier FCFA deja arrondi en
  `double` exact (valeur absolue inferieure a 2^53) au seul point d'ecriture de la cellule
  numerique ; aucun calcul de paie ne passe par `double`.
- Les colonnes monetaires doivent rester des entiers.
