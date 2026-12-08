# Release 1.0.0 - checklist, procedure et limites

Ce document fixe les conditions de sortie de **PAIE 237 1.0.0**, la procedure de tag et
les limites acceptees. La procedure operatoire detaillee (build, publication, reprise et
signature optionnelle) est dans [`release-runbook.md`](release-runbook.md).

> **Etat au 2026-12-08.** Le perimetre fonctionnel est livre depuis la v0.5.0 (#63, #61,
> #86, #35) et la documentation 1.0 est mergee via la PR
> [#128](https://github.com/Zeusse-Neumbi/paie237/pull/128) (#42). La version **1.0.0 n'est
> pas encore publiee**. Le tag `v1.0.0` sera cree apres le merge de la PR de release
> `release/v1.0.0` (#125). La publication et la verification des archives se font **apres
> le tag**, dans l'ordre de la section 10. Aucune installation sur VM propre Windows ou
> macOS n'est revendiquee par cette documentation ; voir la limite CI-only de la section 7.2.

## 1. Conditions de sortie (Go / No-Go)

| Condition | Critere | Etat | Date | Preuve | Responsable |
|---|---|---|---|---|---|
| Perimetre fonctionnel | Parcours P0/P1 livres ou limites explicitement acceptees | **Go** | 2026-12-08 | #28, #35, #61, #62, #63 et #86 fermees ; `CHANGELOG.md` [0.5.0] ; section 2.2 | Mainteneur |
| Employes et contrats | Creation, modification, contrats, historique, archivage admin | **Go** | 2026-12-08 | `EmployeContratScenarioTest`, `ContratServiceTest` ; #22/#23 | CI + mainteneur |
| Saisie, calcul et validation | Elements, moteur, cycle de vie, etat des paies, recu de validation | **Go** | 2026-12-08 | `PaieScenarioTest`, `MoteurPaieStandardTest` (300 000 -> net 267 269, cout 346 350), `ControlePaieServiceTest` | CI + mainteneur |
| Documents | PDF des bulletins et export Excel depuis les fiches | **Go** | 2026-12-08 | `DocumentScenarioTest`, `BulletinPdfTest`, `EtatPaieExcelTest` ; #32/#33 | CI + mainteneur |
| Parametres | Versions datees, saisie controlee, modales et cinq etats transverses | **Go** | 2026-12-08 | #35/#63 ; `ParametresControllerTest`, `ModalOverlayTest` ; 34 PNG #61 | CI + mainteneur |
| Sauvegarde et restauration | Services et ecran Maintenance livres | **Go** | 2026-12-08 | `SauvegardeSqliteTest`, `SauvegardeServiceTest`, `MaintenanceControllerTest` ; #39/#86 | CI + mainteneur |
| Comptes, roles et audit | Services livres, aucun ecran dedie ; limite acceptee | **Go avec limite** | 2026-12-08 | #34/#36 ; journal `BASE_DONNEES` en lecture seule dans Maintenance (`MaintenanceControllerTest`) ; section 7.1 | Mainteneur |
| Qualite locale | `format` et `version` PASS sur la PR #128 ; `all` dans la PR de release | **Go** | 2026-12-08 | `./scripts/gates.sh format version` PASS ; `prepare-release.sh` rejoue `gates.sh all` | CI + mainteneur |
| CI | `Gates`, `Conventional Commits`, `Dependency review` et `CodeQL` verts sur la PR #128 | **Go** | 2026-12-08 | Checks de la PR #128 ; workflows `Cross-platform` et `Smoke packages` verts sur `main` | CI |
| Installateurs | DEB construit et smoke local ; MSI/DMG construits et smokes en CI | **Go avec limite CI-only** | 2026-12-08 | `gates.sh package` et `smoke-package.sh --skip-build` PASS sur Linux ; release v0.5.0 : six archives et `release.yml` vert ; installation VM propre Windows/macOS = controle mainteneur non realise | CI + mainteneur |
| Documentation | Manuel, exploitation, release, README, CHANGELOG et planning a jour | **Go** | 2026-12-08 | PR [#128](https://github.com/Zeusse-Neumbi/paie237/pull/128) (#42) ; liens internes verifies ; plus aucune ligne #63/#61 en attente | Mainteneur |
| Securite et diff | Aucun secret, base, capture ou fichier genere dans le diff documentaire | **Go** | 2026-12-08 | `git diff --check`, revue du diff (docs uniquement) | Mainteneur |
| Version | `main` en `1.0.0-SNAPSHOT`, PR release en `1.0.0`, tag `v1.0.0` | **Go sous reserve d'execution** | 2026-12-08 | `pom.xml`, gate `version` PASS ; tag non cree | Mainteneur |

Le responsable est le mainteneur du depot (Zeusse-Neumbi) ; la mention CI designe les
preuves automatisees. Chaque date est celle de la preuve, pas celle de la publication.

**Verdict au 2026-12-08 : Go pour ouvrir la PR de release `release/v1.0.0`, No-Go pour
tagger tant que cette documentation et la PR de release ne sont pas mergees et que le gate
`all` de la PR de release n'est pas `PASS`.** Le tag `v1.0.0` declenche ensuite
`release.yml`, qui construit et publie les archives. La verification post-tag (huit
assets, checksums, manifeste, attestations, notes) conditionne la cloture de #18, pas la
creation du tag. Un « en cours » ou un « a verifier » ne doit pas etre transforme en feu
vert sans preuve datee.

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
- Parametres : versions du referentiel, taux et plafonds en lecture seule, creation d'une
  version datee, modales communes et cinq etats transverses (#35, #63).
- Captures finales des ecrans, checklist de fidelite et audit clavier/contraste (#61).
- Sauvegarde et restauration SQLite verifiees cote services, avec verrou d'instance,
  sauvegarde de securite et bascule atomique, exposees par l'ecran **Maintenance** (#86).
- Consultation du journal d'audit cote service, avec filtres et pagination ; le journal
  `BASE_DONNEES` est visible en lecture seule dans Maintenance pour un administrateur.
- Gestion des comptes et des roles cote service, avec protection du dernier
  administrateur.
- Installateurs non signes par defaut, checksums, attestations et manifeste de mise a
  jour.
- Smoke tests des paquets natifs.

### 2.2 Limites de perimetre acceptees

| Sujet | Reference | Impact 1.0 |
|---|---|---|
| Gestion des utilisateurs | Services #34 | Aucun ecran dedie ; pas de reinitialisation par un autre administrateur. |
| Consultation du journal d'audit | Service #36 | Aucun ecran dedie ; seul le journal `BASE_DONNEES` est affiche en lecture seule dans Maintenance (ADMIN) ; le journal complet s'interroge en lecture seule sur la base. |
| Cloture et remise en brouillon d'une periode | Cycle de vie | Transitions disponibles cote service, sans bouton dans l'interface. |
| Creation manuelle d'une periode | Cycle de vie | Seule la periode du mois courant est creee automatiquement. |
| Mise a jour automatique | #40, ADR 0006 | Aucune installation automatique ni verification au demarrage ; pas d'ecran « A propos ». |

Les services deja livres existent et sont testes. Cela ne remplace pas une interface
utilisateur : ne presentez pas une fonction comme disponible si l'ecran n'existe pas.

## 3. Preuves de sortie

### 3.1 Documentation (livree par la PR #128)

- [x] `docs/manuel-utilisateur.md` : statuts reels, installation, sauvegarde/restauration,
      depannage et limites.
- [x] `docs/exploitation.md` : emplacements, procedures, journaux et mise a jour manuelle.
- [x] `docs/release-1.0.md` : Go/No-Go date, limites et rollback (section 8).
- [x] `docs/release-runbook.md` : build, tag, publication, verification et reprise
      `release_tag` ; le rollback est decrit dans la section 8 de ce document et dans
      [`exploitation.md`](exploitation.md) section 7.
- [x] `README.md`, `docs/index.md` et `docs/planning.md` alignes sur la 1.0.
- [x] `CHANGELOG.md` : section `[Unreleased]` complete avant la PR de release.
- [x] Aucune capture, base locale, archive ou fichier genere dans le diff.
- [x] Aucun secret, mot de passe, hash ou certificat dans le diff.

### 3.2 Couverture fonctionnelle

| Parcours | Preuve automatisée | Reference |
|---|---|---|
| Bootstrap, connexion, verrouillage, session | `AuthentificationSecuriteTest`, `SecurityScenarioTest` | #37, #60 |
| Employes, contrats, archivage | `EmployeContratScenarioTest`, `ContratServiceTest` | #22, #23 |
| Saisie, calcul, validation et valeurs de reference | `PaieScenarioTest`, `MoteurPaieStandardTest` | #28, #62 |
| Etat des paies, PDF et Excel | `DocumentScenarioTest`, `BulletinPdfTest`, `EtatPaieExcelTest` | #32, #33 |
| Parametres, modales et cinq etats | `ParametresControllerTest`, `ModalOverlayTest`, captures #61 | #35, #63 |
| Sauvegarde, restauration et Maintenance | `SauvegardeSqliteTest`, `SauvegardeServiceTest`, `MaintenanceControllerTest` | #39, #86 |
| Roles, audit et journal `BASE_DONNEES` | `SecurityScenarioTest`, `ConsultationAuditServiceTest`, `MaintenanceControllerTest` | #34, #36 |

Ces tests sont rejoues par `./scripts/gates.sh all` dans la PR de release. Ils ne
remplacent pas une recette manuelle sur une base de production : la recette de reference
reste [`recipes/scenario-paie-mensuelle.md`](recipes/scenario-paie-mensuelle.md).

### 3.3 Qualite et CI

- [x] `./scripts/gates.sh format version` est `PASS` sur la PR documentaire #128.
- [x] `Gates`, `Conventional Commits`, `Dependency review` et `CodeQL` sont verts sur
      la PR documentaire #128.
- [x] `Cross-platform` et `Smoke packages` sont verts sur `main`.
- [x] `./scripts/gates.sh package` et `./scripts/smoke-package.sh --skip-build` sont
      `PASS` sur Linux le 2026-12-08 (DEB et image applicative, schema 1, integrite OK).
- [x] `./scripts/gates.sh all` est `PASS` sur la branche de release le 2026-12-08
      (`prepare-release.sh` execute `all` : CI, mutation, package et smoke).
- [x] Aucun gate contourne, aucun test affaibli, aucun resultat de reference modifie :
      la PR documentaire #128 ne touche que la documentation.

### 3.4 Packaging

- [x] La release v0.5.0 a publie six archives, un `SHA256SUMS` de six lignes, un
      manifeste et des attestations ; le workflow `release.yml` est vert.
- [x] Le DEB et l'image applicative 1.0.0 sont construits par `gates.sh package` et
      verifies par `smoke-package.sh --skip-build` le 2026-12-08.
- [ ] Le MSI et le DMG 1.0.0 seront construits et smokes par `release.yml` sur le tag.
- [ ] L'installation sur VM propre Windows/macOS n'est **pas** revendiquee : c'est un
      controle mainteneur a planifier s'il dispose d'un poste, ou une limite CI-only
      acceptee et documentee.
- [ ] Le SHA256, l'attestation et le manifeste de v1.0.0 seront verifies apres publication
      (section 5).

### 3.5 Release

- [ ] PR de release relue et mergee en squash.
- [ ] Tag `v1.0.0` cree depuis `main` avec `./scripts/tag-release.sh`.
- [ ] Workflow `release.yml` vert sur les trois systemes.
- [ ] Release GitHub : six archives, `SHA256SUMS` et `mise-a-jour.properties`.
- [ ] Notes de release avec `### Limitations connues`.
- [x] Issue #42 fermee par la PR documentaire #128 ; epic #18 ferme apres verification
      des artefacts.
- [ ] Branche de release supprimee apres merge.

## 4. Procedure de version et de tag

Prerequis : documentation 1.0 mergee (PR #128), `main` propre, a jour, en
`1.0.0-SNAPSHOT`, CI verte et `CHANGELOG.md` complet.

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

Merger la PR en squash apres les checks requis, puis :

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

Un declenchement manuel sans `release_tag` (`gh workflow run release.yml`) construit les
artefacts sans publier de release, car le job de publication exige un tag `v*` ou l'entree
`release_tag`.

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
test "$(wc -l < SHA256SUMS)" -eq 6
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
- six URL `asset.*.url` et six SHA256 `asset.*.sha256` ;
- chaque URL repond en HTTPS et chaque SHA256 correspond au fichier telecharge ;
- `release.url` ouvre la bonne page ;
- le corps de la release contient `### Limitations connues`.

## 6. Verification d'installation

La 1.0 est verifiee par les tests, les gates, le DEB Linux et la CI de packaging. Une
installation sur VM propre Windows ou macOS **n'a pas ete executee dans cette passe** :
elle reste un controle mainteneur a realiser avant le tag s'il dispose d'un poste de
chaque famille, ou une limite CI-only acceptee et documentee. Ne jamais ecrire dans les
notes de release qu'une installation propre a eu lieu si elle n'a pas ete faite.

Pour chaque systeme effectivement teste :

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
reelle. Consigner dans les preuves de release ce qui a reellement ete execute.

## 7. Limites connues de la 1.0

### 7.1 Interface et fonctions

- Les ecrans **Utilisateurs** et **Audit** ne sont pas livres. Les services de comptes
  (#34) et d'audit (#36) existent, mais l'utilisateur ne peut pas les piloter depuis
  l'interface.
- Le journal d'audit consultable dans l'application est limite au journal
  `BASE_DONNEES` affiche en lecture seule dans **Maintenance** pour un administrateur.
  Le journal complet s'interroge en lecture seule sur la base, selon
  [`exploitation.md`](exploitation.md).
- La cloture et la remise en brouillon d'une periode existent cote service, sans bouton
  dans l'interface livree.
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

- Les installateurs sont **non signes par defaut** (ADR 0006) : SmartScreen (Windows) et
  Gatekeeper (macOS) peuvent avertir ou bloquer.
- Le DEB n'est pas signe et aucun depot APT n'est publie.
- Le manifeste de mise a jour n'est pas signe par une cle du projet ; il repose sur
  HTTPS, l'attestation GitHub et les SHA256.
- La base SQLite n'est pas chiffree au repos. Utiliser le chiffrement disque du poste et
  proteger les sauvegardes.
- Le modele est mono-poste : une seule instance par base, pas de multi-utilisateur
  concurrent sur le meme fichier.
- Windows et macOS ne sont pas verifiables par `./scripts/gates.sh package` sur Linux ;
  seuls les workflows CI et une VM propre permettent la validation. La 1.0 accepte une
  validation **CI-only** pour ces deux familles ; aucune installation propre n'est
  revendiquee par la documentation.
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
- [ ] Telecharger et verifier `SHA256SUMS`, `mise-a-jour.properties` et les attestations.
- [ ] Installer sur au moins un systeme de chaque famille disponible ; consigner
      explicitement s'il s'agit d'une VM mainteneur ou d'une validation CI-only.
- [ ] Clore l'epic #18 apres verification des artefacts (la PR de release reference
      #125 ; ne pas fermer #18 avant le tag verifie).
- [ ] Mettre a jour `docs/planning.md` si le perimetre ou les milestones changent.
- [ ] Lancer `./scripts/next-iteration.sh 1.0.1-SNAPSHOT` (ou `1.1.0-SNAPSHOT`).
- [ ] Archiver les preuves : checksums, attestations, resume de signature, resultats
      d'installation.
- [ ] Organiser le retour d'experience et planifier les ecrans Utilisateurs/Audit restants.

## 10. Sequence de tag, publication et verification

### 10.1 Avant le tag

1. Verifier que la PR documentaire #128 est mergee, que #42 est close, et que `main`
   est propre, a jour et en `1.0.0-SNAPSHOT`.
2. Lancer `./scripts/prepare-release.sh 1.0.0` : le script rejoue `gates.sh all`, passe la
   version en `1.0.0`, met a jour `CHANGELOG.md` et ouvre `release/v1.0.0`.
3. Faire passer la PR de release au vert (`Gates`, `Conventional Commits`,
   `Dependency review`, `CodeQL`, `Cross-platform`, `Smoke packages`) puis la merger en
   squash.
4. Depuis `main` a jour, verifier que `pom.xml` est en `1.0.0` et lancer
   `./scripts/tag-release.sh v1.0.0`.

### 10.2 Apres le tag

5. Le tag declenche `release.yml` : surveiller le run et attendre les jobs de packaging
   Linux, Windows et macOS, puis la publication.
6. Verifier la release : **huit assets** (six archives, `SHA256SUMS`,
   `mise-a-jour.properties`), un `SHA256SUMS` de six lignes, un manifeste avec six URL et
   six SHA256, les attestations et les notes avec `### Limitations connues`.
7. Verifier l'installation reellement disponible (DEB Linux, et MSI/DMG en CI ou sur VM
   mainteneur) sans revendiquer une installation non faite.
8. Clore l'epic #18 apres verification, archiver les preuves, puis lancer
   `./scripts/next-iteration.sh 1.0.1-SNAPSHOT` (ou `1.1.0-SNAPSHOT`) et supprimer la
   branche de release.

Tant que le tag et la verification post-tag ne sont pas passes, la version 1.0 reste
**planifiee**, pas publiee.
