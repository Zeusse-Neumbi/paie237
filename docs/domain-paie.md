# Domaine paie camerounaise

Ce document est la reference metier du depot. Il explique le vocabulaire, la chaine de
calcul et les invariants que le code doit respecter. En cas de divergence, le code et les
tests font foi : corriger ce document dans la meme modification.

## 1. Vocabulaire

| Terme | Code / table | Sens |
|---|---|---|
| Employe | `domain.model.Employe`, `employe` | Salarie identifie par un matricule unique. |
| Contrat | `domain.model.Contrat`, `contrat` | Engagement CDI, CDD ou stage, avec un salaire de base en FCFA. |
| Periode de paie | `domain.model.PeriodePaie`, `periode_paie` | Mois de paie, unique par annee/mois, avec un statut. |
| Rubrique | `domain.model.Rubrique`, `rubrique` | Type de gain, retenue ou information (prime, absence, avance...). |
| Element de paie | `domain.model.ElementPaie`, `element_paie` | Saisie d'une rubrique pour un employe et une periode. |
| Bulletin | `domain.model.Bulletin`, `bulletin` | Resultat fige d'un calcul pour un employe et une periode. |
| Ligne de bulletin | `domain.model.LigneBulletin`, `ligne_bulletin` | Ligne figee avec base, taux et montant. |
| Brut | `BulletinCalcule.brut()` | Salaire de base + gains - absences non payees. |
| Brut imposable | `BulletinCalcule.brutImposable()` | Assiette de l'IRPP apres application des flags de rubrique. |
| Base CNPS | `BulletinCalcule.baseCnps()` | `min(brut soumis CNPS, 750 000)` FCFA. |
| Base CFC | `BulletinCalcule.baseCfc()` | Brut soumis CFC arrondi au millier inferieur. |
| Cotisations salariales (CNPS + CFC) | `BulletinCalcule.cotisationsSalarie()` | Pension salariale 4,20 % de la base CNPS + credit foncier 1,00 % de la base CFC. |
| Total retenues | `Bulletin.totalRetenues()` | Cotisations salariales (CNPS + CFC) + IRPP + CAC + autres retenues. |
| CFC salarie | `BulletinCalcule.cfcSalarie()` | Credit foncier salarial, 1,00 % de la base CFC. |
| IRPP | `BulletinCalcule.irpp()` | Impot sur le revenu mensuel, issu du bareme annuel. |
| CAC | `BulletinCalcule.cac()` | Centimes additionnels communaux, 10 % de l'IRPP. |
| Net avant avances | `BulletinCalcule.netAvantAvances()` | Brut moins toutes les retenues, hors avances. |
| Net a payer | `BulletinCalcule.netAPayer()` | Net avant avances moins les avances. |
| Cout employeur | `BulletinCalcule.coutEmployeur()` | Brut + cotisations patronales. |
| Referentiel | `ReferentielPaie` | Taux, plafonds, abattements et bareme applicables a une date. |

## 2. Chaine de calcul

Le moteur est pur et deterministe (`domain.calculation.MoteurPaieStandard`).

1. **Brut** : salaire de base du contrat, plus les gains saisis, moins les absences non
   payees. Une absence est calculee sur `base x jours / jours ouvrables` (20 par defaut)
   ou sur un montant explicite. Une absence ne peut pas depasser le brut.
2. **CNPS** : base = `min(brut soumis CNPS, 750 000)`. Pension salarie = 4,20 %,
   pension patronale = 4,20 %, prestations familiales = 7,00 %.
3. **CFC** : base = brut soumis CFC arrondi au millier inferieur. Salarie = 1,00 %,
   patronal = 1,50 %.
4. **AT** : accidents du travail, 1,75 % du brut soumis CNPS (non plafonne dans le code).
5. **FNE** : 1,00 % du brut (non plafonne dans le code).
6. **IRPP** : si le brut mensuel est inferieur a 62 000 FCFA, l'impot est nul. Sinon :
   `base annuelle = max(0, brut imposable x 12 x 0,70 - CNPS salarie x 12 - 500 000)`.
   Le bareme progressif est applique par tranches : 10 %, 15 %, 25 %, 35 %.
