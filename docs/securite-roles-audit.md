# Securite, roles et audit

Ce document est la reference de securite de PAIE 237 : modele de menace, matrice des
roles, catalogue du journal, procedures d'administration et preuves automatisees.
La recette operationnelle pas-a-pas se trouve dans
[`recipes/administrer-la-securite.md`](recipes/administrer-la-securite.md).

## 1. Perimetre et actifs

Actifs proteges :

- les donnees de paie (employes, contrats, bulletins, etats) ;
- les comptes applicatifs et leurs hashes BCrypt ;
- les sessions ouvertes et leurs decisions d'autorisation ;
- le journal d'audit, en insertion seule ;
- les fichiers de sauvegarde, qui contiennent l'integralite de la base.

Limites de confiance :

| Frontiere | Confiance | Hors perimetre |
|---|---|---|
| Interface JavaFX | non fiable : toute action passe par un service applicatif | —
| Services applicatifs | appliquent la matrice, la session et l'audit | —
| Fichier SQLite et dossier de sauvegarde | proteges par l'OS et les droits du compte systeme | attaquant local avec acces disque, dump memoire, acces physique |
| Comptes bootstrap | fournis par l'exploitant via l'environnement | stockage des secrets par l'exploitant |

Un utilisateur qui peut lire ou modifier directement le fichier SQLite contourne
l'application : les controles decrits ici supposent un poste et un compte systeme
maitrises.

## 2. Matrice des roles

Les roles sont `ADMIN` et `COMPTABLE`. Le role porte par une `Session` n'est qu'un
affichage : chaque operation sensible relit le compte en base via `SessionService`.

| Operation sensible | ADMIN actif | COMPTABLE actif | Sans session | Session expiree | Compte retrograde | Compte desactive |
|---|---|---|---|---|---|---|
| Gestion des comptes : creer, lister, trouver, modifier, changer le role, activer/desactiver, reinitialiser | autorise | refuse | refuse | refuse | refuse | refuse |
| Calcul et recalcul d'une periode | autorise | autorise | refuse | refuse | refuse | refuse |
| Validation d'une periode (`VALIDEE`) | autorise | refuse | refuse | refuse | refuse | refuse |
| Cloture d'une periode (`CLOTUREE`) | autorise | refuse | refuse | refuse | refuse | refuse |
| Consultation des periodes, bulletins et etats | autorise | autorise | refuse | refuse | refuse | refuse |
| Creation et modification d'un employe | autorise | autorise | refuse | refuse | refuse | refuse |
| Archivage d'un employe | autorise | refuse | refuse | refuse | refuse | refuse |
| Creation, changement et cloture d'un contrat | autorise | autorise | refuse | refuse | refuse | refuse |
| Consultation du journal d'audit | autorise | refuse | refuse | refuse | refuse | refuse |
| Sauvegarde de la base | autorise | refuse | refuse | refuse | refuse | refuse |
| Restauration de la base | autorise | refuse | refuse | refuse | refuse | refuse |

Regles communes :

- Un refus d'autorisation produit une entree `SESSION_REFUSEE` (ou
  `SESSION_EXPIREE`) et aucune mutation metier.
- Une promotion comme une retrogradation invalident la session ouverte : le role en
  base doit rester identique a celui de l'ouverture.
- Une reinitialisation de mot de passe invalide toutes les sessions du compte cible :
  le hash en base doit rester identique a celui de l'ouverture.
