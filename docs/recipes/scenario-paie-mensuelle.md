# Recette — executer la paie mensuelle de bout en bout

Cette recette decrit le parcours couvert par
`src/test/java/cm/paie237/scenario/PaieScenarioTest.java`. Elle prouve que la
preparation d'une periode, la saisie des elements, le calcul, la validation, la cloture,
les documents et l'audit fonctionnent ensemble sur une base SQLite neuve, sans jeu de
demonstration et avec des comptes explicites.

## 1. Perimetre

- Creation de trois employes et de leurs contrats CDI.
- Controle d'une periode brouillon vide : blocage `AUCUN_EMPLOYE_ACTIF`.
- Saisie de deux primes multiples, d'une absence de deux jours et d'une avance.
- Controle avant calcul : aucun blocage, un avertissement CNPS manquant.
- Calcul fige par le profil `COMPTABLE`, avec les valeurs T7 et T8 inchangees.
- Refus de validation au profil `COMPTABLE`, puis validation et cloture par un `ADMIN`.
- Lecture seule apres validation : saisie, recalcul et seconde validation refuses.
- Generation du PDF d'un bulletin et de l'export Excel de l'etat des paies.
- Audit complet : une entree par operation, aucun doublon, aucun secret.

Le test utilise `@TempDir` et
`AppConfig.creer(base, false, motDePasseAdmin, motDePasseComptable)` : la demo est
desactivee et les deux comptes sont crees avec des mots de passe explicites.

## 2. Donnees du scenario

| Employe | Matricule | Salaire de base | CNPS | Contrat |
|---|---|---:|---|---|
| NGONO Alice | `MAT-PS-001` | 300 000 FCFA | `CNPS-PS-001` | CDI depuis le 15/01/2025 |
| MBALLA Paul | `MAT-PS-002` | 300 000 FCFA | absent | CDI depuis le 15/01/2025 |
| ETOUNDI Claire | `MAT-PS-003` | 900 000 FCFA | `CNPS-PS-003` | CDI depuis le 15/01/2025 |

Periode : **novembre 2026**, du 01/11/2026 au 30/11/2026, creee en `BROUILLON`.

| Element | Employe | Valeur |
|---|---|---:|
| `PRIME` ligne 1 | `MAT-PS-001` | 20 000 FCFA |
| `PRIME` ligne 2 | `MAT-PS-001` | 30 000 FCFA |
| `ABSENCE` | `MAT-PS-001` | 2 jours |
| `AVANCE` | `MAT-PS-001` | 30 000 FCFA |

Les deux lignes `PRIME` prouvent qu'une rubrique `multiple = true` peut etre repetee ;
le service leur attribue les numeros de ligne 1 et 2.

## 3. Controles attendus

Avant la creation des employes, `ControlePaieService.controler` retourne :

- `calculable = false` ;
- un blocage `AUCUN_EMPLOYE_ACTIF` ;
- un referentiel disponible.

Apres la creation des trois contrats, le controle retourne :

- 3 employes actifs et 3 eligibles ;
- aucun blocage ;
- un seul avertissement `CNPS_MANQUANT` pour `MAT-PS-002`.

Apres la saisie, le controle compte 4 elements sur 1 employe et reste calculable.
L'avertissement CNPS ne bloque ni le calcul ni la validation.

## 4. Bulletins attendus

| Employe | Brut | CNPS | CFC | IRPP | CAC | Autres retenues | Net | Cout employeur |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `MAT-PS-001` | 320 000 | 13 440 | 3 200 | 17 001 | 1 700 | 30 000 | 254 659 | 369 440 |
| `MAT-PS-002` | 300 000 | 12 600 | 3 000 | 15 573 | 1 558 | 0 | 267 269 | 346 350 |
| `MAT-PS-003` | 900 000 | 31 500 | 9 000 | 119 892 | 11 989 | 0 | 727 619 | 1 022 250 |

