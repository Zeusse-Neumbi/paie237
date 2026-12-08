# Release 1.0.0 - checklist, procedure et limites

Ce document prepare la publication de **PAIE 237 1.0.0**. Il ne cree aucun tag et ne
remplace pas le [`runbook de release`](release-runbook.md) : il fixe les conditions de
sortie, la procedure exacte et les limites a accepter avant le tag.

> **Statut a la redaction.** La documentation est prete, mais la version 1.0 n'est pas
> publiee. Plusieurs ecrans restent a livrer (voir le tableau ci-dessous).
> Le tag `v1.0.0` ne doit etre cree qu'apres la checklist complete et la validation du
> mainteneur. La PR de documentation utilise `Refs #42`, pas `Closes`, puisque la release
> reste a faire.

## 1. Conditions de sortie (Go / No-Go)

| Condition | Critere | Etat |
|---|---|---|
| Perimetre fonctionnel | Tous les parcours P0/P1 livres ou limites explicitement acceptees | A verifier |
| Employes et contrats | Creation, modification, contrats, historique, archivage admin | Disponible |
| Saisie des elements | Ecran #28 fusionne et recette | Disponible |
| Calcul et validation | Ecran #62 fusionne et recette | Disponible |
| Etat des paies | Table, totaux, variance, validation | Disponible |
| Documents | PDF et Excel generes depuis l'interface #32 | Disponible |
| Parametres | Ecran #35 livre, modales et etats #63 sans affordance factice | Partiel (#35) |
| Sauvegarde/restauration | Coeur #39 et ecran #86 livres | Disponible |
| Comptes, roles, audit | Services et ecrans disponibles ou limite acceptee | Services livres, aucun ecran dedie |
| Qualite | `./scripts/gates.sh all` PASS sur Linux | A executer |
| CI | Checks requis verts sur la PR de release | A verifier |
| Installateurs | DEB, MSI, DMG construits, verifies et installes | A verifier |
| Documentation | Manuel, exploitation, release et CHANGELOG a jour | Disponible |
| Securite | Aucun secret, aucune base ni fichier genere dans le diff | A verifier |

Un « En cours » n'est pas un feu vert. Si le perimetre est reduit, la decision doit etre
explicite, datee et reportee dans les limites connues de ce document et dans le
`CHANGELOG.md`.

## 2. Perimetre de la version 1.0

### 2.1 Livre et verifiable

- Installation native DEB, MSI, DMG et image applicative avec runtime Java embarque.
- Bootstrap des comptes par variables d'environnement, sans mot de passe par defaut.
- Connexion, politique de mot de passe, verrouillage apres cinq echecs, session de huit
  heures, revalidation en base et journal d'audit.
- Tableau de bord, selecteur de periode, KPI et alertes calculees.
- Employes : recherche, filtres, creation, modification, archivage admin.
- Contrats : contrat actif, historique, creation, changement atomique et cloture.
- Moteur de paie : brut, CNPS, CFC, FNE, AT, IRPP, CAC, net, cout employeur, cas de
  reference T7 a T12.
- Cycle de vie des periodes : brouillon, calculee, validee, cloturee, avec roles et
  transitions controlees.
- Ecrans **Elements de paie**, **Calcul de la paie**, **Etat des paies** et
  **Fiches de paie / documents**.
