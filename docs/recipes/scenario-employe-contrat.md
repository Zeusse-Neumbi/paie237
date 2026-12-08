# Recette — scenario employe et contrat de bout en bout

Cette recette decrit le parcours couvert par
`src/test/java/cm/paie237/scenario/EmployeContratScenarioTest.java`. Elle prouve que
l'ecran Employes, les services applicatifs, SQLite, le moteur de paie et l'audit
fonctionnent ensemble sur une base neuve, sans jeu de demonstration.

## 1. Perimetre

- Creation d'un employe et de son contrat CDI.
- Modification de la fiche administrative sans toucher au contrat.
- Changement de contrat avec cloture de l'ancien et conservation de l'historique.
- Calcul de deux periodes brouillon encadrant le changement de contrat.
- Archivage refuse au profil `COMPTABLE`, puis realise par un `ADMIN`.
- Verification de l'audit : une entree par mutation, aucun doublon, aucun secret.

Le test n'ecrit aucune donnee de production : il utilise `@TempDir` et
`AppConfig.creer(base, false, motDePasseAdmin, motDePasseComptable)`. Le second
parametre `false` desactive la fixture de demonstration ; les mots de passe explicites
sont requis pour creer les deux comptes de test.

## 2. Donnees du scenario

| Element | Valeur |
|---|---|
| Matricule initial / modifie | `MAT-SC-001` / `MAT-SC-002` |
| Embauche et debut du contrat CDI | 05/01/2026 |
| Salaire initial | 300 000 FCFA |
| Changement de contrat | 01/02/2026, salaire 400 000 FCFA |
| Ancien contrat cloture | 31/01/2026 |
| Periodes brouillon | janvier 2026 et fevrier 2026 |
| Acteurs | `admin` (ADMIN) et `comptable` (COMPTABLE) |

Le calcul de janvier retrouve l'ancien contrat, pourtant cloture, car il est en vigueur
a la date de fin de la periode. Le calcul de fevrier utilise le nouveau contrat.

## 3. Valeurs de reference figees

Le bulletin de janvier 2026 doit rester exactement le cas T7 :

```text
brut                  300 000
net a payer           267 269
cout employeur        346 350
```

Le test calcule la periode, puis relit les bulletins en base pour verifier que les
valeurs sont figees. Le calcul de fevrier doit utiliser 400 000 FCFA et ne doit pas
reprendre les valeurs de janvier. Les cas T7 et T8 de `MoteurPaieStandardTest` ne sont
pas modifies par cette recette.

## 4. Piste d'audit attendue

| Etape | Action | Entite | Acteur | Assertion cle |
|---|---|---|---|---|
| Connexion admin | `CONNEXION` | `UTILISATEUR` | admin | une entree |
| Connexion comptable | `CONNEXION` | `UTILISATEUR` | comptable | une entree |
| Creation | `CREATION_EMPLOYE` | `EMPLOYE` | admin | `valeurApres = MAT-SC-001`, description avec le nom |
| Modification | `MODIFICATION_EMPLOYE` | `EMPLOYE` | admin | avant/apres avec matricule et nom |
| Changement de contrat | `CHANGEMENT_CONTRAT` | `CONTRAT` | admin | avant `300000`, apres `400000`, dates |
| Calcul janvier | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | admin | `BROUILLON -> CALCULEE` |
| Calcul fevrier | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | admin | `BROUILLON -> CALCULEE` |
| Archivage refuse | `SESSION_REFUSEE` | `UTILISATEUR` | comptable | role insuffisant, aucune archive |
| Archivage | `ARCHIVAGE_EMPLOYE` | `EMPLOYE` | admin | `ACTIF -> SORTI` |

Le test verifie ensuite que l'ensemble du journal ne contient aucun doublon
`action + entite + entiteId`, que chaque mutation du scenario apparait exactement une
fois, et que les champs libres ne contiennent ni mot de passe ni hash BCrypt.

Apres archivage :

- `lister`, `listerActifs` et `rechercher` excluent la fiche ;
- `trouver` renvoie le dossier avec `archive = true` et `statut = SORTI` ;
- une seconde tentative d'archivage serait refusee par le service.

## 5. Commandes

```bash
# Scenario seul
./mvnw test -Dtest=EmployeContratScenarioTest

# Gates de l'issue
./scripts/gates.sh format
./scripts/gates.sh version

# Verification complete exigeante par l'acceptation
./scripts/gates.sh compile
./scripts/gates.sh tests
./scripts/gates.sh coverage
```

## 6. Regles a conserver

- Tester via les services applicatifs, jamais via les repositories JDBC pour les
  mutations du parcours.
- Ne pas activer la demo dans ce test : la base doit etre vide au depart.
- Ne jamais journaliser un mot de passe, un hash ou un secret.
- Ne pas modifier les valeurs de reference T7/T8 pour faire passer le scenario.
- Un echec de calcul de janvier indique d'abord un probleme de contrat en vigueur a la
  date, pas un probleme de bareme.

## 7. Suite du parcours

La recette [`scenario-paie-mensuelle.md`](scenario-paie-mensuelle.md) poursuit le
parcours avec trois employes, des elements variables, la validation administrateur, la
cloture, les documents PDF/Excel et l'audit complet de la paie mensuelle.