- Une desactivation invalide la session tant que le compte reste desactive. Une
  reactivation avec le meme hash et le meme role peut rendre une session non expiree de
  nouveau valide : pour une revocation definitive, reinitialiser le mot de passe (ou
  attendre l'expiration). Voir les risques residuels en section 7.
- Le dernier administrateur actif ne peut etre ni desactive ni retrograde. La garde est
  une mise a jour conditionnelle atomique (`BEGIN IMMEDIATE`), pas un simple comptage
  applicatif.

## 3. Cycle de vie de la session

| Etape | Controle | Effet |
|---|---|---|
| Connexion | login, politique de mot de passe, verrouillage, hash BCrypt | cree une session de 8 heures au plus |
| Verification | `SessionService.revalider` / `revaliderAdministrateur` | relit le compte, verifie expiration, activation, hash et role |
| Refus | session absente, expiree, compte inconnu/desactive, hash ou role modifie | `AccesRefuseException`, audit, aucune ecriture metier |
| Deconnexion | `AuthentificationService.deconnecter` | audit `DECONNEXION` ; la session doit etre abandonnee par l'appelant |
| Revocation concurrente | desactivation, retrogradation ou reset pendant une operation | la transaction est annulee et le refus est re-audite apres le rollback |

Une session expiree est refusee avant toute lecture en base. Un compte desactive ou
retrograde est refuse meme si la session n'a pas encore atteint sa date d'expiration.

## 4. Catalogue du journal d'audit

Le journal est en insertion seule. Chaque mutation sensible et chaque refus
d'autorisation produisent exactement une entree, dans la meme transaction que la
mutation quand celle-ci reussit.

| Evenement | Action | Entite | Cardinalite |
|---|---|---|---|
| Connexion reussie | `CONNEXION` | `UTILISATEUR` | 1 par connexion |
| Login ou mot de passe invalide | `ECHEC_CONNEXION` | `UTILISATEUR` | 1 par tentative |
| Compte inactif, verrouille ou modifie pendant la connexion | `CONNEXION_REFUSEE` | `UTILISATEUR` | 1 par tentative |
| Session absente, inconnue, desactivee, retrogradee ou reinitialisee | `SESSION_REFUSEE` | `UTILISATEUR` | 1 par refus |
| Session arrivee a echeance | `SESSION_EXPIREE` | `UTILISATEUR` | 1 par refus |
| Deconnexion | `DECONNEXION` | `UTILISATEUR` | 1 par appel |
| Creation, modification, changement de role, activation, desactivation, reset | `CREATION_UTILISATEUR`, `MODIFICATION_UTILISATEUR`, `CHANGEMENT_ROLE`, `ACTIVATION_UTILISATEUR`, `DESACTIVATION_UTILISATEUR`, `REINITIALISATION_MOT_DE_PASSE` | `UTILISATEUR` | 1 par mutation effective |
| Creation, modification, archivage d'un employe | `CREATION_EMPLOYE`, `MODIFICATION_EMPLOYE`, `ARCHIVAGE_EMPLOYE` | `EMPLOYE` | 1 par mutation effective |
| Creation, changement, cloture d'un contrat | `CREATION_CONTRAT`, `CHANGEMENT_CONTRAT`, `CLOTURE_CONTRAT` | `CONTRAT` | 1 par mutation effective |
| Transition de periode, calcul compris | `CHANGEMENT_STATUT_PERIODE` | `PERIODE_PAIE` | 1 par transition, statut avant/apres |
| Generation PDF / export Excel | `GENERATION_BULLETIN_PDF`, `EXPORT_ETAT_PAIE_EXCEL` | `BULLETIN`, `PERIODE_PAIE` | 1 par document genere |
| Sauvegarde reussie / echouee | `SAUVEGARDE_BASE`, `SAUVEGARDE_BASE_ECHEC` | `BASE_DONNEES` | 1 par tentative |
| Restauration reussie / echouee | `RESTAURATION_BASE`, `RESTAURATION_BASE_ECHEC` | `BASE_DONNEES` | 1 par tentative |
| Neutralisation d'un ancien compte par defaut | `DESACTIVATION_COMPTE_PAR_DEFAUT`, `REINITIALISATION_COMPTE_PAR_DEFAUT` | `UTILISATEUR` | 1 par compte corrige |

Le journal ne contient jamais de mot de passe, de hash, de sel ni de contenu de
sauvegarde : seuls les identifiants, les statuts avant/apres, les resumes metier et les
chemins de fichiers sont traces. Les lectures ne sont pas journalisees, y compris la
consultation du journal : le journal trace les mutations et les evenements de securite,
pas chaque lecture, pour eviter une croissance illimitee et une amplification de
l'audit. C'est une limite assumee, documentee en section 7.

L'immutabilite est garantie par les declencheurs SQLite `trg_audit_no_update` et
`trg_audit_no_delete` : toute tentative `UPDATE` ou `DELETE` leve
`journal_audit immuable`. Le port `JournalAuditRepository` n'expose que
`enregistrer` et `rechercher`.

## 5. Administration des comptes

### 5.1 Premier demarrage

Aucun compte ni mot de passe par defaut n'est embarque. Definir
`PAIE237_ADMIN_PASSWORD` et/ou `PAIE237_COMPTABLE_PASSWORD` avant le premier demarrage.
Les valeurs doivent respecter la politique : 12 points de code minimum, majuscule,
minuscule, chiffre, caractere special, 72 octets UTF-8 maximum. Le compte n'est cree
que si le login n'existe pas deja ; les mots de passe ne sont jamais journalises.

Si aucun compte n'est cree, l'application demarre mais reste inaccessible : definir au
moins `PAIE237_ADMIN_PASSWORD` puis redemarrer.

### 5.2 Anciens comptes de demonstration

Une base qui contient encore `admin` / `Admin@237` ou `comptable` / `Comptable@237` est
migree automatiquement :

1. sans nouveau mot de passe, le compte est desactive, son hash remplace par une valeur
   inutilisable et l'action `DESACTIVATION_COMPTE_PAR_DEFAUT` est auditee ;
2. avec un nouveau mot de passe explicite, le compte est reactive, son hash remplace et
   l'action `REINITIALISATION_COMPTE_PAR_DEFAUT` est auditee.

Si la migration laisse zero administrateur actif, definir `PAIE237_ADMIN_PASSWORD` puis
redemarrer : le compte `admin` est reactive et reinitialise. Verifier ensuite la
connexion et le journal avant de poursuivre.

### 5.3 Cycle de vie d'un compte

| Action | Procedure | Effet de securite |
|---|---|---|
| Creer | administrateur actif, login unique, mot de passe fort, role minimal | audit `CREATION_UTILISATEUR` |
| Modifier l'identite | administrateur actif | audit `MODIFICATION_UTILISATEUR` |
| Changer le role | administrateur actif ; refus si dernier admin | audit `CHANGEMENT_ROLE`, session du compte cible invalidee |
| Desactiver | administrateur actif ; refus si dernier admin | audit `DESACTIVATION_UTILISATEUR`, session invalidee |
| Reactiver | administrateur actif | audit `ACTIVATION_UTILISATEUR`, reconnexion obligatoire |
| Reinitialiser le mot de passe | administrateur actif, politique verifiee | audit `REINITIALISATION_MOT_DE_PASSE`, sessions du compte invalidees |

Une reinitialisation ou une desactivation concurrente avec une connexion en cours est
detectee dans la transaction finale : la tentative echoue avec `CONNEXION_REFUSEE`.

### 5.4 Urgence : plus aucun administrateur actif

1. Definir `PAIE237_ADMIN_PASSWORD` avec un mot de passe fort.
2. Redemarrer l'application : le bootstrap reactive `admin` s'il a ete neutralise.
3. Se connecter, verifier le journal (`REINITIALISATION_COMPTE_PAR_DEFAUT`), puis
   recreer ou reactiver un second administrateur.
4. Ne jamais reutiliser un ancien mot de passe de demonstration.

## 6. Sauvegarde, restauration et audit

### 6.1 Sauvegarde

- Reservee a un administrateur actif revalide en base.
- Destination : fichier inexistant dans un dossier existant et inscriptible ; la base
  vive et ses fichiers `-wal`/`-shm` sont refuses.
- Copie coherente par `VACUUM INTO`, verification de l'integrite, du schema, des tables,
  des declencheurs d'audit et de l'index `ux_contrat_actif`.
- Succes et echec sont audites (`SAUVEGARDE_BASE`, `SAUVEGARDE_BASE_ECHEC`) ; seuls les
  chemins apparaissent, jamais le contenu.

### 6.2 Restauration

- Reservee a un administrateur actif.
- Une sauvegarde de securite de la base vive est creee avant remplacement.
- Le candidat est revalide avant et apres copie ; un echec avant la bascule laisse la
  base intacte.
- Apres restauration, les sessions sont revalidees contre la base restauree : un compte
  absent, desactive ou dont le hash a change doit se reconnecter.
- Succes et echec sont audites (`RESTAURATION_BASE`, `RESTAURATION_BASE_ECHEC`).

Proteger le dossier de sauvegarde comme la base elle-meme : un fichier de sauvegarde
contient les donnees de paie et les hashes de mots de passe.

### 6.3 Consultation de l'audit

- Reservee a un administrateur actif revalide en base.
- Filtres : utilisateur, login, action, entite, identifiant d'entite, dates inclusives.
- Pagination bornee a 200 lignes (50 par defaut), tri du plus recent au plus ancien.
- Lecture seule : aucune mise a jour ni suppression n'est exposee.
- Le DTO ne transporte ni mot de passe ni hash.

### 6.4 Reponse a incident

1. Desactiver le ou les comptes suspects (ou changer leur role) ; chaque action est
   auditee et invalide leurs sessions.
2. Reinitialiser leurs mots de passe ; verifier les entrees `SESSION_REFUSEE`,
   `CONNEXION`, `ECHEC_CONNEXION` et les mutations sensibles par login et par date.
3. Preserver une copie de la base et du journal avant toute restauration ou
   modification.
4. Si l'integrite de la base est suspecte, restaurer une sauvegarde connue saine depuis
   un compte administrateur, puis verifier les comptes et les bulletins restaures.
5. Si le dernier administrateur est compromis ou indisponible, utiliser la procedure
   d'urgence 5.4 depuis le poste maitrise, puis recreer un second administrateur.
6. Ne jamais communiquer un mot de passe, un hash ou le contenu d'une sauvegarde dans un
   ticket ou un journal.

## 7. Risques residuels

- **Acces local au fichier** : un attaquant avec acces au fichier SQLite ou aux
  sauvegardes peut lire les hashes, modifier les donnees ou supprimer les declencheurs.
  La protection repose sur les droits OS, le chiffrement disque et la maitrise du poste.
- **Pas de chiffrement applicatif au repos** : la base et les sauvegardes ne sont pas
  chiffrees par PAIE 237.
- **Pas de chaine cryptographique d'audit** : les declencheurs empechent les mises a jour
  et suppressions SQL, mais un attaquant avec acces DDL peut les retirer. Aucune
  signature ou horodatage externe n'est fourni.
- **Lectures non auditees** : la consultation de l'audit, les listes et les dossiers ne
  creent pas d'entree ; seules les mutations et les evenements d'authentification sont
  traces.
- **Reactivation d'une session non expiree** : la validite d'une session repose sur
  l'etat courant du compte (activation, hash, role). Desactiver un compte invalide sa
  session, mais le reactiver avec le meme hash et le meme role rend de nouveau valide
  une session qui n'a pas encore expire. Pour une revocation definitive, reinitialiser
  le mot de passe, qui change le hash et invalide toutes les sessions du compte.
- **Pas de MFA ni de limitation par IP** : la protection contre le vol de mot de passe
  repose sur la politique, le verrouillage 5 echecs / 15 minutes et la revocation de
  session. Le verrouillage peut etre exploite pour generer un deni de service temporaire.
- **Mot de passe en clair en memoire** pendant le hachage : aucune effacement memoire
  garanti par la JVM.
- **Interface non couverte par ce scenario** : les tests sont au niveau des services,
  sans toolkit JavaFX. L'interface doit rester un appelant des services, jamais une
  seconde couche d'autorisation.
- **Retention et export de l'audit non implementes** : la consultation est paginee et
  filtree, sans purge, archivage signe ni export dedie.
- **Sauvegardes** : elles contiennent les hashes et les donnees de paie ; leur
  confidentialite depend entierement de l'exploitant.

## 8. Preuves automatisees

Scenario principal :
`src/test/java/cm/paie237/scenario/SecurityScenarioTest.java`.

| Test | Ce qui est prouve |
|---|---|
| `appliqueLaMatriceDesRolesSurLesOperationsSensibles` | ADMIN/COMPTABLE sur comptes, calcul, validation, cloture, employe, contrat, audit et une entree par mutation |
| `refuseLesSessionsExpireesRetrogradesEtDesactivees` | sessions expiree, retrogradee, promue, desactivee, reinitialisee, absente et compte inconnu |
| `revoqueLaSessionPendantLeCalculSansAltererLaPaie` | revocation entre la verification et la transaction, rollback des bulletins et du statut, un seul refus audite |
| `protegeLeDernierAdministrateurEtLeJournalEstImmuable` | garde du dernier admin, auto-retrogradation, `UPDATE`/`DELETE` refuses par les declencheurs |
| `restreintLaSauvegardeEtLaRestaurationALAdministrateur` | refus COMPTABLE, succes ADMIN, sauvegarde de securite et audit |
| `migreLesComptesParDefautEtAppliqueLaPolitiqueDeMotDePasse` | politique a la creation/reset, invalidation de session, neutralisation et recuperation des anciens comptes |

Tests complementaires : `SessionServiceTest`, `AuthentificationSecuriteTest`,
`ConsultationAuditServiceTest`, `UtilisateurServiceTest`, `SauvegardeServiceTest`,
`PeriodePaieServiceTest`, `PaieServiceTest`, `DatabaseTest` et
`PolitiqueMotDePasseTest`.

Commandes de verification :

```bash
./mvnw test -Dtest=SecurityScenarioTest
./scripts/gates.sh compile
./scripts/gates.sh tests
./scripts/gates.sh coverage
./scripts/gates.sh mutation
```

Le scenario utilise une base SQLite temporaire reelle, les vrais repositories, BCrypt
et les services applicatifs. Aucun mock ne remplace un controle de securite ; aucun
toolkit JavaFX n'est demarre.