- Commentaires d'elements de paie persistants et editables sur une periode brouillon,
  avec une limite de 500 caracteres (#91).
- Generation PDF des bulletins et export Excel de l'etat des paies depuis les fiches.
- Sauvegarde et restauration SQLite verifiees cote services, avec verrou d'instance,
  sauvegarde de securite et bascule atomique.
- Consultation du journal d'audit cote service, avec filtres et pagination.
- Gestion des comptes et des roles cote service, avec protection du dernier
  administrateur.
- Installateurs non signes par defaut, checksums, attestations et manifeste de mise a
  jour.
- Smoke tests des paquets natifs.

### 2.2 En cours ou non expose dans l'interface

| Sujet | Reference | Impact 1.0 |
|---|---|---|
| Gestion des utilisateurs | Services #34 | Aucun ecran dedie ; pas de reinitialisation par un autre administrateur. |
| Consultation du journal d'audit | Service #36 | Aucun ecran dedie ; consultation par l'exploitant en lecture seule. |
| Cloture et remise en brouillon d'une periode | Cycle de vie | Transitions disponibles cote service, sans bouton dans l'interface. |
| Creation manuelle d'une periode | Cycle de vie | Seule la periode du mois courant est creee automatiquement. |
| Modales et etats transverses | #63 | Les ecrans Parametres (#35) et Maintenance (#86) sont livres ; les modales et etats transverses restent a completer. |
| Chantier UI/UX et captures | #55, #61 | Refonte et recette de fidelite non closes ; les captures de reference existent. |
| Mise a jour automatique | #40 | Aucune installation automatique ; verification et telechargement manuels. |

Les services deja livres existent et sont testes. Cela ne remplace pas une interface
utilisateur : ne presentez pas une fonction comme disponible si l'ecran n'existe pas.

## 3. Checklist de release

### 3.1 Documentation

- [ ] `docs/manuel-utilisateur.md` relu et a jour apres fusion des ecrans.
- [ ] `docs/exploitation.md` relu, commandes executees sur une base de recette.
- [ ] `docs/release-1.0.md` a jour (statuts et limites).
- [ ] `README.md`, `docs/index.md` et liens internes valides.
- [ ] `CHANGELOG.md` : section `[Unreleased]` complete avant la PR de release.
- [ ] Aucune capture, base locale, archive ou fichier genere dans le diff.
- [ ] Aucun secret, mot de passe, hash ou certificat dans le diff.

### 3.2 Fonctionnel

- [ ] Bootstrap `admin` et `comptable` sur une base neuve.
- [ ] Connexion, deconnexion, expiration et verrouillage apres cinq echecs.
- [ ] Creation, modification et archivage d'un employe par un `ADMIN`.
- [ ] Creation, changement et cloture d'un contrat ; historique conserve.
- [ ] Saisie des elements sur une periode `BROUILLON` ; refus sur periode figee.
- [ ] Calcul d'une periode et controle des valeurs de reference (300 000 -> net 267 269,
      cout 346 350).
- [ ] Validation reservee a `ADMIN` ; refus d'un `COMPTABLE`.
- [ ] Etat des paies, totaux et variance.
- [ ] PDF d'un bulletin et export Excel de l'etat.
- [ ] Sauvegarde, restauration et sauvegarde de securite sur une base de recette.
- [ ] Consultation de l'audit et absence de mot de passe/hash dans le journal.
- [ ] Comportement d'une session expiree ou d'un compte desactive.

### 3.3 Qualite et CI

- [ ] `./scripts/gates.sh all` retourne `PASS` sur Linux.
- [ ] `./mvnw verify` passe sans erreur.
- [ ] `./scripts/gates.sh version` est `PASS`.
- [ ] CI `Gates`, `Conventional Commits`, `Dependency review` et `CodeQL` verts.
- [ ] Tests Windows/macOS verts sur `main` ou sur la PR de release.
- [ ] Aucun gate contourne, aucun test affaibli, aucun resultat de reference modifie.

### 3.4 Packaging

- [ ] `./scripts/gates.sh package` produit le DEB et l'image applicative Linux.
- [ ] `./scripts/smoke-package.sh --skip-build` est `PASS`.
- [ ] MSI construit et smoke en CI Windows.
- [ ] DMG construit et smoke en CI macOS.
- [ ] Installation reelle du DEB sur une VM Linux propre.
- [ ] Installation reelle du MSI sur une VM Windows propre.
- [ ] Installation reelle du DMG sur une VM macOS propre.
- [ ] Verification du SHA256, de l'attestation et du manifeste de mise a jour.
- [ ] Statut de signature lu dans le resume du job et rapporte tel quel.

### 3.5 Release

- [ ] PR de release relue et mergee en squash.
- [ ] Tag `v1.0.0` cree depuis `main` avec `./scripts/tag-release.sh`.
- [ ] Workflow `release.yml` vert sur les trois systemes.
- [ ] Release GitHub contient les six archives, `SHA256SUMS` et
      `mise-a-jour.properties`.
- [ ] Notes de release publiees et limites connues rappelees.
- [ ] Issue #42 et epic #18 mises a jour apres publication.
- [ ] Branche de release supprimee apres merge.

## 4. Procedure de version et de tag

Prerequis : `main` propre, a jour, CI verte, `CHANGELOG.md` complet.

```bash
git switch main
git pull --ff-only
./scripts/prepare-release.sh 1.0.0
```

Le script :

1. verifie l'arbre propre et `main` a jour ;
2. execute `./scripts/gates.sh all` ;
3. passe `pom.xml` en `1.0.0` ;
4. insere `## [1.0.0] - AAAA-MM-JJ` dans `CHANGELOG.md` ;
5. cree `release/v1.0.0`, commit, push et ouvre la PR de release.