7. **CAC** : 10 % de l'IRPP annuel. Le mensuel est calcule par difference pour que
   `IRPP mensuel + CAC mensuel = arrondi((IRPP annuel + CAC annuel) / 12)`.
8. **Net** : `brut - CNPS - CFC - IRPP - CAC - autres retenues`, puis moins les avances.
   Le net ne peut pas etre negatif ; une avance superieure au net est refusee.
9. **Cout employeur** : `brut + cotisations patronales`.

Les lignes sont figees avec leur base, leur taux et leur montant. Les totaux doivent
toujours egaler la somme des lignes affichees.

### Regles de saisie des elements

Avant tout calcul, `CalculateurBrut` valide le lot d'elements via
`ValidateurElementsPaie` :

- chaque element doit viser l'employe et la periode du bulletin ;
- une rubrique `multiple = false` ne peut etre saisie qu'une seule fois pour ce couple
  employe/periode ; une rubrique `multiple = true` peut etre repetee (heures
  supplementaires, avances, primes) ;
- `base`, `quantite`, `montant` et, lorsqu'il est renseigne, `taux` sont positifs ou
  nuls ; `ligneNo` est superieur ou egal a 1 ;
- une absence ne peut pas depasser les jours ouvrables du referentiel ni le brut de la
  periode.

Les montants invalides levent `IllegalArgumentException` ; les incoherences de
rattachement, les doublons non multiples et les absences excessives levent
`RegleMetierException`. Le statut de la periode n'est pas verifie par le domaine : le
verrouillage des saisies releve du service et de la persistance. L'adaptateur SQLite
refuse toute insertion, mise a jour ou suppression d'element lorsque la periode
concernee n'est pas en `BROUILLON` ; une mise a jour verifie la periode d'origine et la
periode cible.

**Gestion applicative des elements (`ElementPaieService`)**

- Toute lecture ou mutation revalide la session. Une session expiree, un compte
  desactive, un role change ou un mot de passe reinitialise est refuse et audite.
- Le statut de la periode est relu en base dans la transaction de mutation : une periode
  qui n'est plus en `BROUILLON` est refusee, meme si l'ecran affichait un etat editable.
  `periode(...)` expose cet etat frais a l'interface.
- Avant insertion, le lot projete (lignes existantes de l'employe et de la periode plus
  la ligne candidate) est valide par `ValidateurElementsPaie`. Une rubrique non multiple
  deja saisie est donc refusee avant toute ecriture, et une mise a jour remplace la ligne
  existante dans le lot au lieu d'en creer une seconde.
- `ligneNo` est calcule de maniere deterministe : `max(ligneNo) + 1` pour la rubrique
  concernee, ou `1` si aucune ligne n'existe. L'interface ne fournit jamais ce numero.
- Le commentaire libre est facultatif et persiste dans `element_paie.commentaire`. Le
  domaine et le service le normalisent (espaces de bord retires, valeur vide ou blanche
  convertie en `null`) et refusent un depassement de 500 caracteres a l'ecriture avec un
  message explicite. Une valeur historique plus longue reste lisible telle quelle : elle
  n'est ni tronquee ni perdue par une mise a jour de montant, et l'interface la signale
  en attendant qu'elle soit raccourcie. `modifierCommentaire` ne change que ce champ ; le
  resume d'audit `avant`/`apres` exclut toujours le texte du commentaire. Les lectures le
  transportent dans `ElementPaieDto` et l'interface l'affiche ou l'edite ligne par ligne
  dans la modale de detail.
- Les creations, modifications et suppressions sont transactionnelles et produisent
  exactement une entree d'audit `CREATION_ELEMENT_PAIE`, `MODIFICATION_ELEMENT_PAIE` ou
  `SUPPRESSION_ELEMENT_PAIE`. Un enregistrement en lot est atomique : un echec annule
  toutes les mutations et leurs entrees d'audit.
