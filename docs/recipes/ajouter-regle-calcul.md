# Recette — ajouter ou modifier une regle de calcul

Utiliser cette recette pour un nouveau taux, une nouvelle rubrique calculee ou une
modification du bareme.

## 1. Comprendre la regle

- Lire `docs/domain-paie.md` (chaine de calcul, arrondis, source des taux).
- Identifier l'etape concernee : brut, cotisations, IRPP/CAC, net/cout.
- Verifier si la regle est versionnee par date. Si oui, ne jamais modifier l'historique.

## 2. Modifier le moteur

| Besoin | Fichier |
|---|---|
| Nouveau gain/retenue saisi | `CalculateurBrut` + `Rubrique` / seeder |
| Nouveau taux ou plafond | `ReferentielPaie` + `JdbcReferentielRepository` + seeder |
| Nouvelle cotisation | `CalculateurCotisations` |
| IRPP / CAC | `CalculateurIRPP` + `bareme_irpp` |
| Net / cout employeur | `CalculateurNet` |
| Assemblage des lignes | `MoteurPaieStandard` |

Regles :

- Les taux viennent du `ReferentielPaie`, jamais d'une constante locale.
- Les lignes ont un `code`, un `ordre` et un `SensLigne` stables.
- Les montants passent par `ArrondiMonetaire`.

## 3. Ajouter le cas de reference

- Ajouter un test dans `MoteurPaieStandardTest` (nom `tXX_...`) ou
  `CalculateurIRPPTest`.
- Ajouter la ligne correspondante dans `src/test/resources/cas-reference.csv` si le cas
  est un bulletin complet.
- Verifier que le total des lignes egale le total du bulletin.

## 4. Mettre a jour la documentation

- `docs/domain-paie.md` : formule, taux, arrondi, cas de reference.
- `docs/adr/` : seulement si la decision structurante change.

## 5. Verifier

```bash
./mvnw verify
./mvnw -Pmutation verify   # si le calcul est critique
```

Aucun resultat de reference existant ne doit changer sans specification explicite.
