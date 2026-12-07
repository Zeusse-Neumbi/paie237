# Recette — administrer les roles, les sessions et l'audit

Cette recette donne les gestes d'exploitation. La matrice complete, le modele de menace,
le catalogue des actions et les preuves automatisees sont dans
[`../securite-roles-audit.md`](../securite-roles-audit.md).

## 1. Premier demarrage

```bash
export PAIE237_ADMIN_PASSWORD='<mot de passe fort>'
export PAIE237_COMPTABLE_PASSWORD='<mot de passe fort>'
./mvnw javafx:run
```

- Aucun compte n'est cree sans ces variables ; l'application peut demarrer sans compte
  mais reste inaccessible.
- Politique : 12 points de code minimum, majuscule, minuscule, chiffre, caractere
  special, 72 octets UTF-8 maximum.
- Les valeurs ne doivent jamais etre commitees, affichees dans un ticket ou recopiees
  dans un script partage.

Verifier ensuite la connexion et le journal (`CONNEXION`).

## 2. Recuperer une base avec d'anciens comptes de demonstration

Sans nouveau mot de passe, le bootstrap desactive `admin`/`comptable` qui utilisent
encore `Admin@237`/`Comptable@237` et ecrit
`DESACTIVATION_COMPTE_PAR_DEFAUT`. La connexion avec l'ancien mot de passe echoue.

Pour recuperer l'administration :

1. Definir `PAIE237_ADMIN_PASSWORD` avec un nouveau mot de passe fort.
2. Redemarrer l'application.
3. Verifier `REINITIALISATION_COMPTE_PAR_DEFAUT` dans le journal.
4. Se connecter avec `admin`, puis creer ou reactiver un second administrateur.

## 3. Creer et gerer un compte

Toutes les operations ci-dessous exigent une session d'administrateur actif ; le compte
acteur est relu en base dans la transaction.

| Besoin | Operation | Audit attendu |
|---|---|---|
| Nouveau compte | creation avec login unique et role minimal | `CREATION_UTILISATEUR` |
| Correction du nom ou du login | modification de l'identite | `MODIFICATION_UTILISATEUR` |
| Changement de privilege | changement de role | `CHANGEMENT_ROLE` |
| Suspension | desactivation | `DESACTIVATION_UTILISATEUR` |
| Retour | activation | `ACTIVATION_UTILISATEUR` |
| Mot de passe oublie ou compromis | reinitialisation | `REINITIALISATION_MOT_DE_PASSE` |

Effets :

- un changement de role, une desactivation ou une reinitialisation invalident les
  sessions ouvertes du compte cible tant que le role, l'activation ou le hash ne
  redeviennent pas identiques a ceux de l'ouverture ;
- une reactivation avec le meme hash et le meme role peut donc rendre valide une session
  non expiree : pour une revocation definitive, reinitialiser le mot de passe ;
- le dernier administrateur actif ne peut etre ni desactive ni retrograde ; l'erreur est
  « Impossible de retirer le dernier administrateur actif. » ;
- une operation refusee pour role insuffisant, session expiree, compte desactive ou
  role change produit exactement une entree `SESSION_REFUSEE` ou `SESSION_EXPIREE` et
  aucune mutation.

## 4. Verifier le journal

La consultation est reservee a un administrateur actif. Filtrer par login, action,
entite, identifiant et dates inclusives ; le resultat est trie du plus recent au plus
ancien et limite a 200 lignes.

Points de controle :

- chaque mutation attendue apparait une seule fois, avec l'acteur correct ;
- les refus d'autorisation sont audites ;
- aucune valeur libre ne contient de mot de passe, de hash `$2...` ou de contenu de
  sauvegarde ;
- `UPDATE` et `DELETE` sur `journal_audit` sont rejetes par les declencheurs SQLite.

## 5. Sauvegarder

1. Se connecter en administrateur.
2. Choisir un fichier inexistant dans un dossier existant et inscriptible, hors de la
   base vive et de ses fichiers `-wal`/`-shm`.
3. Appeler `SauvegardeService.sauvegarder(session, destination)`.
4. Verifier l'entree `SAUVEGARDE_BASE` et proteger le fichier produit.

Une erreur de chemin ou de copie est auditee `SAUVEGARDE_BASE_ECHEC` ; le contenu de la
sauvegarde n'est jamais journalise.

## 6. Restaurer

1. Se connecter en administrateur.
2. Choisir une sauvegarde lisible, saine, de version de schema connue, sans journal
   SQLite non vide.
3. Appeler `SauvegardeService.restaurer(session, source)`.
4. Verifier `RESTAURATION_BASE` et la sauvegarde de securite retournee.
5. Se reconnecter si le compte acteur n'existe plus ou si son hash a change.
6. Reverifier les bulletins, les comptes et l'integrite avant de reprendre la paie.

En cas d'echec avant la bascule, la base vive reste intacte. Un echec apres la bascule
remonte la sauvegarde de securite ; si ce retour arriere echoue, la sauvegarde de
securite reste disponible.

## 7. Incident de securite

1. Desactiver les comptes suspects et reinitialiser leurs mots de passe depuis un autre
   administrateur.
2. Filtrer le journal par login, action et plage de dates ; conserver une copie de la
   base et du journal.
3. Si l'integrite est douteuse, restaurer une sauvegarde connue saine.
4. Si plus aucun administrateur n'est actif, appliquer la procedure 5.4 de la reference
   (`PAIE237_ADMIN_PASSWORD` puis redemarrage).
5. Ne jamais transmettre un mot de passe, un hash ou une sauvegarde par un canal non
   maitrise.

## 8. Verifier la couverture securite

```bash
./mvnw test -Dtest=SecurityScenarioTest
./scripts/gates.sh compile
./scripts/gates.sh tests
./scripts/gates.sh coverage
./scripts/gates.sh mutation
```

Le scenario est documente dans
[`../securite-roles-audit.md#8-preuves-automatisees`](../securite-roles-audit.md#8-preuves-automatisees).
