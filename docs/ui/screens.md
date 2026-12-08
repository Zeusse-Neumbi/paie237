# Ecrans PAIE 237

Chaque fiche decrit : objectif, reference de la maquette, layout, composants,
donnees, actions, etats et criteres d'acceptation. Les captures sont dans
`design/reference/`.

## Shell global

- Sidebar 236 px navy, top bar 76 px surface, contenu `page`.
- Sidebar : marque PAIE 237, societe, navigation (Tableau de bord, Employes,
  Elements de paie, Calcul de la paie, Etat des paies, Fiches de paie,
  Maintenance, Parametres), footer, deconnexion.
- Top bar : titre de l'ecran, selecteur de periode, cloche + badge, utilisateur
  (nom, role).
- Le selecteur de periode est global et toujours visible. Changer de periode
  avec des modifications non enregistrees affiche une confirmation.
- Le footer affiche "Derniere mise a jour" et "Donnees de demonstration ·
  FCFA (XAF)" une seule fois. Le marqueur de demonstration est lu en base
  (`DEMO_FIXTURE_VERSION`), pas dans l'environnement.
- La session et le role viennent de `Session` ; aucun selecteur de role.
- Le shell et le tableau de bord revalident la session via `SessionService` et
  reviennent a la connexion si elle expire ou si le compte est desactive (#37).

## Etats transverses

| Etat | Regle |
|---|---|
| Vide | Icone, titre, texte, action primaire ; remplace le tableau. `EmptyState.Variante.VIDE`. |
| Aucun resultat | "Aucun ... ne correspond a ces filtres." + "Reinitialiser". `EmptyState.Variante.AUCUN_RESULTAT`. |
| Chargement | Squelettes de lignes/cartes ; pas de spinner plein ecran. |
| Erreur | Langage clair, cause, action, "Reessayer" ; saisie preservee. `EmptyState.Variante.ERREUR`. |
| Permission | Icone verrou, "Acces reserve aux administrateurs." `Banner.Variante.PERMISSION` ou `EmptyState.Variante.PERMISSION`. |
| Desactive | Opacite 45 %, curseur par defaut, tooltip explicite. |
| Focus | Anneau 2 px, contraste 3:1, jamais supprime. |

---

## 1. Connexion

**Reference** : page 1.

**Objectif** : ouvrir une session et charger le role depuis le compte.

**Layout** : fond navy `#0B2447`, carte blanche 520 px centree, rayon 16,
padding 40. Marque 56 px orange, titre "PAIE 237", sous-titre "Connectez-vous a
votre espace de gestion." Champs Identifiant et Mot de passe (avec afficher /
masquer), bouton "Se connecter →" pleine largeur, zone d'erreur au-dessus.
Bas de page : "Vos donnees de paie restent confidentielles." Footer gauche
"La paie, en toute serenite." droite "Concu pour les PME du Cameroun."

**Donnees** : email + mot de passe ; `AuthentificationService.connecter`.

**Actions** : Entree soumet, focus initial sur Identifiant, erreur affichee sans
stack trace, mot de passe vide apres echec.

**Etats** : defaut, chargement (bouton desactive), erreur, focus.

**Acceptation**

- [ ] Aucun selecteur de profil.
- [ ] Entree soumet ; Tab suit Identifiant -> Mot de passe -> bouton.
- [ ] Contraste AA ; focus visible.
- [ ] Erreur en langage clair, mot de passe efface.
- [ ] 1440x1024 et 1280x800.

**Implementation #60** : carte centree, champs avec libelles associes, bascule
afficher/masquer, bandeau d'erreur, bouton desactive pendant la connexion et
soumission par Entree. Aucun identifiant de demonstration n'est affiche ; le role
affiche dans le shell vient de la session chargee en base.

---

## 2. Tableau de bord

**Reference** : page 2.

**Objectif** : repondre en 5 secondes : periode, effectif, masse salariale,
retenues, net, alertes, prochaine action.

**Layout**

1. Eyebrow "VOTRE ESPACE DE TRAVAIL" ; titre "Bonjour {prenom}," ; sous-titre
   "Voici l'essentiel de votre paie de {mois}." ; CTA "Calculer la paie →".
2. 4 cartes KPI : Employes (effectif actif, "39 actifs · 3 suspendus"), Masse
   salariale brute (`totalBrut` calcule de la periode), Total des retenues
   (`totalRetenues`), Net a payer (`totalNet`, accent). Aucune valeur en dur.
3. Ligne 2 : graphique 6 mois (2/3), alertes recentes (1/3) avec 3 lignes max
   + "Tout voir".
4. Ligne 3 : "Votre cycle de paie" (Novembre 2026) + 3 etapes avec "Ouvrir →".
5. Footer : derniere mise a jour + mention demonstration.

