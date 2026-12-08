# Manuel utilisateur PAIE 237

Document de la version **1.0.0**. Il decrit l'installation, la prise en main, le parcours
de paie, la sauvegarde/restauration et les limites connues de l'application.

Public : administrateur de paie, comptable, exploitant informatique de la PME.

## 1. Conventions

- Tous les montants sont en **FCFA** et arrondis au franc.
- Les dates sont au format `JJ/MM/AAAA` dans l'interface et `AAAA-MM-JJ` en base.
- Deux profils existent : `ADMIN` (administrateur) et `COMPTABLE`.
- Les donnees restent sur le poste. L'application ne se connecte a aucun serveur de
  paie : elle ouvre une base SQLite locale.
- Les captures de reference des ecrans sont produites par le harnais UI (#61, livre en
  v0.5.0). Ce manuel decrit les ecrans et leurs libelles ; il ne remplace pas une recette
  visuelle.

> **Etat livre.** La version 1.0 livre les ecrans de paie, **Parametres** (versions
> datees, modales et cinq etats transverses, #63) et **Maintenance** (#86). La gestion
> des comptes (#34) et la consultation complete de l'audit (#36) restent des services
> sans ecran dedie ; le journal `BASE_DONNEES` est visible en lecture seule dans
> Maintenance pour un administrateur. Le tableau ci-dessous est la reference. Voir
> [`release-1.0.md`](release-1.0.md) pour les limites exactes de la release.

| Fonction | Etat dans la version 1.0 | Reference |
|---|---|---|
| Installation DEB/MSI/DMG, lanceur autonome | Disponible ; artefacts non signes par defaut (ADR 0006) | #40, #41 |
| Connexion, session, verrouillage apres echecs | Disponible | #37, #60 |
| Tableau de bord et selecteur de periode | Disponible | #60 |
| Employes, dossier et historique des contrats | Disponible | #22, #23 |
| Saisie des elements de paie | Disponible | #28 |
| Calcul, etat des paies et validation | Disponible | #62 |
| Fiches de paie, bulletins PDF et export Excel | Disponible | #30, #31, #32 |
| Parametres, referentiel et taux en lecture seule | Disponible : versions datees, creation datee, modales et cinq etats transverses | #35, #63 |
| Gestion des utilisateurs et des roles | Service disponible ; aucun ecran dedie | #34 |
| Journal d'audit | Service disponible ; journal `BASE_DONNEES` en lecture seule dans Maintenance ; aucun ecran dedie | #36 |
| Sauvegarde et restauration verifiees | Coeur et ecran Maintenance disponibles | #39, #86 |
| Commentaires des elements de paie | Disponible, 500 caracteres maximum | #91 |
| Mise a jour automatique | Non disponible : mise a jour manuelle, pas d'ecran « A propos » | #40 |

## 2. Installation

### 2.1 Verifier le fichier telecharge

Les releases sont publiees sur
<https://github.com/Zeusse-Neumbi/paie237/releases>. Telechargez tous les artefacts de la
release (installateurs, `SHA256SUMS` et `mise-a-jour.properties`) :

| Systeme | Fichier publie |
|---|---|
| Linux | `paie237-linux.deb` |
| Windows | `paie237-windows.msi` |
| macOS | `paie237-macos.dmg` |

```bash
gh release download v1.0.0 --dir paie237-v1.0.0
cd paie237-v1.0.0
sha256sum -c SHA256SUMS
gh attestation verify paie237-linux.deb --repo Zeusse-Neumbi/paie237
```

Si vous n'avez telecharge qu'un installateur, verifiez uniquement sa ligne :

```bash
grep ' paie237-linux.deb$' SHA256SUMS | sha256sum -c -
```

Sous macOS, remplacer `sha256sum -c SHA256SUMS` par
`shasum -a 256 -c SHA256SUMS`, et la verification filtree par :

```bash
grep ' paie237-macos.dmg$' SHA256SUMS | shasum -a 256 -c -
```

Sous Windows PowerShell, comparer le resultat de :

```powershell
Get-FileHash .\paie237-windows.msi -Algorithm SHA256
```

avec la ligne correspondante de `SHA256SUMS`. Si l'empreinte ne correspond pas, **ne pas
installer** : le telechargement est incomplet ou altere.

Les installateurs sont **non signes par defaut** : aucun certificat Windows ni identite
Apple n'est embarque. Le DEB n'est pas signe et aucun depot APT n'est publie. Les
avertissements de SmartScreen et Gatekeeper sont donc attendus ; verifiez toujours le
SHA256 avant de les contourner.

### 2.2 Linux (DEB)

```bash
sudo dpkg -i paie237-linux.deb
```

Si `dpkg` signale une dependance manquante, executer `sudo apt-get install -f`, puis
relancer l'installation. L'application est installee sous `/opt/paie237/`. Lancez-la
depuis le menu Applications ou avec :

```bash
/opt/paie237/bin/PAIE237
```

Desinstallation : `sudo dpkg -r paie237`. Les donnees de `~/.paie237/` ne sont pas
supprimees par la desinstallation.

### 2.3 Windows (MSI)

1. Double-cliquez sur `paie237-windows.msi`.
2. Si SmartScreen affiche « Windows a protege votre PC », choisissez
   **Informations complementaires**, verifiez l'editeur et l'empreinte SHA256, puis
   **Executer quand meme**. N'utilisez cette option que si l'empreinte est correcte.
3. Suivez l'assistant. L'installation est **par machine** (tous les utilisateurs) et
   demande les droits administrateur (invite UAC). Un raccourci **PAIE237** est ajoute au
   menu Demarrer. Les donnees de paie restent dans le profil de l'utilisateur qui lance
   l'application.
4. Lancez PAIE 237 depuis le menu Demarrer.

Desinstallation : **Parametres > Applications > Applications installees > PAIE237 >
Desinstaller** (droits administrateur requis). Le dossier de donnees
`%USERPROFILE%\.paie237` est conserve.

### 2.4 macOS (DMG)

1. Ouvrez `paie237-macos.dmg`.
2. Glissez **PAIE237.app** dans **Applications**.
3. Au premier lancement, faites un clic droit sur l'application puis **Ouvrir**, ou
   autorisez-la dans **Reglages Systeme > Confidentialite et securite > Ouvrir quand
   meme**. L'application n'etant pas notarisee par defaut, Gatekeeper peut la bloquer.
4. En cas de blocage persistant, apres verification du SHA256 :

```bash
xattr -dr com.apple.quarantine /Applications/PAIE237.app
open /Applications/PAIE237.app
```

Desinstallation : glissez **PAIE237.app** dans la corbeille. Les donnees de
`~/.paie237/` restent presentes.

### 2.5 Mettre a jour

Aucune installation automatique n'est effectuee. La mise a jour se fait en installant
l'installateur de la version suivante par-dessus l'ancienne :

1. Fermez PAIE 237.
2. Sauvegardez la base (voir [`exploitation.md`](exploitation.md)).
3. Installez le nouvel artefact.
4. Relancez l'application : les migrations de base s'appliquent au premier demarrage.

Une base migree par une version recente ne peut pas etre rouverte par une version plus
ancienne. Pour revenir en arriere, restaurez la sauvegarde correspondante.

## 3. Premier demarrage et comptes

### 3.1 Emplacement des donnees

Au premier demarrage, l'application cree :

| Element | Emplacement par defaut |
|---|---|
| Base de paie | `~/.paie237/paie.db` |
| Journaux | `~/.paie237/logs/paie237.log` |
| Sauvegardes | `~/.paie237/sauvegardes/` |

`PAIE237_HOME` remplace le dossier de donnees. `PAIE237_DB` remplace le chemin complet de
la base et reste prioritaire. Ces variables sont decrites dans
[`exploitation.md`](exploitation.md).

### 3.2 Creer les comptes initiaux

Aucun identifiant ni mot de passe par defaut n'est embarque. Les comptes `admin` et
`comptable` ne sont crees que si les variables suivantes sont definies **au premier
demarrage** :

```bash
# Remplacer chaque valeur par un mot de passe conforme a la politique.
export PAIE237_ADMIN_PASSWORD='...'
export PAIE237_COMPTABLE_PASSWORD='...'
/opt/paie237/bin/PAIE237
```

Sous macOS, remplacer la derniere ligne par :

```bash
/Applications/PAIE237.app/Contents/MacOS/PAIE237
```

Sous Windows, dans PowerShell, placez-vous dans le dossier d'installation (clic droit
sur le raccourci **PAIE237** du menu Demarrer, puis **Ouvrir l'emplacement du fichier**)
et executez :

```powershell
$env:PAIE237_ADMIN_PASSWORD = '...'
$env:PAIE237_COMPTABLE_PASSWORD = '...'
.\PAIE237.exe
```

Regles :

- politique de mot de passe : au moins 12 caracteres, une majuscule, une minuscule, un
  chiffre et un caractere special, dans la limite de 72 octets UTF-8 ;
- un mot de passe trop faible fait echouer le demarrage avec
  `MotDePasseInvalideException` ;
- les comptes ne sont crees que s'ils n'existent pas ; fournir une variable ne
  reinitialise pas un compte existant (sauf migration des anciens comptes de
  demonstration ci-dessous) ;
- retirez les variables de l'environnement apres le bootstrap et changez les mots de
  passe avant toute utilisation reelle ;
- ne mettez jamais ces valeurs dans un script versionne, un ticket ou une capture.

Les anciens comptes de demonstration `Admin@237` / `Comptable@237` sont neutralises au
demarrage : le compte est reinitialise si la variable correspondante est fournie, sinon
il est desactive et l'operation est auditee. Si cette migration laisse zero
administrateur actif, definissez `PAIE237_ADMIN_PASSWORD` puis redemarrez.

### 3.3 Mode demonstration

Pour decouvrir l'application avec des donnees fictives :

```bash
PAIE237_DEMO=true ./mvnw javafx:run
```

Le jeu cree 42 employes, 42 contrats actifs, six periodes de juin a novembre 2026 et 234
bulletins calcules. Il n'est jamais active par defaut. Ne melangez pas une base de
demonstration et une base de production.

## 4. Se connecter

1. Saisissez l'identifiant et le mot de passe.
2. **Entree** soumet le formulaire ; l'icone d'oeil affiche ou masque le mot de passe.
3. Un echec affiche « Identifiants invalides. » sans preciser si le compte existe.
4. Apres **cinq** echecs, le compte est verrouille **quinze minutes**. Attendez la fin du
   verrou. Aucun ecran de gestion des comptes n'etant livre, la reinitialisation d'un mot
   de passe oublie se fait par restauration d'une sauvegarde dont le compte est connu.
   Si le compte `admin` a ete neutralise lors de la migration d'un ancien mot de passe de
   demonstration, definir `PAIE237_ADMIN_PASSWORD` et redemarrer le reactive.
5. Une session expire au plus tard apres **huit heures** ou apres une deconnexion. Une
   operation sensible revalide le compte en base ; une session expiree ramene a l'ecran
   de connexion.

Le role affiche dans la barre superieure vient du compte connecte. Il n'existe pas de
selecteur de profil a la connexion.

## 5. Tableau de bord

Le tableau de bord affiche pour la periode selectionnee :

- l'effectif actif et les suspendus ;
- la masse salariale brute, les retenues et le net a payer ;
- un graphique sur six mois ;
- les alertes calculees : CNPS manquant, CDD proche de son terme, employe actif sans
  contrat ;
- le cycle de paie et l'action suivante.

Le selecteur de periode en haut a droite est global : changer de periode recharge
l'ecran courant. Une periode non calculee affiche « A calculer », jamais des zeros
presentes comme des resultats.

Toutes les routes de la navigation 1.0 sont livrees. Les fonctions sans ecran dedie
(gestion des comptes, consultation complete de l'audit) ne sont pas proposees dans la
navigation ; ne les cherchez pas dans un menu et ne les simulez pas avec des donnees
fictives.

## 6. Employes et contrats

### 6.1 Rechercher un employe

L'ecran **Employes** propose :

- une recherche par nom, prenom ou matricule, temporisee ;
- un filtre **Service** et un filtre **Statut** (Actif, Suspendu, Sorti) ;
- un compteur de resultats et un bouton **Reinitialiser** ;
- un etat « Aucun employe ne correspond a ces filtres » lorsque la recherche est vide.

Le brut affiche pour le mois vient des bulletins figes de la periode ; il n'est pas
modifiable depuis la liste.

### 6.2 Creer ou modifier un dossier

**Ajouter un employe** ouvre le formulaire. Les champs administratifs sont :

- matricule, nom, prenom, date de naissance, sexe, situation familiale, nombre d'enfants ;
- adresse, telephone, email ;
- numero CNPS, numero contribuable ;
- banque et numero de compte ;
- date d'embauche, type de contrat (CDI, CDD, stage), date de fin pour un CDD, salaire de
  base, poste et service.

Regles de saisie :

- matricule, nom, prenom, date d'embauche, type de contrat et salaire sont obligatoires ;
- le matricule est unique ;
- le salaire est strictement positif et arrondi au franc ;
- un CDD exige une date de fin ; un CDI et un stage n'en exigent pas ;
- la creation d'un nouveau contrat depuis le dossier refuse une date de debut
  posterieure a aujourd'hui ;
- un chevauchement avec l'historique des contrats est refuse ;
- une erreur affiche un message dans le champ ou dans un bandeau, sans effacer la
  saisie.

**Modifier le dossier** ne change pas le contrat courant : le salaire de base contractuel
reste dans la section contrat. Le brut du mois est toujours calcule, jamais saisi.

### 6.3 Archiver un employe

L'archivage est reserve a un **administrateur actif**. Il demande une confirmation qui
nomme la consequence : la fiche passe en statut **Sorti**, disparait des listes actives et
reste consultable par identifiant. Une fiche archivee ne peut plus etre modifiee. Une
seconde tentative est refusee. L'operation est auditee.

### 6.4 Contrats

Le dossier employe affiche :

- le contrat actif : type, service, poste, salaire de base, dates, categorie ;
- l'historique complet, du plus recent au plus ancien, avec un badge **Actif** ou
  **Cloture**.

Actions :

- **Nouveau contrat** : cree un contrat lorsqu'aucun contrat n'est actif. Le formulaire
  valide le type, les dates, le salaire, le poste et le service.
- **Changer le contrat** : cloture l'ancien contrat la veille du nouveau depart, puis
  cree le nouveau dans la meme transaction. L'ancien reste dans l'historique.
- **Cloturer le contrat** : demande une date de fin, une confirmation destructive et
  audite l'operation. La date de fin ne peut pas etre posterieure a aujourd'hui et une
  double cloture est refusee.

Un contrat cloture reste utilise par le calcul d'une periode historique si sa date de
debut et sa date de fin encadrent la fin de cette periode. C'est le comportement attendu :
ne supprimez jamais un ancien contrat pour « corriger » un bulletin.

## 7. Saisie des elements de paie

L'ecran **Elements de paie** sert a saisir les variables du mois avant le calcul :

- quatre colonnes editables : primes, heures supplementaires, absences en jours, avances ;
- totaux calculables pour les employes actifs ;
- recherche, filtres service et « avec elements » sur les employes non archives ;
- bouton **Enregistrer la saisie** (ou `Ctrl+S`) et lien **Passer au calcul**.

Regles :

- la saisie n'est possible que sur une periode **BROUILLON** ; une periode calculee,
  validee ou cloturee est en lecture seule ;
- une cellule vide ne cree rien ; une valeur nulle ou vide supprime la ligne au moment
  de l'enregistrement ;
- les montants acceptent les espaces de milliers ; les quantites de jours acceptent au
  plus une virgule et deux decimales ;
- une valeur invalide conserve la valeur precedente, signale la cellule et bloque
  l'enregistrement ;
- une rubrique active peut etre repetee si elle est declaree multiple (heures
  supplementaires, avances, primes) ; une rubrique non multiple ne peut apparaitre
  qu'une fois par employe et par periode ;
- une absence ne peut pas depasser les jours ouvrables de reference ni le brut de la
  periode ;
- une avance superieure au net est refusee ;
- une ligne dont la rubrique est inactive est verrouillee ;
- le bouton **Details** ouvre une modale en lecture seule ; l'historique detaille est
  reserve aux administrateurs. Le commentaire d'une ligne persistee est editable sur une
  periode **BROUILLON** (500 caracteres maximum) avec le bouton **Enregistrer le
  commentaire** ; un commentaire vide l'efface. Il est en lecture seule sur une periode
  figee, et une ligne encore en attente doit d'abord etre enregistree.

## 8. Calcul de la paie et validation

Le parcours comporte trois etapes : **Preparation**, **Calcul**, **Validation**.

### 8.1 Preparation

Avant de lancer le calcul, l'ecran affiche :

- le nombre d'employes actifs et eligibles ;
- les contrats en vigueur a la fin de la periode ;
- les elements saisis ;
- la version du referentiel ;
- les blocages et les avertissements.

Un **blocage** empeche le calcul : employe actif sans contrat en vigueur, aucun employe
actif, periode non calculable. Un **avertissement** ne l'empeche pas : CNPS manquant, fin
de contrat proche, salaire sous le SMIG lorsque le parametre existe.

### 8.2 Calcul

**Lancer le calcul** execute le moteur en arriere-plan, avec une progression et une
possibilite d'annulation. Le calcul est atomique : une annulation ou une erreur ne laisse
ni bulletins partiels ni changement de statut.

A la fin, l'ecran affiche le brut, les retenues, le net et le cout employeur. Le resultat
reste indicatif jusqu'a la validation.

### 8.3 Validation

Seul un **ADMIN** peut valider. La validation affiche un recu contenant :

- le brut, le net et le cout employeur ;
- l'effectif et le nombre de bulletins ;
- la date de paiement (fin de periode) et le cutoff (fin de periode moins cinq jours) ;
- les variances non revues.

Le bouton **Valider la paie** mene a l'ecran **Etat des paies**, ou la confirmation
nomme la consequence. La validation est refusee s'il reste un blocage ou une variance
non revue. Apres validation, la periode est en lecture seule : aucun recalcul et aucune
reouverture. La cloture et la remise en brouillon existent dans le service de cycle de
vie, mais aucun bouton ne les expose encore dans cette version ; le statut **CLOTUREE**
reste terminal.

| Statut | Saisie | Calcul | Validation | Cloture (service) |
|---|---|---|---|---|
| `BROUILLON` | Oui | Oui | Non | Non |
| `CALCULEE` | Non | Recalcul possible | Oui (ADMIN) | Non |
| `VALIDEE` | Non | Non | Non | Oui (ADMIN, sans bouton UI) |
| `CLOTUREE` | Non | Non | Non | Non |

Le service autorise un `COMPTABLE` a saisir, calculer, recalculer et remettre une periode
calculee en brouillon. L'interface livre le calcul et le recalcul ; la remise en
brouillon n'a pas encore de bouton. Un `COMPTABLE` ne peut ni valider ni cloturer.

## 9. Etat des paies, fiches et documents

### 9.1 Etat des paies

L'ecran **Etat des paies** presente les bulletins figes de la periode :

- employe, service, brut, retenues, net a payer et lien **Voir** vers le detail ;
- recherche, filtre de service, compteur et reinitialisation ;
- vues **Bulletins** et **Variance** ;
- totaux : effectif, brut, retenues, net a payer, cout employeur.

La vue **Variance** compare avec la periode precedente, trie les ecarts par montant
absolu, les explique en langage clair et permet de marquer chaque ecart **revu**. Une
variance non revue bloque la validation. Apres validation ou cloture, l'ecran est en
lecture seule et le recu reste consultable.

### 9.2 Fiches de paie et documents

L'ecran **Fiches de paie** est le centre des documents de la periode :

- l'etat des paies Excel, puis un PDF par bulletin fige ;
- recherche par employe, matricule ou numero de bulletin ;
- filtre de format PDF/Excel et compteur ;
- apercu de la premiere page PDF ou des premieres lignes du classeur Excel ;
- boutons **Telecharger** et **Ouvrir**.

**Telecharger** ouvre un selecteur de fichier, verifie l'extension et enregistre le
document sans laisser de fichier partiel. Les noms proposes sont `<numero>.pdf` pour un
bulletin et `etat-paies-AAAA-MM.xlsx` pour l'etat des paies. **Ouvrir** lance
l'application associee du systeme. Le bouton **Etat des paies (Excel)** en haut de
l'ecran permet d'enregistrer le classeur de la periode.

Points de controle avant diffusion :

- une periode sans bulletin affiche un etat vide et renvoie au calcul ;
- le PDF reprend les montants figes, il ne recalcule rien ;
- l'export Excel contient une feuille **Etat des paies** avec les montants numeriques en
  FCFA et une ligne **TOTAL** ;
- toute generation est auditee ;
- un document peut toujours etre telecharge apres validation ; les montants figes ne
  changent plus.

L'impression n'a pas de bouton dedie : ouvrez le PDF dans le lecteur du systeme puis
utilisez sa commande d'impression.

## 10. Sauvegarde et restauration

La sauvegarde et la restauration sont reservees a un **administrateur actif**. L'ecran
**Maintenance** est accessible depuis la navigation et depuis Parametres. Un compte non
administrateur voit un refus explicite et aucune action.

### 10.1 Sauvegarder

1. Ouvrez **Maintenance**, section **Sauvegarder la base**.
2. Cliquez sur **Choisir…** pour choisir la destination. Le nom propose est
   `paie237-<horodatage>.db`.
3. Cliquez sur **Creer la sauvegarde** et attendez la confirmation. La progression ne
   bloque pas l'interface.
4. Notez le chemin absolu affiche et verifiez que le fichier existe.
5. Copiez la sauvegarde sur un support distinct si la politique de l'entreprise l'exige.

Le coeur applicatif :

- cree une copie coherente par `VACUUM INTO` ;
- verifie l'entete SQLite, l'integrite, la version de schema, les tables de paie, les
  declencheurs d'audit et l'index unique des contrats ;
- refuse un dossier, la base vive et ses fichiers `-wal` / `-shm` ;
- journalise le succes et l'echec sans journaliser le contenu.

Une sauvegarde contient l'integralite des donnees, y compris les hashes de mots de passe.
Elle doit etre protegee comme la base elle-meme : stockage prive, chiffrement au repos,
acces limite.

### 10.2 Restaurer

1. Ouvrez **Maintenance**, section **Restaurer une sauvegarde**.
2. Cliquez sur **Choisir un fichier** et selectionnez la sauvegarde.
3. Cliquez sur **Restaurer la base**, puis lisez la confirmation destructive : elle nomme
   le fichier, le remplacement de toutes les donnees et la sauvegarde de securite.
   Confirmez uniquement si le fichier est le bon.
4. L'application verifie le fichier avant et apres copie, cree une **sauvegarde de
   securite** dans `sauvegardes/`, remplace la base par un renommage atomique et rejoue
   les migrations.
5. En cas de succes, l'application revient a l'ecran de connexion avec la version de
   schema restauree et le chemin de la sauvegarde de securite. La navigation, Parametres
   et Maintenance restent bloques jusqu'a une nouvelle connexion.
6. Reconnectez-vous avec un compte present dans la base restauree.

La restauration refuse un fichier absent, vide, corrompu, d'une version inconnue ou
accompagne d'un journal chaud. Si l'initialisation echoue apres la bascule, la sauvegarde
de securite est remontee. La carte **Journal d'audit** de Maintenance affiche les
dernieres operations `BASE_DONNEES` (sauvegarde et restauration) pour un administrateur ;
elle ne remplace pas la consultation complete du journal.

## 11. Parametres, utilisateurs et audit

> **Etat livre.** L'ecran Parametres (#35), les modales et etats transverses (#63) et la
> maintenance (#86) sont livres. Les services de comptes (#34) et d'audit (#36) existent,
> mais aucun ecran dedie n'est livre pour les comptes et l'audit.

### 11.1 Parametres

L'ecran **Parametres** affiche les versions du referentiel de paie, leurs taux,
plafonds, tranches IRPP et parametres applicatifs en lecture seule. Un administrateur
actif peut creer une nouvelle version datee ; une version existante n'est jamais
modifiee. Le bouton **Maintenance de la base** ouvre l'ecran de sauvegarde et de
restauration.

L'ecran est organise en cartes :

- **Informations de l'entreprise** : nom et ville reels, en lecture seule ;
- **Acces et session** : nom, identifiant, role, date d'ouverture et expiration de la
  session courante ;
- **Parametres de paie** : periodicite deduite des periodes, date de paiement, version du
  referentiel et date d'effet ;
- **Securite** : duree de session, regle de mot de passe et lien vers Maintenance. Le
  journal `BASE_DONNEES` est visible dans Maintenance pour un administrateur ; le journal
  complet n'est pas consultable depuis Parametres.

L'historique des versions est filtrable. Les modales de confirmation, d'export, de
validation, de succes et d'erreur partagent le composant `ModalOverlay` : focus piege,
fermeture par `Echap`, retour du focus et confirmation destructive protegee contre le
clic exterieur. Les cinq etats transverses **vide**, **aucun resultat**, **chargement**,
**erreur** et **permission** sont homogenes sur les ecrans qui les utilisent ; aucune
donnee n'est simulee. L'etat **permission** affiche un refus explicite lorsqu'un
`COMPTABLE` ouvre une action reservee a l'administrateur.

Aucun bareme ni taux n'est editable dans cet ecran. Les taux, plafonds et baremes sont
versionnes dans `parametre_paie`, `bareme_irpp` et `parametre_app` ; toute evolution doit
passer par une migration et une mise a jour de `docs/domain-paie.md`. Ne modifiez jamais
un taux directement dans la base.

### 11.2 Utilisateurs et roles

Les operations de compte sont reservees a un administrateur actif :

- creation d'un compte avec login, nom complet, role et mot de passe ;
- modification du login et du nom ;
- changement de role ;
- activation et desactivation ;
- reinitialisation du mot de passe.

**Aucun ecran de gestion des comptes n'est livre.** La reinitialisation d'un mot de
passe perdu se fait par restauration d'une sauvegarde, pas par un autre compte.

Le dernier administrateur actif ne peut etre ni desactive ni retrograde. Un compte
desactive ne peut pas se connecter. Chaque mutation est auditee et un echec d'audit
annule la mutation.

| Capacite | ADMIN | COMPTABLE |
|---|---|---|
| Consulter et gerer employes et contrats | Oui | Oui |
| Saisir les elements et calculer | Oui | Oui |
| Valider et cloturer une periode | Oui | Non |
| Archiver un employe | Oui | Non |
| Gerer les comptes (service) | Oui | Non |
| Sauvegarder et restaurer | Oui | Non |
| Consulter le journal `BASE_DONNEES` dans Maintenance | Oui | Non |

Les lignes « Gerer les comptes » et « Consulter le journal » decrivent les services : aucun
ecran dedie n'est livre pour ces deux fonctions en 1.0.

### 11.3 Journal d'audit

Le journal enregistre les connexions, echecs et refus de session, les calculs, les
changements de statut, les mutations d'employes, de contrats, de comptes, les
sauvegardes, restaurations et generations de documents. Il ne contient jamais de mot de
passe ni de hash.

Le journal est en **insertion seule** : les triggers SQLite refusent toute modification et
toute suppression. Le service de consultation est reserve a un administrateur actif, avec
des filtres par utilisateur, action, entite, identifiant et plage de dates, une pagination
bornee et un tri du plus recent au plus ancien. **Aucun ecran de consultation complete
n'est livre en 1.0** : Maintenance affiche uniquement les operations `BASE_DONNEES`
(sauvegarde et restauration) pour un administrateur. Pour le journal complet, l'exploitant
interroge la base en lecture seule selon [`exploitation.md`](exploitation.md). Reference
complete : [`securite-roles-audit.md`](securite-roles-audit.md) et recette
[`recipes/administrer-la-securite.md`](recipes/administrer-la-securite.md).

## 12. Depannage

| Symptome | Cause probable | Action |
|---|---|---|
| « Identifiants invalides. » | Login ou mot de passe incorrect | Verifier la casse, recommencer. Le message ne revele pas si le compte existe. |
| « Compte temporairement verrouille. » | Cinq echecs en moins de quinze minutes | Attendre quinze minutes ; aucun ecran de reinitialisation n'est livre. |
| Aucun compte apres le premier demarrage | Variables de bootstrap absentes | Definir `PAIE237_ADMIN_PASSWORD`, relancer, puis retirer la variable. |
| La connexion echoue apres une reinitialisation | Ancienne session ou ancien mot de passe | Fermer la session, se reconnecter avec le nouveau mot de passe. |
| Periode non modifiable | Statut `CALCULEE`, `VALIDEE` ou `CLOTUREE` | Le service de cycle de vie controle les transitions, mais aucun bouton de cloture ou de remise en brouillon n'est livre ; une periode cloturee est terminale. |
| Sauvegarde refusee | Destination invalide, base vive ou fichiers `-wal` / `-shm` | Choisir un fichier `.db` hors du dossier de la base ; fermer l'autre instance de l'application. |
| Restauration refusee | Fichier absent, vide, corrompu, version inconnue ou journal chaud | Verifier le fichier et utiliser une sauvegarde valide ; ne jamais restaurer la base vive. |
| Le journal d'audit parait incomplet | Maintenance n'affiche que les operations `BASE_DONNEES` | Interroger le journal complet en lecture seule selon [`exploitation.md`](exploitation.md). |
| Contrat refuse | CDD sans date de fin, chevauchement, date future, salaire nul | Corriger le champ signale ; l'ancien contrat reste inchange. |
| Archivage impossible | Profil non administrateur ou fiche deja archivee | Utiliser un compte `ADMIN` actif. |
| Session interrompue | Expiration apres huit heures ou compte modifie | Se reconnecter ; aucune operation partielle n'est conservee. |
| L'application ne demarre pas | Une seconde instance utilise la base, ou la base est plus recente que l'application | Fermer l'autre instance ; installer la version correspondant a la base. Voir [`exploitation.md`](exploitation.md). |
| Mise a jour indisponible dans l'application | Aucune verification automatique n'est executee | Telecharger manuellement la release sur GitHub et verifier le SHA256 ; il n'existe pas d'ecran « A propos ». |
| Windows/macOS bloque l'installation | Artefact non signe | Verifier le SHA256, puis suivre la procedure SmartScreen/Gatekeeper de ce manuel. |

## 13. Bonnes pratiques

1. Un compte nominatif par utilisateur ; jamais de compte partage.
2. Mot de passe conforme a la politique et unique pour PAIE 237.
3. Sauvegarde avant toute mise a jour, tout changement de contrat en masse et toute
   restauration.
4. Ne jamais modifier la base SQLite a la main en production.
5. Ne jamais envoyer une base ou une sauvegarde par messagerie non chiffree.
6. Verifier le statut de la periode avant de saisir ou de valider.
7. Conserver les journaux et les sauvegardes selon la politique de l'entreprise.
8. Tester une restauration sur une copie au moins une fois par trimestre.

## 14. Liens utiles

- [Runbook d'exploitation](exploitation.md)
- [Checklist de release 1.0](release-1.0.md)
- [Securite, roles et audit](securite-roles-audit.md)
- [Recette d'administration de la securite](recipes/administrer-la-securite.md)
- [Regles de paie](domain-paie.md)
- [Procedure de release](release-runbook.md)
- [Smoke tests des paquets](smoke-packages.md)
- [Versionning](versioning.md)
