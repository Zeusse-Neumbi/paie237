# Recette — sauvegarder et restaurer la base SQLite

La sauvegarde et la restauration sont des cas d'usage applicatifs sans interface
graphique dans cet increment. Un futur ecran de maintenance peut appeler
`SauvegardeService` directement.

## 1. Sauvegarder

```java
Path copie = config.sauvegardeService().sauvegarder(session, destination);
```

- `session` doit etre celle d'un administrateur actif ; `SessionService` revalide le
  compte, son role et son hash en base.
- `destination` doit designer un fichier inexistant dans un dossier existant et
  inscriptible. Un dossier, la base vive et ses fichiers `-wal`/`-shm` sont refuses.
- La copie est produite par `VACUUM INTO ?` dans un fichier temporaire, verifiee
  (entete SQLite, `PRAGMA integrity_check`, `PRAGMA user_version`, tables de paie)
  puis renommee atomiquement.
- Le succes et l'echec sont journalises (`SAUVEGARDE_BASE`,
  `SAUVEGARDE_BASE_ECHEC`). Le contenu de la sauvegarde n'est jamais journalise.

## 2. Restaurer

```java
ResultatRestauration resultat = config.sauvegardeService().restaurer(session, source);
```

- `source` doit etre un fichier SQLite lisible, sain, dont la version de schema est
  connue de l'application (version courante ou plus ancienne migrable).
- Avant tout remplacement, la base vive est copiee dans
  `<dossier de la base>/sauvegardes/sauvegarde-avant-restauration-<horodatage>-<uuid>.db`.
- Le journal WAL est vide (`PRAGMA wal_checkpoint(TRUNCATE)`) et ses fichiers annexes
  sont supprimes ; si un autre processus utilise la base, la restauration est refusee.
- Le fichier candidat est copie, revalide, puis substitue par renommage atomique.
  `Database.initialiser()` rejoue les migrations et l'integrite est reverifiee.
- En cas d'echec apres la bascule, le fichier d'origine est remis en place. Si ce
  retour arriere echoue aussi, la sauvegarde de securite reste disponible.
- `ResultatRestauration` contient la version source et le chemin de la sauvegarde de
  securite. Les actions `RESTAURATION_BASE` et `RESTAURATION_BASE_ECHEC` sont auditees.

## 3. Garanties

- Aucune connexion applicative persistante : `Database` ouvre une connexion par
  operation. Un `ReentrantReadWriteLock` bloque les operations concurrentes pendant la
  bascule.
- Une restauration invalidee (fichier absent, vide, corrompu, hors schema ou identique
  a la base vive) laisse la base en place.
- Aucun secret n'est journalise ; seuls les chemins et les versions de schema
  apparaissent dans l'audit. Le fichier de sauvegarde contient l'integralite de la base
  (donnees de paie et hashes de mots de passe) : il doit etre protege comme la base
  elle-meme.

## 4. Verifier

```bash
./mvnw test -Dtest='SauvegardeSqliteTest,SauvegardeServiceTest'
./scripts/gates.sh tests coverage package
```
