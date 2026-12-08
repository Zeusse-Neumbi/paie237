# Architecture

## Regle de dependance

```text
ui  ->  application  ->  domain
                         ^
infrastructure  ---------+
```

- `domain` ne depend d'aucune technologie (ni JavaFX, ni SQLite, ni bibliotheque de documents).
- `application` orchestre les cas d'usage et depend uniquement des ports du domaine.
- `infrastructure` implemente les ports (SQLite, BCrypt, audit) et peut dependre du domaine.
- `ui` depend des services applicatifs et des DTO, jamais des entites de persistance.
- `config` est la racine de composition : elle assemble les implementations concretes.

## Packages

| Package | Role |
|---|---|
| `cm.paie237.domain.model` | Entites et objets-valeurs metier (employe, contrat, periode, bulletin, rubriques). |
| `cm.paie237.domain.calculation` | Moteur de paie pur : brut, cotisations, IRPP/CAC, net, cout employeur. |
| `cm.paie237.domain.repository` | Ports de persistance, independants du SGBD. |
| `cm.paie237.domain.document` | Port de generation de documents, sans dependance PDF ou tableur. |
| `cm.paie237.domain.security` | Port de hachage de mot de passe et objet `Session`. |
| `cm.paie237.domain.miseajour` | Version SemVer, publication et port du canal de mise a jour. |
| `cm.paie237.application.service` | Cas d'usage : authentification, employes, periodes, calcul, audit. |
| `cm.paie237.application.dto` | Objets de transport vers JavaFX. |
| `cm.paie237.infrastructure.persistence.jdbc` | Adaptateur SQLite et schema versionne. |
| `cm.paie237.infrastructure.security` | Hachage BCrypt. |
| `cm.paie237.infrastructure.audit` | Journal d'audit (via le port de repository). |
| `cm.paie237.infrastructure.document` | Adaptateurs de documents : PDFBox pour les bulletins PDF, Apache POI pour les exports Excel. |
| `cm.paie237.infrastructure.miseajour` | Lecture HTTP du manifeste de mise a jour publie avec les releases. |
| `cm.paie237.ui.controller` | Controleurs FXML. |
| `cm.paie237.ui.view` | FXML et CSS. |
| `cm.paie237.ui.component` | Composants reutilisables. |
| `cm.paie237.config` | Composition root, chemins, initialisation de la base. |

## Moteur de calcul

Le moteur est un service pur : il recoit un `ContextePaie` et retourne un `BulletinCalcule`.
Il ne lit ni n'ecrit dans la base et ne depend d'aucune bibliotheque externe.

```java
public interface MoteurPaie {
    BulletinCalcule calculer(ContextePaie contexte);
}
```

Etapes :

1. `CalculateurBrut` ajoute le salaire de base du contrat et traite les elements saisis
   (gains, absences, avances, autres retenues).
2. `CalculateurCotisations` applique les taux et plafonds CNPS, CFC, FNE et AT.
3. `CalculateurIRPP` annualise la base imposable, applique le bareme progressif et les CAC.
4. `CalculateurNet` deduit les retenues et les avances, puis calcule le cout employeur.
5. `MoteurPaieStandard` assemble les lignes, garantit la coherence des totaux et retourne un
   bulletin fige.

Le referentiel est versionne par date d'effet. L'adaptateur SQLite le charge depuis
`parametre_paie`, `bareme_irpp` et `parametre_app` ; `ReferentielPaie.reference2026()` sert
de valeur de repli et de fixture de test.

L'administration des versions passe par le port
`domain.repository.ReferentielAdministrationRepository`, implemente par le meme
adaptateur `JdbcReferentielRepository`. `ReferentielPaieService` liste les versions,
derive leur date de fin de la version suivante et cree une nouvelle version datee sans
modifier les lignes existantes. La creation est reservee a un administrateur actif
revalide en base, valide les taux et les tranches, puis insere les parametres, le
bareme et l'unique entree d'audit dans la meme transaction. La version creee est relue
depuis la base avant l'audit. Seul le plafond `CNPS_PENSION` est applique par le moteur ;
les autres parametres ne portent pas de plafond. Une `date_fin` explicite creant un trou
avant la version suivante est refusee, et une date sans version applicable ne bascule
plus silencieusement sur `ReferentielPaie.reference2026()` lorsque des versions existent.
L'ecran « Paramètres » ne lit que les DTO du service ; les parametres applicatifs non
versionnes restent affiches en lecture seule.

