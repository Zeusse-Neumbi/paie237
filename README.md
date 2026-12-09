# PAIE 237

Application desktop de gestion de la paie camerounaise, ecrite en Java 21 avec JavaFX.
Ce depot livre l'application **1.0** issue du projet concu dans le rapport
`Rapport_Conception_PAIE_237.pdf` (groupe 888, cours Ingenierie et Conception Logicielle) :
paie, employes et contrats, documents, parametres, sauvegarde/restauration, comptes et
audit cote services, installateurs natifs et documentation d'exploitation.

> Les documents de conception (rapport LaTeX, PDF et diagrammes PlantUML) restent dans le
> dossier parent `Projet ICL/`. Ce depot ne contient que le code de l'application.

## Démo

[![Démonstration silencieuse de PAIE 237](docs/media/paie237-demo.gif)](docs/media/paie237-demo.mp4)

Démo silencieuse de 89 s : connexion, tableau de bord, employés et contrats, saisie,
calcul, bulletins, état des paies, paramètres et maintenance. Captures réelles de
l'application 1.0, données de démonstration uniquement.

- [Vidéo MP4 1920x1080, 30 fps, sans audio](docs/media/paie237-demo.mp4)
- [Affiche 1920x1080](docs/media/paie237-demo-poster.png)
- [Storyboard, provenance et vérification](docs/media/README.md)

## Etat de l'application