- `lister` retourne toutes les lignes d'une periode. `totaux` agrege les primes (gains
  hors salaire de base et hors heures supplementaires), les heures supplementaires, les
  jours d'absence et les avances **sur le perimetre calculable** : employes actifs non
  archives et rubriques actives, comme `PaieService` et `CalculateurBrut`. Les elements
  d'un employe suspendu, archive ou d'une rubrique inactive restent consultables mais ne
  sont pas comptes dans les totaux. `rubriques` retourne le referentiel actif. Aucun
  taux ni total n'est code dans le service ou dans l'interface.
- L'interface applique un format strict : un montant FCFA accepte des chiffres et des
  espaces de milliers, une quantite de jours accepte en plus une virgule decimale
  (1 ou 2 chiffres). Une saisie ambigue (`1.2.3`, `12,34,56`, `50.000`) est signalee
  dans la cellule et bloque l'enregistrement ; elle n'est jamais convertie ni traitee
  comme une suppression. Seul un champ vide (ou la valeur zero) supprime la ligne.
  Une cellule dont la rubrique est inactive est verrouillee et ne produit aucun delta
  d'apercu ; les totaux restent ceux du perimetre calculable.
- Pendant l'enregistrement, les cellules sont en lecture seule ; l'ecran ne recharge
  pas la grille tant que le lot n'est pas termine. F5, navigation, changement de
  periode, deconnexion et fermeture de fenetre sont bloques tant que le lot est en
  cours. Hors enregistrement, une action qui abandonnerait des modifications demande
  une confirmation explicite ; l'annulation conserve les valeurs en attente.

## 3. Regles d'arrondi

- Montants monetaires : `BigDecimal`, arrondi au franc avec `RoundingMode.HALF_UP`.
- Calculs intermediaires : echelle 4 (`ArrondiMonetaire.ECHELLE_CALCUL`).
- Base CFC : arrondi au millier inferieur (`RoundingMode.FLOOR`).
- IRPP et CAC : arrondi annuel, puis division mensuelle avec `HALF_UP`.
- Jamais de `double` ni de `float` pour un montant.

## 4. Source de verite des taux

En production, `JdbcReferentielRepository.charger(date)` lit :

- `parametre_paie` : taux salaries/patronaux, plafonds, assiettes, versions par
  `date_debut` / `date_fin` ;
- `bareme_irpp` : tranches versionnees ;
- `parametre_app` : CAC, abattements, seuil d'exoneration, jours ouvrables.

`ReferentielPaie.reference2026()` est **un repli et une fixture de test**, pas la source
de production. Pour changer un taux :

1. ajouter une nouvelle ligne versionnee (`date_debut`) dans le seeder ou une migration ;
2. ne jamais modifier une ligne historique ;
3. ajouter ou mettre a jour un cas de reference dans les tests ;
4. mettre a jour ce document.

**Administration des versions (#35)**

L'ecran « Paramètres » (`ReferentielPaieService`) liste les versions avec leur date
d'effet, leur intervalle derive de la version suivante et leur statut (applicable, a
venir, historique). Il n'edite jamais une version existante : la seule ecriture est la
creation d'une **nouvelle version datee**, reservee a un administrateur actif revalide
en base. La date d'effet doit etre posterieure ou egale a aujourd'hui et strictement
posterieure a la derniere version. Les codes de parametres sont repris exactement de la
version source, les taux sont compris entre 0 et 1, les plafonds sont des montants
entiers positifs, et les tranches IRPP doivent etre contigues, sans trou ni
chevauchement, avec une derniere tranche ouverte. L'insertion et l'unique entree
d'audit `CREATION_VERSION_REFERENTIEL` partagent la meme transaction ; un echec laisse
la base inchangee.