`MAT-PS-002` est exactement le cas T7 ; `MAT-PS-003` reprend le plafond CNPS et le cout
du cas T8. Ces deux cas de reference ne sont pas modifies par la recette.

Pour `MAT-PS-001`, le brut vaut `300 000 + 50 000 - 30 000 = 320 000` ; l'avance de
30 000 FCFA est deduite apres le net avant avances. Le bulletin reste fige en base et sa
relecture renvoie les memes montants.

Totaux de la periode :

```text
effectif              3
brut                  1 520 000
retenues                270 453
net                   1 249 547
cout employeur        1 738 040
```

## 5. Validation, cloture et lecture seule

1. Le `COMPTABLE` calcule la periode : `BROUILLON -> CALCULEE`.
2. Le `COMPTABLE` tente de valider : `AccesRefuseException`, aucun changement de statut.
3. L'`ADMIN` prepare le recu : 3 bulletins, brut 1 520 000, retenues 270 453, net
   1 249 547, cout 1 738 040, paiement le 30/11/2026, cutoff le 25/11/2026, aucune
   variance non revue.
4. L'`ADMIN` valide : `CALCULEE -> VALIDEE`, `validePar = Administrateur PAIE 237`.
5. La periode est en lecture seule : saisie, recalcul et seconde validation refuses.
6. L'`ADMIN` cloture : `VALIDEE -> CLOTUREE`, statut terminal.

## 6. Documents

Le PDF du bulletin `MAT-PS-002` est genere depuis le bulletin fige. Le test verifie
l'entete `%PDF-`, le numero de bulletin, le matricule, le nom, l'employeur
`PAIE 237 SARL` et le libelle `NET À PAYER`.

L'export Excel contient la feuille `État des paies`. La ligne de totaux doit afficher
`Effectif : 3`, un brut de 1 520 000, un net de 1 249 547 et un cout employeur de
1 738 040 FCFA. Les deux generations sont journalisees.

## 7. Piste d'audit attendue

| Etape | Action | Entite | Occurrences | Acteur |
|---|---|---|---:|---|
| Connexions | `CONNEXION` | `UTILISATEUR` | 2 | admin, comptable |
| Creation des employes | `CREATION_EMPLOYE` | `EMPLOYE` | 3 | admin |
| Saisie des elements | `CREATION_ELEMENT_PAIE` | `ELEMENT_PAIE` | 4 | comptable |
| Calcul | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | 1 | comptable |
| Validation refusee | `SESSION_REFUSEE` | `UTILISATEUR` | 1 | comptable |
| Validation | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | 1 | admin |
| Cloture | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | 1 | admin |
| PDF | `GENERATION_BULLETIN_PDF` | `BULLETIN` | 1 | comptable |
| Excel | `EXPORT_ETAT_PAIE_EXCEL` | `PERIODE_PAIE` | 1 | comptable |

Le journal contient exactement 15 entrees pour ce parcours. Le test verifie que le tuple
`action + entite + entiteId + valeurAvant + valeurApres` ne contient aucun doublon,
puis que les champs libres ne contiennent ni mot de passe ni hash BCrypt.

## 8. Commandes

```bash
# Scenario seul
./mvnw test -Dtest=PaieScenarioTest

# Gates de l'issue
./scripts/gates.sh format
./scripts/gates.sh version

# Verification complete de l'acceptation
./scripts/gates.sh compile
./scripts/gates.sh tests
./scripts/gates.sh coverage
```

## 9. Regles a conserver

- Passer par les services applicatifs pour les mutations du parcours.
- Ne pas activer la demo : la base doit etre vide au depart.
- Ne jamais journaliser un mot de passe, un hash ou un secret.
- Ne pas modifier les valeurs de reference T7 ou T8 pour faire passer le scenario.
- Un ecart sur `MAT-PS-002` indique d'abord un probleme de contrat en vigueur ou de
  referentiel, pas une tolerance a ajouter dans le test.