## Documents

Decision et alternatives : [`docs/adr/0004-generation-pdf.md`](adr/0004-generation-pdf.md).

Le port `domain.document.GenerateurBulletinPdf` recoit le bulletin fige, l'employe, la
periode et l'entreprise. Il ecrit dans un `OutputStream` fourni par l'appelant : le nom
et le chemin du fichier restent hors du generateur. L'adaptateur
`infrastructure.document.GenerateurBulletinPdfBox` utilise Apache PDFBox 3.0.8
(Apache-2.0) et embarque la police Inter de l'interface pour rendre les accents
francais. Aucun taux ni total n'est recalcule dans l'adaptateur : les montants viennent
exclusivement du `Bulletin` et de ses lignes figees.

Le cas d'usage `application.service.BulletinDocumentService` charge le bulletin, son
employe, sa periode et l'employeur, puis journalise la generation dans l'audit. Les
tests extraient le texte du PDF et verifient les libelles, les accents et les valeurs de
reference (300 000 -> net 267 269, cout 346 350).

### Etat des paies Excel

Decision et format : [`docs/adr/0005-export-excel.md`](adr/0005-export-excel.md).

Le port `domain.document.GenerateurEtatPaieExcel` recoit la periode, l'entreprise, une
liste de `LigneEtatPaie` (bulletin fige + employe) et un `OutputStream`. L'adaptateur
`infrastructure.document.GenerateurEtatPaieExcelPoi` utilise Apache POI 6.0.0
(Apache-2.0). Il ecrit une feuille `État des paies` avec les colonnes Matricule, Employe,
Brut, CNPS, CFC, IRPP, CAC, Autres retenues, Total retenues, Net a payer, Cotisations
patronales et Cout employeur. Les montants restent numeriques au format FCFA et la ligne
`TOTAL` additionne les bulletins ; aucun taux n'est code dans l'adaptateur.

`application.service.EtatPaieDocumentService` verifie la session, charge la periode, les
bulletins, les employes et l'employeur, trie les lignes par matricule, delegue l'ecriture
puis journalise l'export. Une periode sans bulletin est refusee avec un message
explicite ; le nom et le chemin du fichier restent a la charge de l'appelant (#33).

### Apercu et telechargement

L'ecran Fiches de paie expose les documents d'une periode calculee. Les noms proposes
derivent du numero de bulletin (`PAIE-202611-MAT-001.pdf`) et de la periode
(`etat-paies-2026-11.xlsx`) ; le dossier est choisi par l'utilisateur, jamais code en
dur. L'enregistrement passe par un temporaire du dossier de destination puis un
renommage atomique : un echec de generation ne laisse pas de document partiel.

Le port `domain.document.LecteurApercuDocument` retourne l'image PNG de la premiere page
d'un PDF ou les premieres lignes d'un classeur, sans exposer PDFBox ni Apache POI a
l'interface. L'adaptateur `infrastructure.document.LecteurApercuDocumentLocal` realise le
rendu, et `application.service.ApercuDocumentService` revalide la session avant lecture.
L'interface affiche donc un apercu reel, des metadonnees et une action « Ouvrir » via le
bureau du systeme ; aucun visualiseur PDF/XLSX embarque n'est simule.

## Persistance

Le premier increment fournit un adaptateur JDBC/SQLite. Les interfaces `domain/repository`
constituent la frontiere : l'adaptateur Hibernate prevu par la conception pourra les
implementer sans toucher au domaine ni aux services.

Le schema (`src/main/resources/db/schema.sql`) reprend le script du rapport :