| Element | Etat |
|---|---|
| Build Maven, Java 21, JavaFX 21 | Disponible |
| Architecture en couches et arborescence de packages | Disponible |
| Modele du domaine (employe, contrat, periode, bulletin, rubriques) | Disponible |
| Moteur de calcul (brut, CNPS, CFC, FNE, IRPP, CAC, net, cout employeur) | Implemente et teste |
| Schema SQLite versionne et migrations | Disponible (`PRAGMA user_version`) |
| Adaptateurs de persistance JDBC/SQLite | Disponibles pour le noyau |
| Authentification BCrypt, politique de mot de passe, expiration et verrouillage | Disponible |
| Ecran de connexion et tableau de bord JavaFX | Disponibles |
| Journal d'audit | Disponible cote persistance et services ; journal `BASE_DONNEES` en lecture seule dans Maintenance (ADMIN) |
| Garde-fous stricts (Error Prone, NullAway, ArchUnit, Spotless, JaCoCo, PIT) | Disponibles |
| Packaging natif jpackage (Linux, Windows, macOS) | Disponible via `-Pdist` et la CI |
| Generation PDF et export Excel | PDF (PDFBox) et etat des paies XLSX (Apache POI) disponibles |
| Ecrans Employes, dossier et contrats | Disponibles (#22, #23) |
| Saisie, calcul, etat des paies et documents | Disponibles (#28, #62, #32 ; commentaires #91) |
| Parametres et maintenance | Disponibles (#35, #63, #86) : versions datees, modales, cinq etats transverses, sauvegarde/restauration |
| Ecran de gestion des comptes et d'audit | Non livre ; services #34/#36 disponibles, aucun ecran dedie |
| Manuel utilisateur et runbook d'exploitation | Disponibles (`docs/manuel-utilisateur.md`, `docs/exploitation.md`) |
| Release 1.0.0 | Publiée v1.0.0 le 08/12/2026 ; installateurs non signés |

**La 1.0 livre** l'application de paie complete sur poste : employes et contrats, saisie,
calcul, validation, etat des paies, bulletins PDF et exports Excel, Parametres versionnes,
sauvegarde/restauration, comptes et audit cote services, installateurs DEB/MSI/DMG non
signes et documentation d'usage, d'exploitation et de release.

**Reste hors perimetre 1.0** : ecrans dedies Utilisateurs et Audit, mise a jour
automatique et ecran « A propos », signature des installateurs (ADR 0006), depot APT,
multi-poste et reprise automatique. Le packaging Windows/macOS est valide en CI
uniquement ; aucune installation sur VM propre n'est revendiquee.

Le premier increment utilise un adaptateur **JDBC/SQLite** derriere les interfaces de
repository. La conception prevoit Hibernate ORM 6 : l'adaptateur JPA pourra remplacer
l'adaptateur JDBC sans modifier le domaine, les services ni l'interface.

## Prerequis

- JDK 21 (`java -version`).
- Aucun Maven a installer : le wrapper `./mvnw` (ou `mvnw.cmd`) telecharge la version
  epinglee 3.9.16.

Aucune installation de serveur de base de donnees n'est necessaire : SQLite est embarque.

## Demarrage rapide

```bash
cd paie237
./mvnw javafx:run
```

Sur Windows, remplacer `./mvnw` par `mvnw.cmd`.

Au premier demarrage, l'application :

1. cree la base dans `~/.paie237/paie.db` (ou dans `PAIE237_DB`) ;
2. applique `db/schema.sql` si le schema est absent ;
3. insere le referentiel de paie et les rubriques ;
4. ne cree **aucun compte** sans mot de passe initial explicite ;
5. insere la fixture de demonstration **uniquement si `PAIE237_DEMO=true`** :
   42 employes, 42 contrats actifs, six periodes de juin a novembre 2026 et
   234 bulletins calcules par le moteur.

Pour lancer la demonstration :

```bash
PAIE237_DEMO=true ./mvnw javafx:run
```

Sans ce flag, la base reste sans employe : un environnement de production n'est
jamais alimente en donnees fictives par defaut.

La fixture n'ouvre aucune periode en brouillon : novembre 2026 est `CALCULEE` et la
saisie des elements y est en lecture seule. Pour saisir des elements en mode demo,
creer la periode du mois courant (par exemple decembre 2026) : elle nait en `BROUILLON`
via `PeriodePaieService.courante(session)` au premier besoin, puis l'ecran « Elements de
paie » l'accepte. La creation manuelle d'une periode n'est pas exposee dans cette
version.

### Comptes initiaux

Aucun identifiant ni mot de passe par defaut n'est embarque. Pour provisionner les
comptes au premier demarrage, fournir des mots de passe conformes a la politique :

```bash
PAIE237_ADMIN_PASSWORD='UnMotDePasse!2026' \
PAIE237_COMPTABLE_PASSWORD='UnAutreMotDePasse!2026' \
./mvnw javafx:run
```

| Profil | Login | Condition de creation |
|---|---|---|
| Administrateur | `admin` | `PAIE237_ADMIN_PASSWORD` non vide au premier demarrage |
| Comptable | `comptable` | `PAIE237_COMPTABLE_PASSWORD` non vide au premier demarrage |

Les comptes ne sont crees que s'ils n'existent pas. Retirer les variables apres le
bootstrap et changer les mots de passe avant toute utilisation reelle. Une base
existante qui contient encore les anciens mots de passe de demonstration `Admin@237` ou
`Comptable@237` est migree au demarrage : le compte est reinitialise si la variable
correspondante est fournie, sinon il est desactive et l'operation est auditee. Si cette
migration desactive tous les administrateurs, definir `PAIE237_ADMIN_PASSWORD` puis
redemarrer pour reactiver et reinitialiser le compte `admin` avant toute utilisation. La
politique exige au moins 12 points de code, une majuscule, une minuscule, un chiffre et
un caractere special, dans la limite de 72 octets UTF-8. Un mot de passe trop faible fait
echouer le demarrage avec `MotDePasseInvalideException`. Les mots de passe sont stockes
haches avec BCrypt (cout 12), jamais en clair.

### Variables d'environnement

| Variable | Effet |
|---|---|
| `PAIE237_HOME` | Dossier de donnees (defaut : `~/.paie237`) |
| `PAIE237_DB` | Chemin complet du fichier SQLite (prioritaire) |
| `PAIE237_DEMO=true` | Active la fixture de demonstration (desactivee par defaut) |
| `PAIE237_SMOKE=true` | Mode smoke non interactif du lanceur (equivalent a `--smoke-test`) |
| `PAIE237_ADMIN_PASSWORD` | Mot de passe initial du compte `admin` ; aucune valeur par defaut |
| `PAIE237_COMPTABLE_PASSWORD` | Mot de passe initial du compte `comptable` ; aucune valeur par defaut |

## Documentation utilisateur et exploitation

| Document | Public | Contenu |
|---|---|---|
| [`docs/manuel-utilisateur.md`](docs/manuel-utilisateur.md) | Utilisateurs | Installation DEB/MSI/DMG, bootstrap, connexion, employes, contrats, paie, documents, sauvegarde, depannage. |
| [`docs/exploitation.md`](docs/exploitation.md) | Exploitants | Emplacements, sauvegarde/restauration, mise a jour, journaux, verrou, smoke, signature, surveillance. |
| [`docs/release-1.0.md`](docs/release-1.0.md) | Mainteneurs | Checklist de release, procedure de tag, verification des artefacts, limites et rollback. |

Le manuel decrit les ecrans livres, dont Parametres avec ses modales et ses cinq etats
transverses (#63), et signale l'absence d'ecran dedie de comptes/audit ainsi que les
limites residuelles : les services existent, mais une fonction sans ecran n'est pas
presentee comme disponible.

## Commandes

```bash
./scripts/gates.sh list           # matrice des gates
./scripts/gates.sh fast           # compile, format, tests, architecture, coverage
./scripts/gates.sh all            # tous les gates + mutation + package
./mvnw verify                     # build strict complet
./mvnw test                       # tests rapides
./mvnw test -Dtest=MoteurPaieStandardTest   # un seul test
./mvnw spotless:apply             # formater le code
./mvnw javafx:run                 # lancer l'application
./scripts/gates.sh package        # installateur + image applicative de l'OS
./scripts/gates.sh smoke          # demarrage du paquet, base temporaire, schema
./scripts/gates.sh mutation       # mutation testing PIT du moteur
```

Chaque gate affiche son perimetre, sa commande et un verdict `PASS`/`FAIL`.
La compilation active Error Prone et NullAway : les bugs courants et les erreurs de
nullabilite sont refuses au build. Le formatage est verifie par Spotless
(Palantir Java Format, 120 colonnes).

## Gouvernance

- **Issue-first** : tout travail part d'une issue GitHub.
- **PR-only** : `main` est protege ; aucune poussee directe, merge en squash via PR.
- **Gates executables** : [`docs/gates.md`](docs/gates.md) et `./scripts/gates.sh`.
- **Flux complet** : [`docs/pr-flow.md`](docs/pr-flow.md).
- **Versionning** : [`docs/versioning.md`](docs/versioning.md) et [`CHANGELOG.md`](CHANGELOG.md).
- **Plan de route** : [`docs/planning.md`](docs/planning.md).
- **Project** : https://github.com/users/Zeusse-Neumbi/projects/6
- **Issues** : https://github.com/Zeusse-Neumbi/paie237/issues

Les formulaires d'issues sont dans `.github/ISSUE_TEMPLATE/` (epic, feature, bug, task,
release). La PR doit contenir `Closes #<issue>` et les verdicts des gates.

## Packaging natif

`./mvnw -Pdist package` produit, sur le systeme courant, un installateur et une image
applicative autonome (runtime Java inclus) dans `target/dist/` :

| Systeme | Installateur | Image applicative |
|---|---|---|
| Linux | `paie237_<version>_amd64.deb` | `target/dist/app-image/PAIE237/` |
| Windows | `PAIE237-<version>.msi` (WiX 3 requis) | `target/dist/app-image/PAIE237/` |
| macOS | `PAIE237-<version>.dmg` | `target/dist/app-image/PAIE237.app` |

Le type d'installateur est choisi automatiquement par un profil Maven active selon
l'OS. L'application peut ensuite etre lancee sans Java installe.

Le lanceur accepte `--smoke-test` (ou `PAIE237_SMOKE=true`) : il initialise une base
temporaire designee par `PAIE237_DB`, verifie `user_version`, les tables du noyau et
`PRAGMA integrity_check`, puis quitte sans JavaFX. Sous Linux :

```bash
./scripts/gates.sh package
./scripts/smoke-package.sh --skip-build
```

Commandes Windows/macOS et limites : [`docs/smoke-packages.md`](docs/smoke-packages.md).

Les artefacts sont **non signes par defaut**. Les hooks de signature Windows
(`signtool`) et macOS (`codesign`, `notarytool`) sont documentes dans
[`docs/versioning.md`](docs/versioning.md) et ne s'activent qu'avec les variables et
secrets de depot. La CI publie DEB, MSI, DMG, images applicatives, `SHA256SUMS` et le
manifeste `mise-a-jour.properties` sur chaque tag `v*` ; la procedure complete est dans
[`docs/release-runbook.md`](docs/release-runbook.md).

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
|   |-- document/                 ports de generation PDF/Excel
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

Le schema SQLite est versionne par `PRAGMA user_version` ; les migrations vivent dans
`src/main/resources/db/migration/` et sont listees dans `index.txt`.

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

- Montants metier : `BigDecimal`, jamais `double` ni `float` (seule exception : la
  serialisation XLSX exacte documentee dans l'ADR-0005).
- Base SQLite : montants en entiers FCFA, dates ISO 8601 (`AAAA-MM-JJ`), booleens 0/1.
- Codes, classes et packages en francais, conformement au rapport et au domaine.
- Un test par regle de calcul critique ; les tests n'ont besoin ni de JavaFX ni de la base.

## Integration continue

GitHub Actions execute `./scripts/gates.sh ci` sur Linux a chaque pull request vers
`main`, et les tests sur Windows et macOS au push sur `main`. Un workflow hebdomadaire
execute PIT sur le moteur de paie. Un workflow de release verifie le tag, construit les
installateurs DEB/MSI/DMG, les images applicatives, les checksums et le manifeste de
mise a jour, puis publie la GitHub Release.

## Developpement assiste par IA

- [`AGENTS.md`](AGENTS.md) : flux obligatoire, commandes, invariants, planning.
- [`docs/index.md`](docs/index.md) : architecture, glossaire paie, recettes, ADR.
- [`docs/planning.md`](docs/planning.md) : roadmap, epics, sous-issues et protocole.
- [`docs/gates.md`](docs/gates.md) : perimetre et commande de chaque gate.
- [`docs/domain-paie.md`](docs/domain-paie.md) : glossaire, formules, arrondis et cas de
  reference.
- Skills installes : `java-development`, `java-junit`, `java-docs`, `java-diagnostics`,
  `maven-dependency-audit`, `java-code-review`, `test-quality`.
- MCP configures : `context7`, `javadocs`, `maven-indexer` (voir `opencode.json`).
  `maven-indexer` utilise Node 22 LTS via `scripts/mcp/maven-indexer.sh`.

## Milestones

Le plan detaille et les issues sont dans [`docs/planning.md`](docs/planning.md) et le
[Project GitHub](https://github.com/users/Zeusse-Neumbi/projects/6).

| Milestone | Contenu |
|---|---|
| v0.2.0 | CRUD employes et contrats ([#14](https://github.com/Zeusse-Neumbi/paie237/issues/14)). |
| v0.3.0 | Saisie de paie et cycle des periodes ([#15](https://github.com/Zeusse-Neumbi/paie237/issues/15)). |
| v0.4.0 | Bulletins PDF et exports Excel ([#16](https://github.com/Zeusse-Neumbi/paie237/issues/16)). |
| v0.5.0 | Administration, audit et securite — livre (#17) : Parametres, modales, etats et captures (#63, #61). |
| v1.0.0 | Release de production — publiée v1.0.0 le 08/12/2026 : tag, installateurs et vérifications. |
