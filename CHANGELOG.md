# Changelog

Toutes les modifications notables de PAIE 237 sont documentees ici.
Le format suit [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) et le
versionning suit [SemVer](https://semver.org/lang/fr/).

## [Unreleased]

## [1.0.0] - 2026-12-08

### Documentation

- Finalisation de la documentation de release 1.0 (#42) : manuel utilisateur (statuts
  reels, sauvegarde/restauration, depannage, limites), runbook de release (build, tag,
  publication, verification et reprise `release_tag`), checklist Go/No-Go datee avec
  preuves, README, plan de route et limites de release. Le rollback est decrit dans
  `docs/release-1.0.md` section 8 et `docs/exploitation.md` section 7. Aucune modification
  de code, de schema ni de version. La 1.0.0 n'ajoute aucun changement fonctionnel par
  rapport a la v0.5.0 (#122), qui a livre #63 (Parametres, modales, cinq etats) et #61
  (captures, fidelite, accessibilite).

## [0.5.0] - 2026-12-08

### Added

- Parametres, modales et etats transverses (#63) : la page 8 est etendue avec les
  cartes Informations de l'entreprise (nom et ville reels, lecture seule),
  Acces et session (nom, identifiant, role, ouverture et expiration reelles),
  Parametres de paie (periodicite deduite des periodes, date de paiement, version
  du referentiel et date d'effet) et Securite (session, mot de passe, journal E4.3
  non consultable depuis Parametres mais journal BASE_DONNEES visible dans
  Maintenance pour un administrateur, lien vers Maintenance). Aucun champ editable, aucun
  pays/devise invente, aucune sauvegarde simulee et aucune garantie de securite
  non implementee. L'historique des versions est filtrable ; les cinq etats
  vide, aucun resultat, chargement, erreur et permission partagent `EmptyState`
  et `Banner` avec les nouvelles variantes `AUCUN_RESULTAT`, `ERREUR` et
  `PERMISSION`. `ModalOverlay` expose les types `SUCCES`, `ERREUR`, `EXPORT`,
  `VALIDATION` et `CONFIRMATION`, un filtre clavier au niveau de la scene, un
  clic exterieur refuse sur une confirmation destructive et le retour du focus.
  `SnapshotApp` capture la page reelle, la modale Nouvelle version et les cinq
  etats aux deux tailles, et rejoue Esc, le piege de focus, le retour du focus
  et les deux comportements de clic exterieur.
- Ecran de maintenance sauvegarde et restauration (#86) : route `MAINTENANCE`
  accessible depuis la navigation et depuis Parametres, choix de destination et de
  fichier via `FileChooser`, nom `paie237-<horodatage>.db` construit a l'execution,
  progression non bloquante, confirmation destructive nommant le remplacement et la
  sauvegarde de securite, succes avec chemin absolu et version de schema restauree,
  erreurs actionnables, refus non administrateur et retour a la connexion sur session
  expiree. L'ecran delegue exclusivement a `SauvegardeService` via
  `OperationsSauvegarde`, ne realise aucune operation de fichier et n'ecrit aucun audit :
  le journal `BASE_DONNEES` est affiche en lecture seule. Apres restauration, le shell
  revient immediatement a la connexion avec la version restauree et la sauvegarde de
  securite ; la navigation, Parametres et Maintenance sont bloques avant une nouvelle
  session. `MaintenanceCaptureApp` permet les captures de revue 1440x1024 et 1280x800
  sur base temporaire.
- Administration des baremes et parametres (#35) : la route « Paramètres » liste les
  versions du referentiel avec leur date d'effet, leur intervalle derive et leur statut,
  puis affiche en lecture seule les taux, plafonds, tranches IRPP et parametres
  applicatifs non versionnes. Une nouvelle version datee peut etre creee dans une
  transaction par un administrateur actif revalide : codes repris de la version source,
  date d'effet posterieure a la derniere version, taux et tranches valides, audit unique
  `CREATION_VERSION_REFERENTIEL`. Les versions existantes ne sont jamais modifiees ; les
  bulletins figes et les recalculs historiques restent inchanges. Un comptable consulte
  l'ecran en lecture seule ; les etats chargement, vide, erreur et permission sont
  couverts.

### Fixed

- Les libelles d'export des ecrans Calcul et Etat des paies ne renvoient plus a
  l'issue #32 : « Voir les fiches » ouvre la route `FICHES`, ou les PDF et
  classeurs Excel reels sont prepares et telecharges. Aucun faux telechargement
  n'est propose.
- Paramètres : un plafond optionnel invalide bloque désormais l'enregistrement au lieu
  d'être ignoré ; seul le plafond `CNPS_PENSION` est éditable et persisté, les autres
  champs sont désactivés et refusés par le service. Le chargement des versions passe
  dans un `Task`, la version créée est relue depuis la base et une `date_fin` héritée
  créant un trou est signalée explicitement sans repli silencieux sur le référentiel
  2026.

### Tests

- Campagne finale de captures, fidelite et accessibilite (#61) : 34 PNG aux tailles
  1440x1024 et 1280x800 (neuf ecrans reels, recu de validation, variance, modale
  « Nouvelle version » et cinq etats Parametres), deux planches contact, neuf diffs
  RMSE et cinq preuves d'audit. Les statuts de capture sont tous reels ;
  `docs/ui/fidelity.md` couvre les neuf ecrans, la modale et les
  etats, sans ecart sans justification. L'audit clavier rejoue le focus initial, 12
  Tab et un Shift+Tab pieges dans la modale, Esc avec retour du focus et les deux
  comportements de clic exterieur ; l'audit de contraste lit `tokens.css` et echoue
  sur tout verdict en echec. Limites declarees : Ctrl+S verifie par le controleur,
  NVDA/VoiceOver et zoom OS non executes, une seule modale reelle capturee.

## [0.4.0] - 2026-12-08

### Added

- Scenario de securite de bout en bout (#38) : matrice `ADMIN` / `COMPTABLE` /
  sans session / expiree / retrogradee / desactivee sur la gestion des comptes, le
  calcul, la validation et la cloture des periodes, les mutations employe et contrat,
  la consultation de l'audit et la sauvegarde/restauration. Le test verifie une entree
  d'audit par mutation et par refus, l'immuabilite du journal, l'absence de mot de passe
  ou de hash dans l'audit et les DTO, la protection du dernier administrateur, la
  revocation de session pendant un calcul et la recuperation des anciens comptes par
  defaut. Reference : `docs/securite-roles-audit.md` ; recette :
  `docs/recipes/administrer-la-securite.md`.
- Documentation de release 1.0 : manuel utilisateur (installation DEB/MSI/DMG,
  bootstrap, connexion, employes, contrats, saisie, calcul, etat des paies, documents,
  sauvegarde et depannage), runbook d'exploitation (emplacements, sauvegarde/restauration,
  mise a jour, journaux, verrou d'instance, smoke tests, signature et surveillance) et
  checklist `release-1.0` (procedure de tag, verification des artefacts, limites connues
  et rollback). Les ecrans encore non livres (#35/#63), l'absence
  d'ecran de comptes/audit et les captures finales (#61) sont signales explicitement
  (#42).
- Documents de paie (#33) : scenario de bout en bout sur base SQLite neuve verifiant le
  contenu PDF (salarie, periode, lignes, accents, net 267 269, cout 346 350), le contenu
  Excel (feuille, entetes, lignes, totaux), les noms `PAIE-YYYYMM-MATRICULE.pdf` et
  `etat-paies-YYYY-MM.xlsx`, la correction d'extension, le nettoyage des `.part` et
  l'absence de traversee de chemin. Les tests pre-existants `AtelierDocumentsTest`
  couvrent l'annulation du selecteur et le remplacement atomique d'un fichier existant.
  Recette `docs/recipes/documents-paie.md` ajoutee.

### Changed

- README et index de documentation : suppression d'un doublon dans la liste du premier
  demarrage, etat reel des ecrans, liens vers le manuel utilisateur, le runbook
  d'exploitation, la securite et la checklist 1.0 (#42).

### Fixed


## [0.3.0] - 2026-12-08

### Added

- Scenario de paie mensuelle complet (#29) : parcours de bout en bout sur SQLite sans
  demo, avec trois employes et contrats, primes multiples, absence, avance, controles
  avant calcul (blocage et avertissement CNPS), calcul fige, refus de validation au
  profil `COMPTABLE`, validation et cloture `ADMIN`, lecture seule, PDF et Excel,
  verification de l'audit sans doublon ni secret. La recette
  `docs/recipes/scenario-paie-mensuelle.md` documente les valeurs attendues, les roles,
  les commandes et la piste d'audit.
- Commentaires des elements de paie (#91) : `commentaire` persiste a la creation et a
  la mise a jour, normalise (espaces de bord retires, vide converti en `null`) et limite
  a 500 caracteres. La modale de detail affiche et edite le commentaire des lignes
  persistees d'une periode brouillon, avec erreur inline et lecture seule sur une
  periode figee. `ElementPaieService.modifierCommentaire` produit une seule entree
  d'audit sans recopier le texte du commentaire ; `ElementPaieDto` et
  `SaisieElementPaieDto` transportent le champ. Aucune migration : la colonne
  `element_paie.commentaire` existait deja.
- Ecran de saisie des elements de paie (#28) : grille inline sur les employes non
  archives avec recherche, filtres service/saisie et badge suspendu, totaux et
  avertissements calcules, compteur et etats chargement/vide/erreur. `ElementPaieService`
  revalide la session, enregistre un lot atomique avec une entree d'audit par mutation,
  numerote les lignes par rubrique et valide le lot projete avec
  `ValidateurElementsPaie` avant insertion. Une periode figee est relue en base a
  l'ouverture et avant enregistrement puis affichee en lecture seule. La modale est
  limitee au detail, au commentaire persistant et a l'historique d'audit.
- Calcul, etat des paies et validation (#62) : stepper Preparation/Calcul/Validation,
  controles avant calcul avec blocages et avertissements exacts, calcul JavaFX dans un
  `Task` avec progression par bulletin et annulation cooperative, resultat, recu
  d'approbation (brut, retenues, net, cout employeur, effectif, date de paiement,
  cutoff), variance triee contre la periode precedente et marquage revu. Validation
  reservee aux administrateurs actifs revalides, refusee si une variance reste non revue,
  puis lecture seule sans reouverture. `ControlePaieService` et `EtatPaieService`
  transportent les DTO ; `PaieService` bloque desormais un employe actif sans contrat et
  expose une progression sans dependance JavaFX. Les exports PDF/Excel ne sont pas
  encore exposes depuis cet ecran ; ils sont livres en 0.4.0 par l'ecran Fiches de
  paie / documents (#32). Les vues `calcul.fxml` et `etat.fxml` couvrent les etats
  vide, chargement, erreur, non calcule, calcule, valide et cloture.
- Ecran Fiches de paie / documents (#32) : liste les bulletins PDF et l'etat des paies
  Excel de la periode, affiche un apercu honnete de la premiere page PDF ou des
  premieres lignes Excel, enregistre via `FileChooser` avec extension verifiee et ouvre
  le document dans l'application associee. Le telechargement et l'apercu revalident la
  session ; chaque generation reste auditee par les services documentaires.

### Fixed

- Commentaires des elements de paie : un commentaire historique de plus de 500
  caracteres reste lisible et n'est ni tronque ni perdu par une mise a jour de montant ;
  l'interface le signale et bloque son enregistrement tant qu'il n'a pas ete raccourci.
  Le compteur utilise desormais la longueur normalisee, coherente avec la validation.
- Etat des paies : le total des retenues d'une ligne utilise `Bulletin.totalRetenues()` et
  ne recompte plus la CFC deja incluse dans les cotisations salariales ; la ligne de
  reference 300 000 affiche 32 731 FCFA et la somme des lignes egale la barre de totaux.
- Recu de validation : apres validation ou cloture, le recu recharge depuis le journal
  d'audit reste marque valide avec `validePar` et `valideLe`, au lieu d'afficher
  « A VALIDER ».
- Calcul : le nombre de colonnes KPI est derive de la largeur courante avec un seul
  listener ; un recalcul force le remplacement des cartes meme a largeur et colonnes
  identiques. Le stepper met en evidence l'etape Calcul pendant l'execution.
- Recu de validation : sans trace d'audit complete, le libelle affiche un fallback
  explicite au lieu de « Validé par — le — » ; un recu valide affiche toujours zero
  variance a examiner, meme si les revues en memoire ont disparu au redemarrage.
- Etat des paies : la revue des variances est desactivee en lecture seule et la modale
  distingue validation (`VALIDEE`) et cloture (`CLOTUREE`).
- Harnais de captures : compilation `clean test-compile` avant capture, apres un echec
  d'audit du bandeau de succes du a un `target` incremental obsolete ; aucune
  modification de l'ecran Employes n'etait necessaire.
- Saisie des elements de paie : format FCFA strict et cellules en erreur bloquees,
  compteur incluant les lignes hors grille et excluant les suppressions en attente,
  totaux au perimetre calculable (employes actifs, rubriques actives) avec cellules
  inactives verrouillees, edition verrouillee pendant l'enregistrement, garde de
  navigation pour F5, changements de periode, deconnexion et fermeture de fenetre.
  Le bouton et la modale Details suivent le lot visible : creations et modifications
  en attente incluses, suppressions en attente exclues.
- Publication des releases : les six archives (trois installateurs et trois images
  applicatives) sont televersees, attestees et couvertes par `SHA256SUMS`; une reprise
  `workflow_dispatch` avec `release_tag` reconstruit et publie un tag existant sans le
  deplacer (#107).

## [0.2.1] - 2026-12-07

### Fixed

- Fermeture de la connexion SQLite quand la configuration echoue apres l'ouverture
  (`PRAGMA` invalide, fichier non-SQLite) : sous Windows, le fichier restait verrouille
  et faisait echouer le nettoyage des bases temporaires, le gate `package` et la release
  (#101).

## [0.2.0] - 2026-12-07

### Added

- Fondation agent-ready : `AGENTS.md`, glossaire paie, recettes, ADR, guide de contribution.
- Maven Wrapper 3.9.16 et configuration Error Prone.
- Gates executables : compilation stricte, Spotless, ArchUnit, JaCoCo, Forbidden APIs,
  analyse des dependances, PIT et packaging.
- Skills Java reels (awesome-copilot, decebals) avec source et licence.
- MCPs Context7 et javadocs ; maven-indexer active pour les agents.
- Migrations SQLite versionnees par `PRAGMA user_version`.
- Profil `-Pdist` jpackage et workflow de release Linux/Windows/macOS.
- Documentation de gouvernance : flux issue -> branche -> PR, gates, versionning,
  plan de route et Project GitHub.
- Mode smoke des paquets natifs : `--smoke-test` / `PAIE237_SMOKE=true` initialise une
  base temporaire, verifie `user_version`, les tables du noyau et l'integrite SQLite
  sans ouvrir JavaFX ; script `smoke-package.sh`, gate `smoke` et workflows Linux,
  Windows et macOS (#41).
- Packaging macOS : le bundle utilise `1.MINEUR.CORRECTIF` car `jpackage` refuse un
  numero majeur `0`; la version Maven et le manifeste de mise a jour restent la source
  de verite (#41).
- Fondation du design system JavaFX : tokens, base et composants CSS, police Inter
  embarquee, icones Lucide maison, composants reutilisables et galerie de validation
  (E7.2, #57).
- Regles de saisie des elements de paie : coherence employe/periode, unicite des
  rubriques non multiples et validation du taux.
- CRUD complet des contrats : contrat actif courant, contrat en vigueur a une date
  historique, cloture avec date de fin et conservation de l'historique (#21).
- CRUD complet des employes : mapping de tous les champs administratifs, recherche
  insensible a la casse et archivage exclu des listes actives (#20).
- CRUD des elements de paie avec recherche par identifiant et verrouillage des
  ecritures hors periode en brouillon (#26).
- Fixture de demonstration deterministe : 42 employes fictifs, 42 contrats actifs,
  six periodes de juin a novembre 2026 et 234 bulletins calcules par le moteur
  (E7.4, #59). Idempotence par marqueur `DEMO_FIXTURE_VERSION`, date de reference
  figee au 30/11/2026 et remplacement documente de l'ancienne fixture de trois
  employes.
- Gestion des utilisateurs et des roles : creation, modification, changement de role,
  activation/desactivation et reinitialisation de mot de passe reserves aux
  administrateurs actifs, avec mises a jour ciblees, audit atomique et protection
  anti-TOCTOU du dernier administrateur. Les ecritures d'etat de connexion sont ciblees
  et ne peuvent pas reactiver un compte desactive (#34).
- Consultation en lecture seule du journal d'audit : filtres utilisateur/login, action,
  entite/id et plage de dates inclusive, pagination bornee et tri du plus recent au plus
  ancien. L'acces est reserve aux administrateurs actifs revalides en base et le DTO
  n'expose aucun mot de passe ni hash. Le journal reste en insertion seule (#36).
- Cycle de vie complet des periodes : matrice de transitions dans `StatutPeriode`,
  validation et cloture reservees a `ADMIN`, audit unique par transition, recalcul
  autorise et persistance de `valide_par` (#27).
- Generation PDF des bulletins : port domaine, adaptateur Apache PDFBox 3.0.8 avec
  police Inter embarquee, accents francais, pagination et valeurs de reference
  conservees (#30).
- Shell desktop, connexion et tableau de bord (#60) : navigation laterale, barre haute
  avec session et selecteur de periode, placeholders honnetes pour les ecrans a venir.
  `TableauBordService` agrege les KPI, le graphique six mois et les alertes calculees
  (CNPS manquant, CDD a moins de 30 jours, employe actif sans contrat) ; `PeriodePaieService`
  expose la liste des periodes. Le tableau de bord affiche chargement, erreur, periode
  non calculee et absence de periode sans montant invente.
- Politique de mot de passe : 12 caracteres minimum, majuscule, minuscule, chiffre,
  caractere special et limite BCrypt de 72 octets UTF-8, appliquee a la creation et a
  la reinitialisation avec `MotDePasseInvalideException` (#37).
- Sessions expirant apres huit heures et controle central `SessionService` : expiration,
  compte actif, role courant et hash inchange sont revalides en base avant toute
  operation sensible, notamment les periodes et la gestion des comptes (#37).
- Tests de course sur la connexion : echecs concurrents, reinitialisation ou
  desactivation pendant une verification, reconstruction de session depuis l'etat frais
  (#37).
- Export Excel de l'etat des paies : port domaine, adaptateur Apache POI 6.0.0
  (Apache-2.0), feuille `État des paies`, montants numeriques en FCFA, accents,
  totaux derives des bulletins figes et journal d'audit (#31).
- Ecran Employes et dossier (#22) : liste virtualisee avec recherche temporisee,
  filtres service/statut, compteur et etats vide, chargement, erreur et aucun
  resultat ; brut du mois lu dans les bulletins figes de la periode. Le dossier
  s'ouvre dans un panneau lateral en lecture seule, la creation et la modification
  passent par `ModalOverlay`, l'archivage est confirme, reserve aux administrateurs
  actifs et audite. `EmployeService` expose `lister`, `rechercher`, `trouver`,
  `modifier` et `archiver` ; `EmployeDto` et `NouvelEmployeDto` transportent tous
  les champs administratifs et le resume du contrat courant.
- Sauvegarde et restauration SQLite : copie coherente par `VACUUM INTO`, verification
  de l'entete, de l'integrite, de la version de schema, des tables de paie, des
  declencheurs d'audit et de l'index unique des contrats, sauvegarde de securite avant
  restauration, remplacement atomique avec marqueur de reprise si `ATOMIC_MOVE` est
  indisponible, verrou d'instance des le demarrage, repris pendant la restauration,
  et verrou exclusif pendant la bascule, operations reservees aux administrateurs
  actifs et journalisees. Les actions UI restent a livrer (#39).
- Contrats du dossier employe (#23) : resume du contrat actif et historique complet
  (type, dates, salaire, badge Actif/Cloture). « Nouveau contrat » ouvre
  `FormulaireContrat` dans `ModalOverlay`, valide le CDD, les dates et le salaire en
  ligne, et remplace le contrat actif de facon atomique : cloture la veille puis
  creation, historique conserve et index unique actif respecte. « Cloturer le
  contrat » demande confirmation, valide la date de fin et audite l'operation.
  `ContratService`, `ContratDto` et `NouveauContratDto` portent le cas d'usage ;
  les deux profils authentifies peuvent gerer les contrats. Un echec de chargement
  de l'historique propose « Reessayer » sur le meme dossier. Les dates de debut et
  de cloture futures sont refusees (horloge injectee dans le service) ; la date de
  fin d'un CDD peut rester future. Les erreurs metier et l'expiration de session sont
  gerees sans `Dialog` natif.
- Harnais de captures UI reproductible : `SnapshotApp` et `scripts/ui-snapshots.sh`
  chargent les vrais ecrans et controleurs sur une base de demonstration, forcent
  1440x1024 et 1280x800, produisent planches contact, diffs ImageMagick et audits
  contraste/clavier (E7.6, #61). Les routes non livrees sont capturees comme
  placeholders et documentees (#28, #32, #63).
- Scenario d'integration employe + contrat (#24) : creation avec CDI, modification de la
  fiche, changement de contrat avec cloture la veille et historique ordonne, calcul de
  deux periodes brouillon encadrant le changement (T7 preserve : 300 000 -> net 267 269,
  cout 346 350), archivage refuse au comptable puis realise par l'administrateur. Le test
  verifie une entree d'audit par mutation, l'absence de doublon et l'absence de mot de
  passe ou de hash dans le journal. Recette : `docs/recipes/scenario-employe-contrat.md`.
- Installateurs natifs : DEB Linux et image applicative, MSI Windows et image
  applicative, DMG macOS et image applicative. `-Pdist` choisit le type selon l'OS ;
  les artefacts sont **non signes par defaut** et des hooks conditionnels `signtool`,
  `codesign` et `notarytool` s'activent avec les secrets de depot (#40).
- Canal de mise a jour : port `CanalMiseAJour`, `MiseAJourService` (comparaison SemVer,
  etat hors ligne sans exception, aucun telechargement automatique) et manifeste
  `mise-a-jour.properties` attache a chaque release, avec liens HTTPS et SHA256 des
  installateurs. L'ecran « A propos » reste a livrer (#40).

### Changed

- Le profil `dist` place l'installateur a la racine de `target/dist/` et l'image
  applicative dans `target/dist/app-image/` ; les workflows de release renomment les
  artefacts en noms stables (`paie237-linux.deb`, `paie237-windows.msi`,
  `paie237-macos.dmg`) (#40).
- Le jeu de demonstration est desormais opt-in : `PAIE237_DEMO=true` est requis.
  Une base de production n'est plus alimentee en donnees fictives par defaut.
- Build strict : Error Prone, NullAway, `-Werror`, Spotless, ArchUnit.
- Couverture minimale : 80 % lignes / 65 % branches au global, 95 % / 85 % sur le moteur.
- Tests du moteur et du domaine etendus aux cas limites et aux references CSV.
- CI durcie : gates complets sur PR, matrice Windows/macOS sur `main`, checks requis,
  dependency review, titre Conventional Commits, hook `pre-push`, tags `v*` proteges
  et actions epinglees par SHA.
- Dependances alignees (JavaFX 21.0.13.1, SQLite JDBC 3.54.1.0, Logback 1.5.38, SLF4J
  2.0.20, PDFBox 3.0.8, build-helper 3.9.0) et wrapper Maven 3.9.16 ; mises a jour
  majeures differees. `commons-logging` reste interdit : PDFBox passe par
  `jcl-over-slf4j`.
- PIT couvre aussi `PeriodePaieService`, en plus du moteur de calcul, avec le meme
  seuil de 90 % (#27).
- Les comptes initiaux ne sont plus crees avec un mot de passe par defaut : le bootstrap
  exige `PAIE237_ADMIN_PASSWORD` / `PAIE237_COMPTABLE_PASSWORD` et la politique de mot
  de passe (#37).

### Fixed

- Accessibilite WCAG 2.2 AA (#87) : texte secondaire 5.07:1 sur page,
  placeholder 4.76:1, bordure de champ 3.44:1, anneau de focus navy 15.47:1
  et focus de la navigation active a 6.30:1 ; libelle « Identifiant » associe
  au champ ; bandeau de succes Employes conserve jusqu'a fermeture explicite.
- Export Excel de l'etat des paies : la CFC n'est plus comptee deux fois. La colonne
  `CNPS salarie` isole la pension (`cotisationsSalarie - cfcSalarie`) et la colonne
  `Total retenues` utilise le total canonique `Bulletin.totalRetenues()` (#31).
- Nullabilite explicite des modeles, DTO et adaptateurs JDBC.
- Encodage, locale et APIs par defaut verrouilles par Forbidden APIs.
- Version `jpackage` derivee automatiquement de la version Maven.
- Refus d'un salaire de contrat qui s'arrondit a zero FCFA.
- La paie d'une periode historique retrouve desormais un contrat cloture : la recherche
  par date ne filtre plus sur le drapeau `actif`.
- Mise a jour et archivage d'un employe inconnu refuses explicitement.
- Compteur d'echecs de connexion incremente atomiquement, sous condition du hash verifie
  et d'un compte actif : les tentatives paralleles ne contournent plus le verrouillage et
  un echec calcule avant une reinitialisation ne reverrouille plus le compte (#37).
- La connexion reussie relit le compte, son role et son hash dans la transaction finale :
  une reinitialisation ou une desactivation concurrente ne laisse plus passer une session
  obsolete (#37).
- Le calcul d'une periode est atomique : relecture du statut, revalidation de session,
  remplacement des bulletins, changement de statut et audit partagent une seule
  transaction `BEGIN IMMEDIATE` ; un refus ne laisse aucun bulletin ni statut modifie.
- La revalidation de calcul est faite avant la transaction (audit de refus persistant)
  puis a nouveau dans la transaction ; un refus final est re-audite apres le rollback,
  sur une connexion independante, avec exactement une entree.
- Les lectures de periodes, bulletins, etats de paie et listes d'employes exigent une
  session revalidee ; une session expiree, desactivee ou dont le role a change est
  refusee.
- La politique de mot de passe compte les points de code Unicode et refuse espaces,
  espaces insecables, controles et formats comme caractere special ; la borne des 72
  octets UTF-8 et la duree de vie maximale de session sont strictes.
- Les anciens comptes de demonstration `admin`/`comptable` sont neutralises au bootstrap :
  reinitialisation et reactivation si un nouveau mot de passe est fourni, sinon
  desactivation avec hash inutilisable et audit idempotent. Un compte inactif redevient
  actif lors d'une reinitialisation explicite.
- Un login vide ou inconnu produit une entree d'audit `ECHEC_CONNEXION` generique, sans
  reveler l'existence du compte.