- cles etrangeres activees a chaque connexion ;
- mode WAL et `busy_timeout` ;
- montants entiers en FCFA, dates ISO 8601 ;
- unicite du bulletin par employe et par periode ;
- journal d'audit rendu immuable par declencheurs SQLite ;
- consultation du journal filtree par utilisateur/login, action, entite/id et dates
  inclusives, triee du plus recent au plus ancien et bornee a 200 lignes ; les index
  existants `ix_audit_date` et `ix_audit_entite` restent disponibles, sans migration
  supplementaire ;
- parametres et bareme versionnes par `date_debut` / `date_fin`.

### Sauvegarde et restauration

Le port `domain.repository.GestionnaireSauvegarde` isole le domaine de SQLite ; il ne
manipule que des chemins et un `ResultatRestauration` (version source et sauvegarde de
securite). L'adaptateur `infrastructure.persistence.SauvegardeSqlite` :

1. cree la sauvegarde avec `VACUUM INTO ?` dans un fichier temporaire du dossier de
   destination, verifie l'entete SQLite, `PRAGMA integrity_check`, `PRAGMA
   user_version`, toutes les tables de paie dont `rubrique`, les declencheurs
   d'immutabilite `trg_audit_no_update` / `trg_audit_no_delete`, l'index unique
   `ux_contrat_actif` et la vue `vue_etat_paie`, puis renomme atomiquement ;
2. restaure en verifiant deux fois le candidat (avant et apres copie), en refusant tout
   journal `-journal` non vide, en ecrivant une sauvegarde de securite dans
   `sauvegardes/`, puis seulement ensuite en vidant le WAL
   (`PRAGMA wal_checkpoint(TRUNCATE)`) et en supprimant ses fichiers annexes ;
3. remplace la base par un **unique** `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`.
   Si le systeme de fichiers ne le supporte pas, un marqueur `<base>.restauration-en-cours`
   et une copie `<base>.restauration-bak` permettent a `Database.initialiser()` de
   remettre l'etat precedent au demarrage. Un echec apres la bascule remonte la
   sauvegarde de securite par renommage atomique, jamais par suppression puis copie ;
   la sauvegarde de securite reste disponible si ce retour arriere echoue ;
4. nettoie les marqueurs sous le verrou, puis rejoue l'initialisation (migrations
   versionnees) sans reprise automatique et revalide l'integrite, la version courante
   et les objets de schema.

`Database` serialise les operations avec un `ReentrantReadWriteLock` : les lectures et
ecritures normales partagent le verrou, `initialiser()` et la restauration le prennent
en exclusivite, ce qui interdit qu'une connexion continue d'ecrire dans l'ancien fichier
pendant la bascule. `AppConfig` acquiert un `VerrouInstance` (`FileChannel.tryLock()`
sur `<base>.lock`) avant d'initialiser la base et le conserve jusqu'a `fermer()` :
une seconde instance PAIE 237 echoue au demarrage. La restauration reprend ce verrou
pour toute sa section critique, nettoie les marqueurs eventuels avant
`initialiserSansReprise()` et ne declenche la reprise automatique qu'au demarrage
normal, hors restauration active.

Le cas d'usage `application.service.SauvegardeService` revalide un administrateur actif
via `SessionService`, refuse les chemins inutilisables (dossier, fichier existant pour
une sauvegarde, base vive, fichiers `-wal`/`-shm`), et journalise succes et echec sans
exposer de secret. L'ecran `ui.controller.MaintenanceController` (route
`Route.MAINTENANCE`) choisit les chemins via `FileChooser`, delegue au service par
`OperationsSauvegarde` et affiche progression, succes, erreur, refus et expiration. La
restauration exige une confirmation destructive et force un retour immediat a la
connexion, car le compte acteur peut ne plus exister dans la base restauree ; le shell
et ses routes ne sont pas reutilisables avant une nouvelle session. Le journal d'audit des operations
`BASE_DONNEES` est visible dans le meme ecran ; l'interface n'ecrit jamais d'audit.

## Securite

- Mots de passe haches avec BCrypt (cout 12), jamais journalises. La politique exige
  12 points de code minimum, majuscule, minuscule, chiffre et caractere special, dans la
  limite de 72 octets UTF-8 ; espaces, espaces insecables, controles et formats ne
  comptent jamais comme caracteres speciaux.
- Verrouillage du compte apres cinq echecs pendant quinze minutes. Le compteur est
  incremente atomiquement sous condition du hash verifie et d'un compte actif. Un login
  inconnu est audite avec une description generique.
- Profils `ADMIN` et `COMPTABLE` transportes par `Session` pour l'affichage.
- Expiration de session au plus tard apres huit heures, bornee aussi pour une expiration
  explicite. `SessionService` centralise la revalidation : expiration, compte actif,
  role courant, hash et role inchanges depuis l'ouverture. Les services sensibles, dont
  `PeriodePaieService`, `PaieService`, `EmployeService`, `BulletinDocumentService`,
  `EtatPaieDocumentService`, `ConsultationAuditService` et `UtilisateurService`,
  l'utilisent avant toute lecture, ecriture ou generation.
- Les lectures de periodes, bulletins, etats de paie et employes sont protegees : les
  methodes `courante`, `trouver`, `bulletinsPeriode`, `etatPeriode`, `listerActifs` et
  `rechercher` exigent une session revalidee.
- Le calcul d'une periode est atomique : `BEGIN IMMEDIATE` couvre relecture du statut,
  revalidation, remplacement des bulletins, changement de statut et audit. Un echec
  laisse les bulletins et le statut inchanges.
- Gestion des comptes reservee a un administrateur actif : pour chaque mutation, le
  compte acteur est relu en base dans la transaction et seules les colonnes visees sont
  ecrites.
- Les mutations de compte et leur entree d'audit sont atomiques : un echec d'audit
  annule la mutation.
- Le dernier administrateur actif est protege par une mise a jour conditionnelle
  atomique (`BEGIN IMMEDIATE` et `UPDATE ... WHERE (SELECT COUNT...) > 1`).
- Les ecritures d'etat de connexion (tentatives, verrouillage, derniere connexion) sont
  ciblees et reservees aux comptes actifs : une connexion en cours ne peut pas reactiver
  un compte desactive.
- La connexion reussie revalide le compte, le role et le hash dans la transaction
  finale : une reinitialisation ou une desactivation concurrente invalide la tentative.
- Aucun compte ni mot de passe par defaut : les comptes initiaux ne sont crees que par
  `PAIE237_ADMIN_PASSWORD` / `PAIE237_COMPTABLE_PASSWORD` au premier demarrage. Les
  anciens mots de passe `Admin@237` / `Comptable@237` sont detectes au bootstrap : le
  compte est reinitialise et reactive si un nouveau mot de passe est fourni, sinon
  desactive, neutralise et audite. Si cette migration laisse zero administrateur actif,
  definir `PAIE237_ADMIN_PASSWORD` puis redemarrer.
- Le journal d'audit enregistre les connexions, les echecs, les expirations et refus de
  session, les calculs et les operations sensibles, sans mot de passe ni hash. Sa
  consultation est reservee a un administrateur actif, relu en base, avec des filtres
  optionnels (utilisateur, login, action, entite, identifiant d'entite, dates inclusives)
  et une pagination bornee. Le DTO retourne ne contient ni mot de passe ni hash.
- La sauvegarde et la restauration de la base sont reservees a un administrateur actif
  revalide en base. Chaque tentative reussie ou refusee est auditee. Un fichier de
  sauvegarde n'est jamais journalise : seul son chemin l'est. La restauration est
  serialisee avec les autres operations et laisse la base intacte si le candidat est
  invalide.

## Tests

- Tests unitaires du moteur : cas de reference du rapport (T7 a T12) et cas limites.
- Tests d'integration : schema SQLite, contraintes, declencheurs et migrations.
- Tests des services : authentification, verrouillage et unicite du matricule.
- Tests de sauvegarde et restauration sur base temporaire : cycle complet avec mutation
  puis restauration, fichiers vide/corrompu/version future/Base hors schema refuses,
  table ou declencheur d'audit manquant, journal chaud et WAL presents, verrou
  inter-processus, reprise apres bascule interrompue, rollback apres echec de
  post-initialisation, sauvegarde de securite et audit des succes et echecs.
- Tests du canal de mise a jour : comparaison SemVer (preversions comprise), manifeste
  valide ou incoherent, erreur HTTP, panne reseau, URLs non HTTPS et etat hors ligne.
- Tests d'architecture : ArchUnit verifie la regle de dependance a chaque build.
- Tests de securite de bout en bout : `SecurityScenarioTest` couvre la matrice des roles,
  les sessions expirees/retrogradees/desactivees, l'audit unique, l'immuabilite du
  journal, la sauvegarde/restauration et les comptes par defaut sur une base SQLite
  temporaire reelle. Reference : [`securite-roles-audit.md`](securite-roles-audit.md).
- Mutation testing : PIT cible `domain.calculation` et `application.service.PeriodePaieService` avec un seuil de 90 %.

Les tests n'ouvrent aucune fenetre JavaFX : `./mvnw verify` s'execute en mode headless.

## Garde-fous de build

`./mvnw verify` execute, dans l'ordre :

1. Maven Enforcer : Java 21, Maven 3.9+, convergence des dependances, versions figees.
2. Compilation avec Error Prone, NullAway (JSpecify) et `-Werror`.
3. Tests JUnit 5 et ArchUnit.
4. Spotless (Palantir Java Format, 120 colonnes).
5. JaCoCo : 80 % lignes / 65 % branches au global, 95 % / 85 % sur le moteur.
6. Forbidden APIs : pas de `System.out`, pas d'API par defaut de locale ou de charset.
7. Analyse des dependances declarees et utilisees.

Le profil `-Pmutation` ajoute PIT avec un seuil de 90 % sur le moteur de paie et le
service de cycle de vie des periodes.

## Migrations

Le schema est versionne par `PRAGMA user_version`. Une base neuve applique
`db/schema.sql` ; une base existante applique les scripts listes dans
`db/migration/index.txt`, dans l'ordre croissant. Une migration deja appliquee n'est
jamais rejouee, et une base plus recente que l'application est refusee.

## Packaging et canal de mise a jour

`./mvnw -Pdist package` cree, dans `target/dist/` :

- un installateur propre a l'OS : DEB sur Linux, MSI sur Windows, DMG sur macOS ;
- une image applicative autonome : `target/dist/app-image/PAIE237/` sur Linux et
  Windows, `PAIE237.app` sur macOS.

Le type d'installateur vient d'un profil Maven active par OS (`jpackage-installer-*`) ;
aucune version n'est dupliquee, `jpackage` la derive de `pom.xml`. Le MSI embarque une
URL de mise a jour et un UUID de mise a niveau stable. Les artefacts sont non signes par
defaut : `.github/workflows/release.yml` contient des hooks `signtool`, `codesign` et
`notarytool` actives uniquement par les variables et secrets de depot documentes dans
[`versioning.md`](versioning.md). La CI de release construit une archive par systeme sur
chaque tag `v*`, publie `SHA256SUMS`, le manifeste `mise-a-jour.properties` et les
attestations de provenance.

Le lanceur accepte `--smoke-test` ou `PAIE237_SMOKE=true` : il initialise la base
designee par `PAIE237_DB`, verifie `user_version`, les tables du noyau et l'integrite
SQLite, puis rend la main avant tout appel JavaFX. Le mode ne cree aucun compte et ne
lit aucun mot de passe. Les commandes et limites sont dans
[`smoke-packages.md`](smoke-packages.md).

Le canal de mise a jour suit l'architecture habituelle :

- `domain.miseajour` porte `VersionSemantique`, `PublicationMiseAJour` et le port
  `CanalMiseAJour` ;
- `application.service.MiseAJourService` compare la version courante et la publication,
  retourne un `MiseAJourDto` et transforme une panne en `INDISPONIBLE` sans exception ;
- `infrastructure.miseajour.CanalMiseAJourGithub` telecharge et valide le manifeste
  properties publie avec la derniere release, avec delai court et validation HTTPS.

Aucun binaire n'est telecharge ni installe automatiquement. L'ecran « A propos » reste
a livrer ; le service est pret a etre branche par `config`.
