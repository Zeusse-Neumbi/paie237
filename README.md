# PAIE 237

Application desktop de gestion de la paie camerounaise, ecrite en Java 21 avec JavaFX.
Ce depot est le **squelette d'implementation** du projet concu dans le rapport
`Rapport_Conception_PAIE_237.pdf` (groupe 888, cours Ingenierie et Conception Logicielle).

> Les documents de conception (rapport LaTeX, PDF et diagrammes PlantUML) restent dans le
> dossier parent `Projet ICL/`. Ce depot ne contient que le code de l'application.

## Etat du squelette

| Element | Etat |
|---|---|
| Build Maven, Java 21, JavaFX 21 | Disponible |
| Architecture en couches et arborescence de packages | Disponible |
| Modele du domaine (employe, contrat, periode, bulletin, rubriques) | Disponible |
| Moteur de calcul (brut, CNPS, CFC, FNE, IRPP, CAC, net, cout employeur) | Implemente et teste |
| Schema SQLite versionne | Disponible (`src/main/resources/db/schema.sql`) |
| Adaptateurs de persistance JDBC/SQLite | Disponibles pour le noyau |
| Authentification BCrypt et verrouillage apres 5 echecs | Disponible |
| Ecran de connexion et tableau de bord JavaFX | Disponibles |
| Journal d'audit | Disponible cote persistance et services |
| Generation PDF et export Excel | Increment suivant (OpenPDF, Apache POI) |
| CRUD complet de l'interface | Increment suivant |

Le premier increment utilise un adaptateur **JDBC/SQLite** derriere les interfaces de
repository. La conception prevoit Hibernate ORM 6 : l'adaptateur JPA pourra remplacer
l'adaptateur JDBC sans modifier le domaine, les services ni l'interface.

## Prerequis

- JDK 21 (`java -version`)
- Maven 3.8+

Aucune installation de serveur de base de donnees n'est necessaire : SQLite est embarque.

## Demarrage rapide

```bash
cd paie237
mvn javafx:run
```

Au premier demarrage, l'application :

1. cree la base dans `~/.paie237/paie.db` (ou dans `PAIE237_DB`) ;
2. applique `db/schema.sql` si le schema est absent ;
3. insere le referentiel de paie, les rubriques et deux comptes ;
4. insere un jeu de demonstration (trois employes, contrats et periode courante).

### Comptes de demonstration

| Profil | Login | Mot de passe |
|---|---|---|
| Administrateur | `admin` | `Admin@237` |
| Comptable | `comptable` | `Comptable@237` |

Ces comptes sont crees uniquement s'ils n'existent pas. **Changez les mots de passe avant
toute utilisation reelle.** Les mots de passe sont stockes haches avec BCrypt (cout 12),
jamais en clair.

### Variables d'environnement

| Variable | Effet |
|---|---|
| `PAIE237_HOME` | Dossier de donnees (defaut : `~/.paie237`) |
| `PAIE237_DB` | Chemin complet du fichier SQLite (prioritaire) |
| `PAIE237_DEMO=false` | Desactive le jeu de demonstration |
| `PAIE237_ADMIN_PASSWORD` | Mot de passe initial du compte `admin` (sinon `Admin@237`) |
| `PAIE237_COMPTABLE_PASSWORD` | Mot de passe initial du compte `comptable` (sinon `Comptable@237`) |

## Commandes

```bash
mvn test                 # tests unitaires et d'integration
mvn verify               # tests + rapport JaCoCo dans target/site/jacoco/
mvn javafx:run           # lancer l'application
mvn -q clean package     # construire le jar
```

## Structure

```text
src/main/java/cm/paie237
|-- Launcher.java                 point d'entree executable
|-- Paie237Application.java       application JavaFX
|-- config/                       composition root et chemins
|-- domain/
|   |-- model/                    entites et objets-valeurs metier
|   |-- calculation/              moteur de paie isole et testable
|   |-- repository/               ports de persistance
|   |-- security/                 port de hachage et session
|   `-- exception/                exceptions metier
|-- application/
|   |-- service/                  cas d'usage applicatifs
|   `-- dto/                      objets de transport vers l'interface
|-- infrastructure/
|   |-- persistence/jdbc/         adaptateurs SQLite
|   |-- security/                 implementation BCrypt
|   |-- document/                 emplacement des generateurs PDF/Excel
|   `-- audit/                    emplacement du journal d'audit
`-- ui/
    |-- controller/               controleurs JavaFX
    |-- view/                     fichiers FXML et CSS
    `-- component/                composants reutilisables
```

La regle de dependance est detaillee dans [`docs/architecture.md`](docs/architecture.md).

## Regles de calcul implementees

Le moteur suit la chaine du rapport de conception :

```text
Brut              = gains - absences non payees
Base CNPS         = min(brut soumis CNPS, 750 000 FCFA)
CNPS salarie      = 4,20 % de la base CNPS
CFC salarie       = 1,00 % du brut arrondi au millier inferieur
Base IRPP annuelle= brut imposable x 12 x 0,70 - CNPS salarie x 12 - 500 000
IRPP              = bareme progressif (10 / 15 / 25 / 35 %)
CAC               = 10 % de l'IRPP
Net               = brut - CNPS - CFC - IRPP - CAC - autres retenues - avances
Cout employeur    = brut + CNPS patronal + CFC patronal + FNE + AT + PF
```

Les montants sont manipules en `BigDecimal`, arrondis au franc avec `HALF_UP`, et les
lignes du bulletin sont figees avec leur base, leur taux et leur montant.

Cas de reference verifies par les tests : brut de 300 000 FCFA -> net 267 269 FCFA et cout
employeur 346 350 FCFA (voir `MoteurPaieStandardTest`).

## Conventions

- Montants metier : `BigDecimal`, jamais `double` ni `float`.
- Base SQLite : montants en entiers FCFA, dates ISO 8601 (`AAAA-MM-JJ`), booleens 0/1.
- Codes, classes et packages en francais, conformement au rapport et au domaine.
- Un test par regle de calcul critique ; les tests n'ont besoin ni de JavaFX ni de la base.

## Integration continue

GitHub Actions execute `mvn verify` sur chaque push et pull request vers `main`, puis publie
le rapport JaCoCo.

## Prochains increments

1. Remplacer l'adaptateur JDBC par Hibernate ORM 6 (entites JPA + mappers) tout en gardant
   les ports `domain/repository`.
2. CRUD complet des employes et contrats dans l'interface.
3. Saisie des elements de paie et cycle de vie complet d'une periode (validation, cloture).
4. Generation des bulletins PDF avec OpenPDF et export de l'etat des paies avec Apache POI.
5. Ecran d'administration des barèmes, des utilisateurs et consultation du journal d'audit.
6. Packaging natif avec `jpackage` et sauvegardes `VACUUM INTO`.