Seul le plafond de `CNPS_PENSION` est applique par le moteur : il plafonne la base CNPS
commune a la pension, aux prestations familiales et aux accidents du travail. Les autres
parametres ne portent pas de plafond, meme lorsque leur assiette est
`BRUT_PLAFONNE` ; l'ecran desactive leur champ et le service refuse une valeur non
utilisee. Un plafond saisi mais invalide (par exemple `12,5` ou `-5`) bloque
l'enregistrement au lieu d'etre ignore.

La date de fin d'une version est derivee de la date de debut de la suivante : aucune
ligne historique n'est mise a jour. Si une migration a pose une `date_fin` explicite
anterieure a la version suivante, l'intervalle non couvert est signale comme une erreur
explicite ; le chargement d'une date sans version ne bascule plus silencieusement sur
`ReferentielPaie.reference2026()`. Les bulletins deja calcules restent figes et un
recalcul d'une periode anterieure continue de charger la version applicable a sa date.
Les parametres de `parametre_app` (CAC, abattements, seuil d'exoneration, jours
ouvrables) ne sont pas versionnes : ils sont affiches en lecture seule et restent
administres par migration. Les comptables consultent les versions en lecture seule ;
la creation d'une version leur est refusee et auditee.

## 5. Cas de reference

| Cas | Entree | Resultat attendu |
|---|---|---|
| T7 | Brut 300 000, aucun element | Net 267 269 ; cout employeur 346 350. |
| T8 | Brut 900 000 | Base CNPS 750 000 ; CNPS 31 500 ; CFC 9 000 ; cout 1 022 250. |
| T9 | Base annuelle 2 500 000 | IRPP annuel 275 000 ; CAC annuel 27 500 ; total mensuel 25 208. |
| T10 | Brut 300 000, absence 2 jours | Brut 270 000 ; deduction 30 000. |
| T11 | Brut 300 000, 8 heures a 1 500 | Brut 312 000 ; ligne HEURE_SUP 12 000. |
| T12 | Brut 300 000, avance 50 000 | Net avant avances 267 269 ; net a payer 217 269. |
| T12b | Avance 300 000 | `RegleMetierException` (avance > net). |

Le detail du cas T7 :

```text
brut                 300 000
CNPS salarie          12 600   (4,20 %)
CFC salarie            3 000   (1,00 %)
base IRPP annuelle 1 868 800   (300 000 x 12 x 0,70 - 12 600 x 12 - 500 000)
IRPP annuel          186 880
CAC annuel            18 688
IRPP mensuel          15 573
CAC mensuel            1 558
net a payer          267 269
cotisations patronales 46 350  (12 600 + 21 000 + 5 250 + 4 500 + 3 000)
cout employeur       346 350
```

Le parcours complet de paie mensuelle (trois employes, primes multiples, absence, avance,
validation, cloture, PDF, Excel et audit) est decrit dans
[`recipes/scenario-paie-mensuelle.md`](recipes/scenario-paie-mensuelle.md). Il reutilise
T7 et T8 sans modifier leurs valeurs de reference.

## 6. Pieges a eviter

- Ne pas coder un taux, un plafond ou une borne en dur dans un calculateur.
- Ne pas modifier les resultats de reference sans specification explicite.
- Ne pas oublier que l'AT et le FNE ne sont pas plafonnes comme la pension CNPS.
- Ne pas arrondir la base IRPP au millier : le cas T7 exige la base exacte.
- Ne pas stocker un montant decimal en base : les colonnes sont des entiers FCFA.
- Ne pas exposer les entites de persistance dans l'UI : passer par les DTO.
- Ne pas affaiblir un test pour faire passer un calcul.

## 7. Invariants Employe et Contrat

Les constructeurs du domaine refusent une fiche incoherente ; les services ne doivent
jamais compter sur une couche superieure pour rattraper une saisie invalide.

**Employe**

- `matricule`, `nom` et `prenom` sont obligatoires, refuses s'ils sont vides, et
  normalises par `trim()`.