Merger la PR en squash, puis :

```bash
git switch main
git pull --ff-only
./scripts/tag-release.sh v1.0.0
```

Le script verifie que `v1.0.0` correspond a `pom.xml`, refuse un `-SNAPSHOT` et pousse le
tag. Le workflow `release.yml` construit alors les installateurs et publie la release.

Surveillance :

```bash
gh run list --workflow release.yml --limit 1
gh run watch <run-id>
```

Un declenchement manuel (`gh workflow run release.yml`) construit les artefacts sans
publier de release, car le job de publication exige un tag `v*`.

Apres publication, reprendre le developpement :

```bash
./scripts/next-iteration.sh 1.0.1-SNAPSHOT
```

Choisir `1.1.0-SNAPSHOT` si la prochaine iteration contient une evolution fonctionnelle
plutot qu'un correctif.

## 5. Verification des artefacts

```bash
gh release download v1.0.0 --dir paie237-v1.0.0
cd paie237-v1.0.0
sha256sum -c SHA256SUMS
cat mise-a-jour.properties
```

Verifications par systeme :

```bash
# Linux
dpkg-deb -I paie237-linux.deb
sudo dpkg -i paie237-linux.deb
/opt/paie237/bin/PAIE237

# Windows (PowerShell)
Get-FileHash .\paie237-windows.msi -Algorithm SHA256
signtool verify /pa /v .\paie237-windows.msi

# macOS
codesign --verify --deep --strict --verbose=2 /Applications/PAIE237.app
spctl --assess --type execute --verbose=2 /Applications/PAIE237.app
```

Sur une release **non signee**, `signtool verify` et `codesign` echouent : c'est attendu.
Ne pas conclure a un artefact corrompu sans avoir verifie le SHA256 et le resume de
signature du workflow.

Provenance et manifeste :

```bash
gh attestation verify paie237-linux.deb --repo Zeusse-Neumbi/paie237
gh attestation verify mise-a-jour.properties --repo Zeusse-Neumbi/paie237
curl -fsSL https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties
```

Controler :

- `version=1.0.0` et `tag=v1.0.0` ;
- chaque `asset.*.url` repond en HTTPS ;
- chaque `asset.*.sha256` correspond au fichier telecharge ;
- `release.url` ouvre la bonne page.

## 6. Verification d'installation

Pour chaque systeme disponible :

1. Partir d'une VM ou d'un compte propre, sans Java installe.
2. Installer l'artefact.
3. Verifier l'avertissement de signature et le SHA256.
4. Lancer depuis le menu ou l'application.
5. Verifier que le dossier de donnees est cree au bon endroit.
6. Provisionner un compte admin avec `PAIE237_ADMIN_PASSWORD`.
7. Se connecter, creer un employe et un contrat.
8. Executer le parcours de paie livre (saisie, calcul, validation, documents).
9. Sauvegarder, restaurer sur une copie et verifier l'integrite.
10. Desinstaller et verifier que les donnees ne sont pas supprimees par l'installateur.

Windows et macOS ne sont pas verifiables localement depuis Linux : utiliser les
workflows `smoke-packages.yml` et `release.yml`, puis une VM propre pour l'installation
reelle.

## 7. Limites connues de la 1.0

### 7.1 Interface et fonctions