**Donnees** : `TableauBordService` agrege `EmployeService`, les bulletins figes
et les periodes ; `PeriodePaieService.lister` alimente le selecteur global. Si la
periode n'est pas calculee, afficher "A calculer", pas des zeros.

**Implementation #60** : shell avec sidebar, barre haute et zone de contenu ;
periodes reelles dans le selecteur ; KPI, graphique six mois, alertes et cycle
issus de `TableauBordService`. Toutes les routes du shell sont livrees : aucun
ecran « a venir » ni donnee simulee. Etats chargement, erreur, periode absente
et aucune alerte couverts.

**Actions** : changer de periode, ouvrir les alertes, ouvrir une etape du cycle,
calculer.

**Etats** : pas de periode, non calcule, chargement, erreur, aucune alerte.

**Acceptation**

- [ ] Les 4 KPI viennent des services, jamais de constantes.
- [ ] Le graphique a 6 points reels ou un etat vide explicite.
- [ ] Les alertes sont calculees et cliquables.
- [ ] "Calculer la paie" visible ; blockers listes avant.
- [ ] Aucun total en dur.
- [ ] 1440x1024 et 1280x800.

---

## 3. Employes

**Reference** : page 3.

**Objectif** : trouver, comparer et ouvrir un dossier employe.

**Layout** : titre "Vos employes", sous-titre, CTA "+ Ajouter un employe".
Barre d'outils : recherche 320 px, filtre Service, filtre Statut, compteur
"42 employes" a droite. Table : Employe (nom + matricule), Service, Contrat,
Brut (FCFA), Statut (badge), Action ("Voir →"). Lignes 48 px, en-tete fixe.
Footer : compteur + "Faites defiler..." + densite.

**Donnees** : `EmployeService.listerActifs/rechercher`, contrats, brut du mois.
Filtres service/statut ; 42 employes.

**Actions** : rechercher, filtrer, reinitialiser, ouvrir le dossier, ajouter,
archiver (admin, confirmation), changer la densite.

**Etats** : aucun resultat, vide, chargement, erreur.