- `dateEmbauche` est obligatoire.
- `nombreEnfants` est superieur ou egal a zero.
- Un `statut` nul est interprete comme `ACTIF`.
- `estActif()` est vrai seulement si le statut vaut `ACTIF` et que la fiche n'est pas
  archivee ; `archiver()` force le statut `SORTI` et le drapeau `archive`.
- Les champs administratifs facultatifs (`dateNaissance`, `sexe`, `situationFamiliale`,
  `adresse`, `telephone`, `email`, `numCnps`, `numContribuable`, `banque`, `numCompte`)
  sont conserves tels quels et peuvent rester nuls.

**Contrat**

- `employeId`, `type`, `dateDebut` et `salaireBase` sont obligatoires.
- `salaireBase` est strictement positif, arrondi au franc avec `HALF_UP` ; un montant
  qui s'arrondit a zero FCFA est refuse.
- `dateFin` est obligatoire pour un CDD ; elle reste facultative pour un CDI et un stage.
- `dateFin` ne peut jamais preceder `dateDebut` ; une fin le meme jour que le debut est
  autorisee (contrat d'un jour).
- `estActifPour(date)` est vrai seulement si le contrat est actif et si
  `dateDebut <= date <= dateFin`. Les deux bornes sont incluses ; une `dateFin` absente
  signifie un contrat sans terme.
- Un employe a au plus un contrat actif (`actif = 1`), garanti par l'index partiel
  `ux_contrat_actif`. Le contrat actif est le contrat courant, sans notion de date ; il
  est lu par `findActif`.
- Le contrat en vigueur a une date est celui qui verifie
  `dateDebut <= date <= dateFin` (bornes incluses, `dateFin` absente = sans terme), que
  son drapeau `actif` soit vrai ou faux. Il est lu par `findEnVigueurPour` : la paie
  d'une periode historique retrouve donc un contrat cloture.
- `cloturer` fixe `actif = 0` et `dateFin`. La date de fin ne peut pas preceder le debut,
  une double cloture est refusee et la ligne reste dans l'historique. Un contrat cloture
  n'est plus modifiable : `save` ne le rouvre pas et ne sert jamais a le cloturer.

**Gestion applicative des contrats (`ContratService`)**

- Toute lecture ou mutation revalide la session : un compte expire, desactive, dont le
  role a change ou dont le mot de passe a ete reinitialise est refuse et audite.
- `creer` n'accepte un contrat que si aucun contrat n'est actif. Il refuse tout
  chevauchement de dates avec l'historique, un CDD sans date de fin, un salaire nul ou
  negatif et une date de debut posterieure a aujourd'hui. La date de fin d'un CDD peut
  etre future : c'est le terme prevu du contrat, pas une cloture.
- `changer` remplace le contrat actif sans l'ecraser : il cloture l'ancien la veille du
  nouveau depart, puis cree le suivant dans la meme transaction `BEGIN IMMEDIATE`. Un
  echec annule la cloture et laisse le contrat actif inchange. La date de debut du
  nouveau contrat doit etre strictement posterieure a celle du contrat actif et ne peut
  pas depasser aujourd'hui.
- `cloturer` exige une date de fin posterieure ou egale au debut, non posterieure a
  aujourd'hui, refuse une double cloture et conserve la ligne dans l'historique.
- La gestion des contrats est ouverte aux profils `ADMIN` et `COMPTABLE` authentifies ;
  l'archivage de la fiche employe reste reserve a un administrateur actif.
- Chaque mutation ecrit exactement une entree `CREATION_CONTRAT`, `CHANGEMENT_CONTRAT`
  ou `CLOTURE_CONTRAT` dans la meme transaction, avec les resumes avant/apres, sans
  secret. L'historique du dossier est trie du contrat le plus recent au plus ancien.

## 8. Cycle de vie d'une periode

Une periode nait en `BROUILLON` ; `PeriodePaieService.courante()` cree celle du mois
courant si elle n'existe pas. Les transitions sont definies dans `StatutPeriode` et non
dans le service.

| Statut courant | Statut cible | Role requis | Effet |
|---|---|---|---|
| `BROUILLON` | `CALCULEE` | authentifie | Calcule et fige les bulletins. |
| `CALCULEE` | `CALCULEE` | authentifie | Recalcul : remplace les bulletins de la periode. |
| `CALCULEE` | `BROUILLON` | authentifie | Corrige les saisies : les bulletins restent en base jusqu'au prochain calcul. |
| `CALCULEE` | `VALIDEE` | `ADMIN` | Valide la paie et persiste `valide_par`. |
| `VALIDEE` | `CLOTUREE` | `ADMIN` | Cloture la periode ; statut terminal. |
| `CLOTUREE` | aucun | - | Aucune transition, aucun recalcul. |

Regles associees :

- Toute autre transition est refusee (`DonneesInvalidesException`), y compris
  `BROUILLON -> VALIDEE`, `VALIDEE -> BROUILLON` et toute sortie de `CLOTUREE`.
- Un `COMPTABLE` peut calculer, recalculer et remettre en brouillon ; seul un `ADMIN`
  peut valider ou cloturer (`AccesRefuseException`).
- Un calcul est bloque si un employe actif n'a pas de contrat en vigueur a la date de
  fin de periode, si aucun employe n'est actif, si le referentiel de paie est
  indisponible ou si des elements sont refuses par `ValidateurElementsPaie`. Les
  alertes administratives (CNPS manquant, fin de contrat proche, salaire sous le SMIG
  configure) ne bloquent pas le calcul. Le SMIG est facultatif : il est lu dans
  `parametre_app` sous la cle `SMIG_MENSUEL` (FCFA) et n'ajoute un avertissement que si
  la cle existe.
- La validation exige une periode `CALCULEE`, un administrateur actif revalide en base,
  aucun blocage et toutes les variances significatives marquees revues. Le recu affiche
  le brut, les retenues, le net, le cout employeur, l'effectif, la date de paiement
  (fin de periode) et le cutoff (cinq jours avant la fin).
- Chaque transition reussie ecrit exactement une entree `CHANGEMENT_STATUT_PERIODE`
  dans `journal_audit`, avec le statut avant, le statut apres et l'utilisateur.
- Le calcul passe par le meme chemin de cycle de vie : `PaieService` demande la
  transition vers `CALCULEE`, ce qui controle le role et journalise une seule fois.
  Un recalcul `CALCULEE -> CALCULEE` est donc autorise et audite, sans doublon.
- `valide_par` est renseigne lors de la validation et conserve a la cloture.
- Une periode `VALIDEE` ou `CLOTUREE` n'accepte plus de calcul ; une periode `CLOTUREE`
  est terminale. La reouverture et la regularisation d'une periode cloturee sont hors
  perimetre de ce cycle.

## 9. Comptes et habilitations

- `utilisateur.login` est obligatoire et unique, comme le matricule d'un employe.
- `nom_complet` et le mot de passe sont obligatoires a la creation ; le role vaut
  `ADMIN` ou `COMPTABLE`. Le mot de passe en clair n'est jamais stocke, retourne,
  journalise ni expose par un DTO ; seul son hash BCrypt est persiste.
- Seul un administrateur actif peut creer, consulter, modifier, changer le role,
  activer/desactiver ou reinitialiser un compte. Pour chaque mutation de compte, le
  compte acteur est relu en base dans la transaction : une session dont le compte a ete
  desactive ou retrograde est refusee.
- Un non-administrateur ne peut pas modifier son propre role : toute tentative
  d'escalade est refusee avant lecture de la cible.
- Les mutations ne touchent que les colonnes visees (identite, role, activation ou
  hash/tentatives/verrouillage) et sont atomiques avec leur entree d'audit. Un echec
  d'audit annule la mutation.
- Le dernier administrateur actif ne peut etre ni desactive ni retrograde : une mise a
  jour conditionnelle atomique empeche deux operations concurrentes de laisser zero
  administrateur.
- Les ecritures d'etat de connexion (tentatives, verrouillage, derniere connexion) ne
  touchent que ces colonnes et sont conditionnees a un compte actif : une connexion en
  cours ne peut pas reactiver un compte desactive.
- Chaque mutation effective de compte produit exactement une entree d'audit :
  creation, modification, changement de role, activation, desactivation et
  reinitialisation de mot de passe. L'audit ne contient jamais de mot de passe en clair
  ni de hash.
- **Politique de mot de passe** : au moins 12 points de code Unicode, une majuscule, une
  minuscule, un chiffre et un caractere special, pour un maximum de 72 octets UTF-8
  (limite BCrypt). Un espace, un espace insecable, un caractere de controle ou de format
  n'est jamais un caractere special. Elle s'applique a la creation et a la
  reinitialisation ; un refus leve `MotDePasseInvalideException` et ne journalise jamais
  le secret.
- **Expiration de session** : une session expire au plus tard 8 heures apres son
  ouverture ; une expiration explicite au-dela de cette borne est refusee. Une operation
  sensible revalide en base la session, le compte actif, le role courant et l'absence de
  reinitialisation du mot de passe depuis l'ouverture. Un role modifie invalide la
  session. Le role porte par `Session` n'est qu'un affichage et ne doit jamais autoriser
  une operation.
- **Lectures protegees** : les periodes, bulletins, etats de paie et listes d'employes
  exigent une session revalidee, y compris pour `courante()`, `trouver()`,
  `bulletinsPeriode()`, `etatPeriode()`, `listerActifs()` et `rechercher()`.
- **Calcul atomique** : le calcul d'une periode s'execute entierement dans une
  transaction `BEGIN IMMEDIATE` : relecture du statut, revalidation de la session,
  remplacement des bulletins, changement de statut et audit. Si une etape echoue, aucun
  bulletin n'est remplace et le statut reste inchange.
- **Connexion atomique** : les echecs incrementent un compteur en base sous condition du
  hash verifie et d'un compte actif ; cinq echecs verrouillent le compte quinze minutes.
  Une connexion reussie relit le compte dans la transaction finale et construit la
  session avec le role, le hash et l'activation frais. Un echec calcule avant une
  reinitialisation ne peut donc pas reverrouiller le compte, et une connexion en cours
  avec un ancien hash ou un compte desactive echoue. Un login inconnu produit une entree
  `ECHEC_CONNEXION` generique, sans divulguer son existence.
- **Comptes initiaux** : aucun mot de passe par defaut n'est embarque. Les comptes
  `admin` et `comptable` ne sont crees que si `PAIE237_ADMIN_PASSWORD` et/ou
  `PAIE237_COMPTABLE_PASSWORD` sont fournis au premier demarrage ; ces valeurs doivent
  respecter la politique et etre remplacees avant toute production. Une base existante
  qui contient encore les anciens mots de passe `Admin@237` ou `Comptable@237` est
  migree : le compte est reinitialise si un nouveau mot de passe est fourni, sinon il est
  desactive et l'operation est auditee. Si aucun administrateur actif ne reste apres
  migration, definir `PAIE237_ADMIN_PASSWORD` puis redemarrer pour reactiver et
  reinitialiser `admin`.
- Le journal d'audit enregistre les connexions, les echecs, les expirations et refus de
  session, les calculs et toutes les mutations sensibles, sans secret.
- Le journal d'audit est consultable en lecture seule par un administrateur actif. Les
  filtres portent sur l'utilisateur (identifiant ou login), l'action, l'entite et son
  identifiant, ainsi que sur une plage de dates inclusive. La pagination est bornee
  (1 a 200 lignes, 50 par defaut) et le tri est deterministe : horodatage decroissant,
  puis identifiant decroissant. Un filtre sans correspondance retourne une liste vide.
- Aucune operation de mise a jour ou de suppression n'est exposee par le port de
  consultation : le journal reste en insertion seule, garde par les declencheurs SQLite.
  Le DTO de consultation ne transporte ni mot de passe ni hash.