- Les ecrans **Utilisateurs** et **Audit** ne sont pas livres. Les ecrans **Parametres**
  (#35) et **Maintenance** (#86) sont livres, mais les modales et etats transverses
  (#63) restent a completer ; les services de comptes (#34) et d'audit (#36) existent,
  mais l'utilisateur ne peut pas les piloter depuis l'interface.
- La cloture et la remise en brouillon d'une periode existent cote service, sans bouton
  dans l'interface livree.
- Le chantier UI/UX (#55) n'est pas clos : les captures finales et la checklist de
  fidelite restent a completer (#61).
- La documentation de release (#42) reste a finaliser avant le tag : manuel,
  exploitation et cette checklist seront relus apres les derniers ecrans.
- Aucune mise a jour automatique : le manifeste est publie mais n'est pas appele au
  demarrage ; l'ecran « A propos » reste a livrer.
- Aucune creation manuelle de periode historique n'est exposee : l'application cree la
  periode du mois courant. Une regularisation de paie anterieure n'est pas prise en
  charge.
- Aucune reouverture, regularisation ou prorata d'une periode validee/cloturee.
- Les revues de variance du calcul sont memorisees pour la duree de l'application, pas
  persistees entre sessions (#62).
- Aucun ecran de gestion des sauvegardes planifiees, de retention ou de chiffrement.
- Aucune reinitialisation officielle du mot de passe d'un administrateur hors session
  administrateur ni d'ecran de gestion des comptes. La recuperation 1.0 se fait par
  restauration d'une sauvegarde dont le mot de passe `admin` est connu.

### 7.2 Securite et exploitation

- Les installateurs sont **non signes par defaut** : SmartScreen (Windows) et Gatekeeper
  (macOS) peuvent avertir ou bloquer.
- Le DEB n'est pas signe et aucun depot APT n'est publie.
- Le manifeste de mise a jour n'est pas signe par une cle du projet ; il repose sur
  HTTPS, l'attestation GitHub et les SHA256.
- La base SQLite n'est pas chiffree au repos. Utiliser le chiffrement disque du poste et
  proteger les sauvegardes.
- Le modele est mono-poste : une seule instance par base, pas de multi-utilisateur
  concurrent sur le meme fichier.
- Windows et macOS ne sont pas verifiables par `./scripts/gates.sh package` sur Linux ;
  seuls les workflows CI et les VM permettent la validation.
- Le smoke test ne teste que le demarrage et le schema, pas la connexion, la paie,
  l'installation MSI/DMG, la mise a jour ni la signature.
- macOS : le bundle utilise `1.MINEUR.CORRECTIF` lorsque la version Maven commence par
  `0`. Pour `1.0.0`, le bundle et la version Maven sont alignes ; le mapping reste a
  revoir avant une version majeure `2`.

### 7.3 Support et donnees

- Aucune synchronisation cloud, aucun serveur central, aucune reprise automatique
  multi-poste.
- Aucune sauvegarde planifiee integree : la planification est a la charge de
  l'exploitant.
- Aucun chiffrement des sauvegardes par l'application.
- Aucune purge ou retention automatique des sauvegardes.

## 8. Rollback

### 8.1 Avant le tag

- Si un gate, un test d'installation ou une verification d'artefact echoue : ne pas
  tagger.
- Fermer la PR de release, corriger sur une branche dediee, relancer les gates.
- Ne jamais forcer la version ou le tag pour « passer » un echec.

### 8.2 Apres le tag

- Ne jamais supprimer ni deplacer un tag publie.
- En cas de regression, publier `1.0.1` avec un correctif et documenter l'incident dans
  `CHANGELOG.md` (section `Fixed`).
- Ne jamais remplacer un artefact publie a la main : les checksums et attestations
  deviendraient faux.
- Si la release est inutilisable, la marquer comme pre-release ou retirer sa mise en
  avant, sans supprimer le tag, et publier un correctif.
- Pour un retour applicatif, restaurer la base sauvegardee avant la mise a jour avec
  l'installateur precedent. Une base migree peut etre refusee par une version plus
  ancienne.

## 9. Apres la publication

- [ ] Verifier la release GitHub et les six archives.
- [ ] Telecharger et verifier `SHA256SUMS` et `mise-a-jour.properties`.
- [ ] Installer sur au moins un systeme de chaque famille disponible.
- [ ] Mettre a jour l'issue #42 et l'epic #18.
- [ ] Mettre a jour `docs/planning.md` si le perimetre ou les milestones changent.
- [ ] Lancer `./scripts/next-iteration.sh 1.0.1-SNAPSHOT` (ou `1.1.0-SNAPSHOT`).
- [ ] Archiver les preuves : checksums, attestations, resume de signature, resultats
      d'installation.
- [ ] Organiser le retour d'experience et planifier les ecrans restants.

## 10. Ce qui reste avant de tagger

1. Recetter les modales et etats transverses #63 ; les ecrans Parametres (#35) et
   Maintenance (#86) sont livres.
2. Livrer ou accepter explicitement l'absence d'ecran de gestion des comptes et d'audit ;
   les services #34/#36 sont livres.
3. Completer les captures finales et la checklist de fidelite (#61).
4. Mettre a jour le tableau d'etat du manuel et les limites de ce document.
5. Executer `./scripts/gates.sh all`, verifier la CI et les installations sur VM.
6. Completer `CHANGELOG.md`, lancer `./scripts/prepare-release.sh 1.0.0`, merger la PR
   de release, puis `./scripts/tag-release.sh v1.0.0`.

Tant que ces points ne sont pas faits, la version 1.0 reste **planifiee**, pas publiee.