**Implementation #22** : liste branchee sur `EmployeService.rechercher(terme, statut,
service, session)` et sur les bulletins figes de la periode pour la colonne Brut. La
recherche est temporisee (250 ms), les filtres Service et Statut sont alimentes par les
contrats reels, le compteur et la reinitialisation sont visibles. La table virtualise
42 lignes de 48 px, garde son en-tete fixe, expose les libelles accessibles et remplace
le corps par des squelettes, un etat vide, un etat sans resultat ou une erreur avec
« Reessayer ». La hauteur utile s'adapte a 1440x1024 et 1280x800. Le dossier s'ouvre
dans un panneau lateral de 480 px ; la creation et la modification passent par
`ModalOverlay` et `FormulaireEmploye`, sans `Dialog` natif.

**Acceptation**

- [ ] Premiere colonne = nom lisible, pas un ID.
- [ ] Montants a droite ; statut avec texte + couleur.
- [ ] Recherche et filtres visibles ; compteur ; reinitialisation.
- [ ] Dossier en panneau lateral (ou page avec shell).
- [ ] 1440x1024 et 1280x800.

---

## 4. Dossier employe

**Reference** : pages 53-95.

**Objectif** : consulter et modifier le dossier sans perdre le contexte de la
liste.

**Layout** : panneau lateral 480 px (ou page avec shell). Header "Dossier
employe" + fermer ; sous-titre. Sections :

1. Informations personnelles : nom, matricule, email, telephone, date de
   naissance, enfants.
2. Contrat et remuneration : service, type, **salaire de base**, date d'entree,
   date de fin, poste.
3. Coordonnees de paie : CNPS, numero contribuable, banque/RIB (lecture seule si
   non implemente).
4. Fiche de paie du mois : brut, net, "Voir la fiche →" ; etat "Ce dossier
   debute en decembre" si aucun bulletin.

Footer sticky : "Enregistrer les modifications" + "Annuler" ; garde des
modifications non enregistrees.

**Donnees** : `Employe`, `Contrat`, bulletin du mois. Le **brut du mois** est
calcule et en lecture seule ; le **salaire de base** est contractuel et editable.

**Actions** : enregistrer, annuler, voir la fiche, fermer.

**Etats** : creation, modification, aucune fiche, chargement, erreur, dirty.

**Implementation #22** : le dossier est livre en lecture seule dans le panneau lateral
(identite, contact, CNPS, situation familiale, adresse, banque et compte). Le contrat
courant est resume en lecture seule ; la creation, la modification et l'historique des
contrats restent dans #23, signale explicitement dans le panneau. L'edition de la fiche
ouvre `ModalOverlay` avec validation inline et messages metier, afin de conserver un
seul modele d'edition. L'archivage est reserve a un administrateur actif et demande une
confirmation nommant la consequence.

**Implementation #23** : le dossier affiche le contrat actif (type, service, poste,
salaire de base, dates, categorie) puis l'historique complet des contrats avec, pour
chaque ligne, le type, la periode, le salaire et le badge Actif/Clôturé. L'historique
est charge par `ContratService` avec un etat de chargement ; une erreur affiche un
bandeau muni de l'action « Réessayer », qui recharge le meme dossier. Les actions de
contrat sont placees en tete de section pour rester visibles des l'ouverture a
1280x800. Le bouton « Nouveau contrat » ouvre `ModalOverlay` et `FormulaireContrat` :
type CDI/CDD/Stage, date de debut, date de fin obligatoire pour un CDD et sans terme
sinon, salaire en FCFA, poste et service. Les erreurs de date, de salaire et de
chevauchement sont affichees dans le champ ou le bandeau, sans effacer la saisie. Une
date de debut posterieure a aujourd'hui est refusee ; une date de fin de CDD peut etre
future, mais une cloture ne peut pas etre posterieure a aujourd'hui. En presence d'un
contrat actif, le formulaire annonce la date de clôture de l'ancien contrat et le
changement est atomique : l'ancien reste dans l'historique. « Clôturer le contrat »
ouvre une confirmation destructive avec date de fin, consequence nommee et audit ;
aucun `Dialog` natif n'est utilise. La session expiree renvoie a la connexion et le
panneau se ferme.

**Acceptation**

- [ ] Salaire de base et brut du mois sont deux champs distincts.
- [ ] Aucun champ editable sans service de mise a jour.
- [ ] Validation inline ; saisie preservee en erreur.
- [ ] 1440x1024 et 1280x800.

---

## 5. Elements de paie

**Reference** : page 4.

**Objectif** : saisir les variables du mois avant le calcul.

**Layout** : titre "Elements de paie", CTA "Enregistrer la saisie". Bandeau
"Periode ouverte : 1 – 30 novembre 2026. Montants en FCFA, absences en jours."
Carte "Variables mensuelles" + "+ Ajouter un element". Table editable :
Employe (nom + matricule), Primes, Heures sup., Absences (j), Avances, Action
(Modifier). Lignes 48 px, champs 40 px. Footer totaux : primes, HS, avances +
"Passer au calcul →". Filtre/recherche sur les 42 employes.

**Donnees** : `ElementPaieService` (E2), periode ouverte, rubriques. Totaux
calcules a partir des lignes.

**Actions** : editer une cellule, enregistrer, ajouter, modifier (commentaire/
historique), filtrer, passer au calcul.

**Etats** : periode figee (lecture seule + message), vide, chargement, erreur,
dirty, validation.

**Acceptation**

- [ ] Un seul modele d'edition (inline + enregistrement explicite) ; pas de
      doublon avec une modale qui reprend les memes champs.
- [ ] Totaux corrects et compteur.
- [ ] Recherche/filtre sur les 42 employes.
- [ ] Periode figee non editable.
- [ ] 1440x1024 et 1280x800.

**Implementation #28** : la grille est branchee sur `ElementPaieService`, qui revalide la
session et ne lit que le domaine. Les quatre colonnes Primes, Heures sup., Absences (j)
et Avances sont les seules cellules editables : une cellule vide cree la ligne au premier
enregistrement, une valeur nulle ou vide la supprime, et le bouton « Enregistrer la
saisie » (ou Ctrl+S) envoie tout le lot dans une transaction. Aucune modification n'est
ecrite avant cet enregistrement ni pendant la frappe. Le detail d'une ligne ouvre une
modale avec le resume, un commentaire editable pour chaque ligne persistee et
l'historique d'audit ; il ne reprend jamais les champs de la grille. Le commentaire
accepte une valeur vide (normalisee a `null`), affiche une erreur inline au-dela de 500
caracteres et passe en lecture seule sur une periode figee. Un commentaire historique
plus long que 500 caracteres reste affiche en entier avec un avertissement explicite :
il n'est jamais tronque et son enregistrement est bloque tant qu'il n'a pas ete
raccourci. Une ligne encore en attente n'expose pas de commentaire editable. Le bouton
« Details » et la modale suivent l'etat visible du lot : creations et modifications
en attente incluses, suppressions en attente exclues, lignes persistees inchangees
conservees. L'historique ne porte que sur les lignes persistees ; une ligne encore
en attente l'indique explicitement.

La recherche et le filtre portent sur tous les employes non archives fournis par
`EmployeService.lister`, y compris les suspendus, marques par un badge. Le compteur, le
filtre « Avec elements » et le pied de table comptent toutes les lignes persistees
(y compris les rubriques hors colonnes comme les indemnites) et les modifications en
attente. Les totaux restent ceux de la periode sur le perimetre calculable : employes
actifs non archives et rubriques actives, comme le moteur ; leur libelle le precise. Les avertissements sont calcules : modifications non enregistrees, employes
suspendus avec des elements, cellules verrouillees par plusieurs lignes ou un montant
d'absence explicite, rubriques absentes du referentiel.

Le statut de la periode est relu par `ElementPaieService.periode` a l'ouverture et juste
avant l'enregistrement. Une periode non `BROUILLON` affiche un bandeau de lecture seule,
des cellules non editables et un bouton d'ajout desactive ; le service refuse de toute
facon l'ecriture. Les etats chargement, vide, aucun resultat et erreur avec « Reessayer »
sont couverts. La hauteur de table s'adapte a 1440x1024 et 1280x800 ; quand un
avertissement s'affiche a 1280x800, le pied de table est masque pour garder les totaux
visibles.

Le format de saisie est strict : montant FCFA avec chiffres et espaces de milliers,
quantite de jours avec au plus une virgule decimale. Une saisie ambigue est bordee en
rouge, porte un message accessible et bloque « Enregistrer la saisie » ; elle ne modifie
jamais la valeur precedente et n'est jamais confondue avec un champ vide, seul cas de
suppression explicite. Une rubrique inactive verrouille sa cellule et ne produit aucun
delta dans l'apercu ; une ligne uniquement en attente de suppression sort du compteur et
du filtre « Avec elements ».

Pendant l'enregistrement, les cellules passent en lecture seule et la grille n'est pas
rechargee avant la fin du lot. La garde expose aussi un etat occupe : F5, navigation,
changement de periode, deconnexion et fermeture de fenetre sont bloques par un message
« Enregistrement en cours » tant que le lot n'est pas termine. Hors enregistrement, ces
actions demandent « Quitter sans enregistrer » si des modifications sont en attente ;
« Rester sur la saisie » conserve les valeurs. Le commentaire est enregistre par
`ElementPaieService.modifierCommentaire`, une mutation auditee sans recopier son texte ;
il est relu avec la ligne et affiche dans la modale, sans champ fictif.

**Donnees de demonstration** : la fixture s'arrete en novembre 2026 `CALCULEE`, donc
l'ecran est en lecture seule sur cette periode. Pour saisir des elements en mode demo,
creer d'abord une periode brouillon avec `PeriodePaieService.courante(session)` (le mois
courant, par exemple decembre 2026) ou via le selecteur global s'il la propose, puis
ouvrir « Elements de paie ». Les captures de revue se generent avec
`ElementsCaptureApp` sur une base temporaire ; elles ne sont jamais versionnees.

---

## 6. Calcul de la paie

**Reference** : pages 5 et 22.

**Objectif** : controler, calculer, puis valider ; rien d'irreversible sans
consequence explicite.

**Layout**

- Titre "Preparez votre paie de novembre", sous-titre, badge "A calculer".
- Stepper 3 etapes : Preparation, Calcul, Validation.
- Carte "Controles avant calcul" : 42 employes (39 actifs eligibles), elements
  saisis, parametres, alertes + "Consulter les alertes →".
- Carte navy "La paie du mois" : 39 employes eligibles, devise FCFA, blockers
  listes, CTA "Lancer le calcul →".
- Bandeau "Un calcul indicatif, a controler avant validation."
- Resultat : "Le calcul de la paie est termine", bandeau succes, 3 KPI
  (brut/retenues/net), "Repartition des montants", "Et maintenant ?", boutons
  "Recalculer", "Consulter les alertes", "Valider la paie".

**Donnees** : `PaieService.calculerPeriode`, `EtatPaieDto`, avertissements.

**Actions** : consulter les alertes, calculer (Task, progression, annulation),
recalculer, valider (E7.7), retour aux elements.

**Etats** : blockers, calcul en cours, succes, erreur, periode deja calculee,
periode validee.

**Acceptation**

- [ ] Un blocker empeche le calcul ; un warning ne l'empeche pas.
- [ ] Progression visible ; interface non bloquee.
- [ ] Aucun total en dur ; tout vient du moteur.
- [ ] 1440x1024 et 1280x800.

**Implementation #62** : l'ecran charge `ControlePaieService.controler` avant le calcul.
Les blocages (aucun employe actif, periode fermee, employe sans contrat en vigueur,
elements refuses par `ValidateurElementsPaie`) sont listes dans la carte navy avec la
personne, la cause et la correction ; les avertissements (CNPS manquant, fin de contrat
a 30 jours, salaire sous le SMIG si `SMIG_MENSUEL` est configure) restent consultables
sans bloquer le bouton. Le calcul tourne dans un `Task` JavaFX : `PaieService` signale
un `ProgressionCalculDto` par bulletin, l'annulation est cooperative et laisse les
bulletins et le statut inchanges. Le resultat affiche les KPI, la repartition, le recu
d'approbation et les trois principaux ecarts ; le recalcul est possible tant que la
periode reste `CALCULEE`. Apres `VALIDEE` ou `CLOTUREE`, l'ecran passe en lecture seule,
ne propose aucune reouverture et le CTA « Voir les fiches » ouvre les documents reels
de la periode (#32). La progression utilise les tokens du design system et se replie en
deux colonnes a 1280x800.

---

## 7. Etat des paies

**Reference** : pages 6 et 43.

**Objectif** : relire le resultat, comprendre les ecarts, valider la paie.

**Layout** : titre "Etat des paies", sous-titre, "Exporter ⌄", chip de statut,
bouton "Valider". Carte periode "NOVEMBRE 2026 · 42 employes · 39 bulletins · FCFA (XAF)".
Table : Employe, Service, Brut, Retenues, Net a payer, Fiche ("Voir →").
Vue "Variance" (vs octobre) : tri par ecart, explication, "revu". Barre de
totaux navy : effectif, brut, retenues, net, cout employeur.

**Donnees** : `PaieService.etatPeriode`, `bulletinsPeriode`, periode precedente.

**Actions** : exporter (PDF/Excel), valider, voir la fiche, marquer un ecart
revu, changer de periode.

**Etats** : non calcule ("Calculez d'abord la paie"), calcule, valide, vide,
chargement, erreur.

**Acceptation**

- [ ] La validation est un recu : brut, net, cout employeur, effectif, date de
      paiement, cutoff, variances non revues.
- [ ] Seul un ADMIN valide ; sinon message clair.
- [ ] Apres validation : lecture seule.
- [ ] Aucune action "Valider" avec un blocker.
- [ ] 1440x1024 et 1280x800.

**Implementation #62** : la table vient des bulletins figes (`EtatPaieService`), avec
recherche, filtre de service, compteur et reinitialisation. La vue Variance classe les
ecarts par montant absolu, explique les causes en langage clair (prime, heures
supplementaires, absence, avance, nouvel employe, bulletin supprime) et permet de
marquer chaque ecart revu ; le marquage est invalide si le montant change apres un
recalcul. Les totaux viennent de `EtatPaieDto`. La validation ouvre le recu
`ApprovalReceipt` : brut, retenues, net, cout employeur, effectif, date de paiement
(fin de periode) et cutoff (date de fin moins cinq jours). Les retenues de chaque ligne
utilisent le total canonique `Bulletin.totalRetenues()`, sans recompter la CFC deja
incluse dans les cotisations salariales. Le bouton est desactive pour un comptable et un
bandeau explique l'acces reserve ; un compte administrateur est revalide en base au
moment de confirmer. Toute variance non revue bloque la validation. Apres validation ou
cloture, l'ecran est en lecture seule et affiche le recu valide : la validation marque
la periode `VALIDEE`, la cloture `CLOTUREE` reste une etape distincte. Aucune reouverture
ni regularisation n'est proposee. L'export ouvre la route `FICHES`, ou les PDF et
classeurs Excel reels sont prepares et telecharges ; aucun fichier n'est simule depuis
cet ecran. Les etats vide, chargement, erreur,
non calcule, calcule et lecture seule sont couverts. Les captures 1440x1024 et 1280x800
sont produites par `scripts/ui-snapshots.sh`.

---

## 8. Fiches de paie

**Reference** : page 7 et pages 96-137.

**Objectif** : consulter et editer les bulletins individuels.

**Layout** : titre "Fiches de paie", CTA "Editer les 39 fiches". Master-detail :
liste 320 px (nom, matricule, periode) + apercu du bulletin. Bulletin : en-tete
PAIE 237 + societe + "BULLETIN DE PAIE" + periode ; identite ; lignes avec base,
gains, retenues : salaire de base, primes, HS, absences, CNPS 4,20 %, CFC 1,00 %,
IRPP, CAC, avances ; NET A PAYER ; brut/retenues/paiement ; mention specimen.
Actions "PDF" et "Imprimer".

**Donnees** : `BulletinDto`, `LigneBulletinDto`, cout employeur.

**Actions** : selectionner, PDF, imprimer, editer en lot, exporter.

**Etats** : aucun bulletin, chargement, erreur, succes d'edition.

**Implementation #32** : l'ecran Fiches de paie devient le centre des documents de la
periode. La liste propose l'etat des paies Excel puis un PDF par bulletin fige ; la
recherche porte sur le nom, le matricule et le numero, et le filtre de format separe
PDF et Excel. La selection affiche les metadonnees du document puis un apercu reel :
premiere page PDF rasterisee par PDFBox ou premieres lignes du classeur lues par
Apache POI. Aucun visualiseur embarque n'est simule : les boutons « Telecharger » et
« Ouvrir » passent respectivement par `FileChooser` et l'application associee du
systeme. Une periode sans bulletin affiche un etat vide qui renvoie au calcul ; une
erreur de chargement ou d'apercu propose « Reessayer ». Les etats de preparation et
d'enregistrement sont annonces par un indicateur de progression non bloquant.

**Acceptation**

- [ ] Lignes de cotisations detaillees, pas un montant unique.
- [ ] Cout employeur visible pour le controle.
- [ ] PDF/imprimer avec progression et erreurs lisibles.
- [ ] 1440x1024 et 1280x800.

---

## 9. Parametres

**Reference** : page 8.

**Objectif** : consulter la societe, la session et les parametres de paie sans
fausse affordance.

**Layout** : titre "Parametres de l'entreprise", CTA "Nouvelle version"
(administrateur) et acces "Maintenance de la base". La maquette proposait
"Enregistrer" ; il est remplace par ces actions reelles, car aucun service de
mise a jour de l'entreprise n'existe. Deux colonnes : Informations de
l'entreprise (raison sociale et ville uniquement) ; Acces et session
(utilisateur, role, ouverture, expiration). "Parametres de paie" :
periodicite, date de paiement, version du referentiel, date d'effet (lecture
seule). "Securite" : uniquement les fonctions reelles.

**Donnees** : `EntrepriseService` (nom, ville), `Session` (nom, identifiant,
role, ouverture, expiration), `PeriodePaieService` (periodicite, date de
paiement), `ReferentielPaie` (version, date d'effet).

**Actions** : creer une nouvelle version datee (administrateur, #35) ; ouvrir
Maintenance ; rechercher une version ; reinitialiser la recherche. Aucune
sauvegarde de l'entreprise et aucun acces au journal complet E4.3 ; le journal
`BASE_DONNEES` reste consultable dans Maintenance pour un administrateur.

**Etats** : vide, aucun resultat, chargement, erreur, permission, succes.

**Acceptation**

- [x] Aucune version existante n'est editable ; une evolution passe par une nouvelle
      version datee (E4.2, #35).
- [x] Aucune garantie de securite non implementee.
- [x] Les cinq etats transverses sont couverts et captures : vide, aucun
      resultat, chargement, erreur avec « Reessayer », permission
      (`Banner.Variante.PERMISSION` pour un comptable).
- [x] La modale « Nouvelle version » fait 720 px, capture le focus (12 Tab et
      Shift+Tab verifies), ferme sur Esc en rendant le focus au declencheur et
      refuse le clic exterieur ; une modale non destructive l'accepte.
- [x] 1440x1024 et 1280x800.

**Implementation #35** : la route « Paramètres » est branchee sur
`ReferentielPaieService`. L'ecran affiche la version selectionnee avec sa date d'effet,
son intervalle et son statut, l'historique des versions, les taux et plafonds
versionnes, le bareme IRPP et les parametres applicatifs non versionnes en lecture
seule. Le bouton « Nouvelle version » ouvre une modale 720 px qui reprend les codes de
la derniere version et ne permet que la saisie d'une date d'effet posterieure et de
valeurs valides ; l'enregistrement est transactionnel et audite une seule fois. Seul le
plafond CNPS pension est editable : les autres champs de plafond sont desactives et
expliques, et une saisie invalide bloque l'enregistrement au lieu d'etre ignoree. Le
chargement des versions tourne dans un `Task` pour laisser le squelette se peindre. Une
version existante, passee ou courante, n'a aucun champ editable : le bandeau precise
qu'elle n'est jamais modifiee et que les bulletins figes restent inchanges. Un
comptable consulte l'ecran en lecture seule ; le bouton est desactive avec un motif
explicite et le service refuse toute creation. Les etats chargement, vide, erreur et
permission sont couverts ; les tables sont scrollables a 1280x800.

L'ecran inclut aussi un acces explicite « Maintenance de la base » vers la route
`MAINTENANCE`, afin de ne pas laisser d'entree de navigation morte.

**Implementation #63** : la page reprend la structure de la maquette page 8 sans
fausse affordance. « Informations de l'entreprise » affiche uniquement la raison
sociale et la ville lues dans `EntrepriseService`, avec la mention explicite
qu'aucun service de mise a jour n'existe. « Acces et session » affiche le nom,
l'identifiant, le rôle et l'expiration réelle de `Session` ; aucun sélecteur de
rôle n'est proposé. « Paramètres de paie » affiche la périodicité déduite des
périodes réelles, la date de paiement de la dernière période, la version du
référentiel et sa date d'effet, en lecture seule. « Sécurité » ne liste que les
fonctions réelles : état de session, gestion du mot de passe à la connexion et
lien vers Maintenance. Le journal complet E4.3 n'est pas consultable depuis
Paramètres ; le journal des opérations `BASE_DONNEES` reste visible dans
Maintenance pour un administrateur. Aucune coche de garantie non implémentée
n'est affichée.

L'historique des versions est filtrable par date ou statut ; une recherche sans
résultat affiche `EmptyState.Variante.AUCUN_RESULTAT` avec « Réinitialiser ».
Les cinq états transverses sont couverts : vide, aucun résultat, chargement
(squelettes), erreur avec « Réessayer » et permission (`Banner.Variante.PERMISSION`
pour un comptable). La modale « Nouvelle version » utilise `ModalOverlay.Type.VALIDATION` ;
Esc, le piège de focus, le retour du focus et le clic extérieur destructif/non
destructif sont rejoués par `SnapshotApp`. Les captures 1440x1024 et 1280x800
comprennent l'écran réel, la modale et les cinq états
(`parametres-etat-*`). Aucun montant, taux ou libellé métier n'est codé en dur.

---

## 10. Maintenance

**Objectif** : sauvegarder et restaurer la base SQLite depuis l'interface, sans
action factice, avec confirmation destructive et audit visible.

**Layout** : titre « Maintenance », badge de role, sous-titre et bouton
« Parametres ». Deux cartes cote a cote : « Sauvegarder la base » (destination
choisie par `FileChooser`, bouton « Creer la sauvegarde ») et « Restaurer une
sauvegarde » (fichier source, bouton danger « Restaurer la base »). Sous les
cartes, le journal d'audit des operations `BASE_DONNEES` (6 dernieres entrees,
action, date, description) et un rappel que chaque operation produit exactement
une entree. Apres une restauration reussie, l'ecran revient immediatement a la
connexion avec la version de schema restauree et le chemin de la sauvegarde de
securite. Aucune route du shell (navigation, Parametres, Maintenance) n'est
accessible avant une nouvelle connexion.

**Donnees** : `SauvegardeService.sauvegarder(Session, Path)` et
`restaurer(Session, Path)` via `OperationsSauvegarde` ; `ResultatRestauration`
(version de schema, sauvegarde de securite) ; `ConsultationAuditService` filtre
sur l'entite `BASE_DONNEES`. Aucun chemin n'est code en dur : le nom par defaut
`paie237-<horodatage>.db` est construit a l'execution et le dialogue part du
dernier dossier choisi.

**Actions** : choisir une destination, creer la sauvegarde, choisir un fichier,
restaurer apres confirmation, actualiser le journal, revenir aux parametres. Annuler un dialogue ne produit ni fichier, ni operation, ni
audit.

**Etats** : vide avant operation, progression non bloquante pendant la copie ou
la restauration, succes avec chemin absolu, erreur actionnable avec
« Reessayer », refus non administrateur, session expiree renvoyee a la connexion
avec message, restauration reussie avec version de schema, chemin de la
sauvegarde de securite, retour arriere documente et retour immediat a la
connexion. Le role est revalide par le
service a chaque operation ; l'interface masque en plus les actions pour un
comptable et affiche « Acces reserve aux administrateurs ».

**Acceptation**

- [ ] Ecran atteignable depuis Parametres et depuis la navigation, sans entree
      morte.
- [ ] Restauration confirmee par une modale destructrice nommant le fichier, le
      remplacement et la sauvegarde de securite.
- [ ] Aucune operation pour un compte non administrateur ; message explicite.
- [ ] Session expiree : retour a la connexion avec message, aucune operation
      partielle.
- [ ] Etats vide, progression, succes et erreur distingues.
- [ ] Une entree d'audit par operation, aucune duplication cote interface.
- [ ] Capture 1440x1024 et 1280x800, sans debordement ni troncature.

**Implementation #86** : `PiloteMaintenance` porte la logique sans JavaFX et
`MaintenanceController` se limite aux composants et aux `Task`. Le service
applicatif reste seul a valider les chemins, ecrire l'audit et manipuler la
base ; aucun `SauvegardeSqlite`, aucun `PreparedStatement` et aucune ecriture
de fichier ne sont presents dans l'interface. Apres restauration, la session
n'est plus utilisee : le callback de session invalidee ramene le shell a la
connexion, avec la version restauree et la sauvegarde de securite. La
navigation, Parametres et Maintenance sont bloques jusqu'a une nouvelle
connexion, car le compte acteur peut avoir disparu de la base restauree.

**Captures de revue** : `MaintenanceCaptureApp` produit les captures sur une
base temporaire (`target/ui-snapshots/maintenance-*.png`) avec le vrai shell ;
elles ne sont jamais versionnees.

---

## 11. Modales

| Modale | Contenu | Actions | Etats |
|---|---|---|---|
| Periode de paie | Novembre 2026 ouvert ; autres mois non inclus | Revenir a la paie | info |
| Alertes | 3 lignes avec personne, probleme, correction | Ouvrir le dossier | warning/danger |
| Exporter | PDF / Excel reels de la periode, ouvre Fiches de paie | Ouvrir les documents / Annuler | loading, success |
| Ajouter un employe | nom, service, contrat, salaire, date d'entree, email | Creer / Annuler | validation, error |
| Modifier un element | prime, HS, absences, avance, commentaire | Enregistrer / Annuler | validation |
| Lancer le calcul | 39 employes eligibles, alertes restantes, simulation | Calculer / Annuler | loading |
| Valider la paie | recu complet + cutoff + variances | Confirmer / Annuler | blocked, loading |
| Succes | resume contextuel (heure, nombre, avertissements) | Fermer / Voir | success |
| Acces refuse | role requis, action demandee | Fermer | permission |

Regles communes : toutes les modales utilisent `ModalOverlay` ; aucun `Dialog`
natif. Les types `SUCCES`, `ERREUR`, `EXPORT`, `VALIDATION` et `CONFIRMATION`
portent l'icone et la classe de style. Scrim, focus trap, Esc, clic exterieur
sauf confirmation destructive, retour du focus, action primaire nommee par le
verbe et la consequence. Exception de saisie : la modale « Nouvelle version »
refuse le clic exterieur pour ne pas perdre le formulaire ; Esc reste disponible. `SnapshotApp` rejoue l'ouverture de « Nouvelle
version », douze Tab internes, Shift+Tab, le clic exterieur refuse sur la modale
de saisie (exception), Esc avec retour du focus et le clic exterieur accepte sur
une modale non destructive. L'audit est ecrit dans `audit-clavier.txt`.

## 12. Responsive et clavier

- 1440x1024 : layout de reference.
- 1280x800 : KPI 2x2, cartes empilees, tables scrollables, contenu scroll.
- 1180x720 : minimum ; pas de contenu coupe.
- Clavier : Tab/Shift+Tab, Entree, Espace, Esc, fleches, Ctrl+S (enregistrer),
  Ctrl+Entree (calculer), F5 (actualiser).
- Le shell et la periode restent visibles ; le focus ne se perd pas.

## 13. Checklist d'acceptation d'un ecran

- [ ] Fiche respectee ; reference comparee.
- [ ] 1440x1024 et 1280x800.
- [ ] Etats vide/chargement/erreur/permission.
- [ ] Focus visible et parcours clavier.
- [ ] Contraste AA.
- [ ] Aucun total en dur, aucune affordance factice.
- [ ] Capture jointe a la PR.

## 14. Donnees de demonstration (#59)

La fixture est **opt-in** : elle n'est inseree que si `PAIE237_DEMO=true`. Une base
sans marqueur n'est jamais modifiee. Les ecrans doivent lire les services, jamais
ces valeurs directement.

| Contrat | Valeur |
|---|---|
| Date de reference | 30/11/2026 (figee, independante de l'horloge systeme) |
| Employes | 42 fictifs : 39 actifs, 3 suspendus, 0 archive |
| Contrats | 42 contrats actifs (CDI, CDD et stages) + 10 contrats historiques clotures |
| Periodes | Juin a novembre 2026 : juin-aout `CLOTUREE`, septembre-octobre `VALIDEE`, novembre `CALCULEE` |
| Bulletins | 234 (39 employes actifs x 6 mois), tous produits par `MoteurPaieStandard` |
| Variables de novembre | 10 elements pour 8 employes : primes, heures supplementaires, absences, avances |
| Alertes | Salaire 35 000 FCFA, CDD au 13/12/2026, employe sans CNPS, employe sans coordonnees bancaires |

Regles :

- Aucun net, brut ou cout total n'est code en dur : le graphique six mois et les KPI
  viennent des bulletins calcules avec le referentiel charge a la fin de chaque periode.
- Le seeder est idempotent grace au marqueur `DEMO_FIXTURE_VERSION` de
  `parametre_app`. Une seconde execution ne duplique rien.
- Une ancienne fixture de trois employes est reinitialisee et remplacee par la fixture
  courante. Une base non vide sans marqueur est laissee intacte, et une base marquee qui
  contient un employe hors fixture n'est jamais reinitialisee : les donnees reelles ne
  sont pas supprimees par une montee de version de la demo.
- Les noms, matricules, numeros CNPS et coordonnees sont fictifs.
