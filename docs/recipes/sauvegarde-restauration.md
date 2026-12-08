# Recette — sauvegarder et restaurer la base SQLite

La sauvegarde et la restauration sont exposees par l'ecran **Maintenance**
(`Route.MAINTENANCE`, accessible depuis la navigation et depuis Parametres). Cet ecran
appelle directement `SauvegardeService` ; il ne copie aucun fichier et n'ecrit aucun
audit lui-meme.

## 0. Parcours interface

1. Ouvrir **Maintenance** dans la navigation (ou « Ouvrir Maintenance » depuis
   Parametres).
2. **Sauvegarder** : le bouton « Choisir… » ouvre un `FileChooser` avec le nom
   `paie237-<horodatage>.db`. « Creer la sauvegarde » lance l'operation dans un `Task` ;
   le chemin absolu cree et l'entree d'audit `SAUVEGARDE_BASE` sont affiches.
3. **Restaurer** : « Choisir un fichier » ouvre un `FileChooser` filtre `.db`.
   « Restaurer la base » ouvre une confirmation destructive qui nomme le fichier, le
   remplacement de toutes les donnees et la sauvegarde de securite. Annuler ferme la
   modale sans operation ni audit.
4. Apres une restauration reussie, le shell revient immediatement a la connexion avec la
   version de schema restauree, le chemin de la sauvegarde de securite et la consigne de
   retour arriere. La navigation, Parametres et Maintenance sont bloques jusqu'a une
   nouvelle connexion : l'ancienne session n'est jamais reutilisee.
5. Le journal d'audit de l'ecran liste les dernieres operations `BASE_DONNEES`. Il ne
   rejoue jamais l'audit : une operation produit exactement une entree par le service.

Un compte non administrateur voit un etat « Acces reserve aux administrateurs » et
aucune action. Une session expiree renvoie a la connexion avec un message, sans operation
partielle.

## 1. Sauvegarder

```java
Path copie = config.sauvegardeService().sauvegarder(session, destination);
```

- `session` doit etre celle d'un administrateur actif ; `SessionService` revalide le
  compte, son role et son hash en base.
- `destination` doit designer un fichier inexistant dans un dossier existant et
  inscriptible. Un dossier, la base vive et ses fichiers `-wal`/`-shm` sont refuses.
- La copie est produite par `VACUUM INTO ?` dans un fichier temporaire, verifiee
  (entete SQLite, `PRAGMA integrity_check`, `PRAGMA user_version`, toutes les tables de
  paie dont `rubrique`, les declencheurs d'audit et l'index unique `ux_contrat_actif`)
  puis renommee atomiquement.
- Le succes et l'echec sont journalises (`SAUVEGARDE_BASE`,
  `SAUVEGARDE_BASE_ECHEC`). Le contenu de la sauvegarde n'est jamais journalise.

## 2. Restaurer

```java
ResultatRestauration resultat = config.sauvegardeService().restaurer(session, source);
```

- `source` doit etre un fichier SQLite lisible, sain, dont la version de schema est
  connue de l'application (version courante ou plus ancienne migrable), sans WAL ni
  journal `-journal` non vide.
- L'application acquiert un verrou inter-processus (`FileChannel.tryLock()` sur
  `<base>.lock`) dans `AppConfig` au demarrage et le conserve jusqu'a la fermeture :
  une seconde instance PAIE 237 ne peut pas ouvrir la meme base. La restauration
  reprend ce verrou, avec le verrou exclusif en memoire, pour toute sa section critique.
- Apres la bascule, les marqueurs eventuels sont nettoyes sous ce verrou puis
  `initialiserSansReprise()` rejoue les migrations. Une reprise automatique de
  restauration n'a lieu qu'au demarrage normal, jamais pendant une restauration active.
- Avant tout remplacement, la base vive est copiee dans
  `<dossier de la base>/sauvegardes/sauvegarde-avant-restauration-<horodatage>-<uuid>.db`.
  **Apres** cette sauvegarde, le WAL est vide (`PRAGMA wal_checkpoint(TRUNCATE)`) et
  ses fichiers annexes sont supprimes ; ils ne peuvent donc pas etre appliques au
  fichier restaure.
- Le fichier candidat est copie, revalide, puis substitue par un unique renommage
  atomique avec remplacement. Si `ATOMIC_MOVE` n'est pas disponible, un marqueur
  `<base>.restauration-en-cours` et une copie `<base>.restauration-bak` permettent une
  reprise automatique au demarrage.
- `Database.initialiserSansReprise()` rejoue les migrations et l'integrite est reverifiee.
  En cas d'echec apres la bascule, la sauvegarde de securite est remontee par renommage
  atomique. Si ce retour arriere echoue, la sauvegarde de securite reste disponible.
- `ResultatRestauration` contient la version source et le chemin de la sauvegarde de
  securite. Les actions `RESTAURATION_BASE` et `RESTAURATION_BASE_ECHEC` sont auditees.

## 3. Garanties

- Aucune connexion applicative persistante : `Database` ouvre une connexion par
  operation. Un `ReentrantReadWriteLock` bloque les operations concurrentes de
  l'instance pendant la bascule et `VerrouInstance` bloque les autres processus.
- Le verrou inter-processus est couvert par un test qui lance un second processus
  detenant `<base>.lock` : l'acquisition dans la JVM de test echoue alors avec un
  message explicite. Les verrous de fichiers etant partages par processus, un test
  dans la meme JVM ne verifierait que le compteur de references.
- Une restauration invalidee (fichier absent, vide, corrompu, hors schema, journal
  chaud ou identique a la base vive) laisse la base en place.
- Aucun secret n'est journalise ; seuls les chemins et les versions de schema
  apparaissent dans l'audit. Le fichier de sauvegarde contient l'integralite de la base
  (donnees de paie et hashes de mots de passe) : il doit etre protege comme la base
  elle-meme.

## 4. Verifier

```bash
./mvnw test -Dtest='SauvegardeSqliteTest,SauvegardeServiceTest'
./scripts/gates.sh tests coverage package
```
