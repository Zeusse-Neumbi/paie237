# Versionning et releases

PAIE 237 suit [Semantic Versioning](https://semver.org/lang/fr/) :
`MAJEUR.MINEUR.CORRECTIF`.

## Regles

- `main` porte une version de developpement `X.Y.Z-SNAPSHOT`, sauf pendant la fenetre
  de release : apres le merge squash de `release/vX.Y.Z`, `main` reste en `X.Y.Z`
  jusqu'au merge de la PR `next-iteration` qui rouvre le developpement en
  `X.Y.(Z+1)-SNAPSHOT`.
- Une branche `release/vX.Y.Z` porte la version de release `X.Y.Z`.
- Un tag de release est `vX.Y.Z` et pointe sur le commit de merge de la PR de release.
- `CHANGELOG.md` est la source humaine des changements ; il contient toujours une
  section `[Unreleased]` sur `main`.
- `jpackage` derive sa version de `pom.xml` via `build-helper:parse-version` ; il n'y a
  pas de version a maintenir en double.

## Sources de verite

| Element | Source |
|---|---|
| Version Maven | `pom.xml` (`project.version`) |
| Version du paquet natif | `parsedVersion` derive de `project.version` |
| Historique | `CHANGELOG.md` |
| Release publiee | tag Git `vX.Y.Z` + GitHub Release |
| Gate de coherence | `./scripts/gates.sh version` |

## Cycle de developpement

1. Une issue est planifiee dans un milestone (`v0.2.0`, etc.).
2. La PR associee est mergee sur `main`.
3. `main` reste en `X.Y.Z-SNAPSHOT` (hors fenetre de release, voir « Regles »).
4. Le `CHANGELOG.md` est mis a jour dans la PR (section `Unreleased`).

## Preparer une release

Prerequis : `main` propre, a jour, gates verts.

1. Mettre a jour `CHANGELOG.md` : completer `Unreleased`.
2. Lancer :

```bash
./scripts/prepare-release.sh 0.2.0
```

Le script :

- verifie l'arbre propre et `main` a jour ;
- lance `./scripts/gates.sh all` ;
- passe `pom.xml` en `0.2.0` ;
- conserve `project.build.outputTimestamp` inchange
  (`-DupdateBuildOutputTimestampPolicy=never`) : le timestamp reste deterministe et le
  diff de release ne contient que la version et le CHANGELOG ;
- insere `## [0.2.0] - AAAA-MM-JJ` dans le CHANGELOG ;
- cree `release/v0.2.0`, commit, push et ouvre la PR de release.

3. Faire relire et merger la PR (squash).
4. Tagger depuis `main` :

```bash
git switch main
git pull --ff-only
./scripts/tag-release.sh v0.2.0
```

5. Le workflow `release.yml` construit les installateurs Linux, Windows et macOS, les
   images applicatives, les checksums, le manifeste de mise a jour et les attestations,
   puis les attache a la GitHub Release.

## Installateurs produits

`./mvnw -Pdist verify` produit, sur chaque systeme, un installateur et une image
applicative autonome :

| Systeme | Installateur | Image applicative | Verification locale |
|---|---|---|---|
| Linux | `paie237_<version>_amd64.deb` | `target/dist/app-image/PAIE237/` | `./scripts/gates.sh package` puis `./scripts/smoke-package.sh --skip-build` |
| Windows | `PAIE237-<version>.msi` | `target/dist/app-image/PAIE237/` | CI smoke et release uniquement |
| macOS | `PAIE237-<version>.dmg` | `target/dist/app-image/PAIE237.app` | CI smoke et release uniquement |

Le profil `dist` selectionne `DEB`, `MSI` ou `DMG` par un profil Maven active selon
l'OS. L'image applicative est toujours construite en second, dans
`target/dist/app-image/`, pour ne pas etre effacee par `removeDestination`.

Le smoke du paquet est execute par la CI avant signature et archivage : mode
`--smoke-test`, base temporaire, verification `user_version` et tables du noyau. Voir
[`smoke-packages.md`](smoke-packages.md). Il ne remplace pas une installation reelle.

**Version du bundle macOS** : `jpackage` refuse un numero majeur `0`. Le profil
`jpackage-installer-macos` construit donc le bundle avec `1.MINEUR.CORRECTIF` (par
exemple `1.1.0` pour `0.1.0`). La version Maven reste la source de verite :
`Implementation-Version` et le manifeste de mise a jour gardent `0.x.y`. Ce mapping doit
etre revu avant une version majeure `2`.

Le MSI porte une URL de mise a jour (`--win-update-url`) et un UUID de mise a niveau
stable. Le DEB declare un mainteneur et le DMG un identifiant de bundle
`cm.paie237.app`.

## Signature : etat par defaut

**Aucun installateur n'est signe par defaut.** La decision et ses alternatives sont
consignees dans [`adr/0006-installateurs-signature.md`](adr/0006-installateurs-signature.md).
Sans secrets de signature :

- le MSI et l'executable Windows ne sont pas signes Authenticode : SmartScreen peut
  afficher un avertissement ;
- l'app et le DMG macOS ne sont ni signes Developer ID ni notarises : Gatekeeper bloque
  l'ouverture tant que l'utilisateur ne force pas l'autorisation ;
- le DEB Linux n'est pas signe (pas de cle GPG de depot dans ce lot).

Le workflow de release le journalise dans le resume du job et ne lance aucune
verification de signature quand elle n'a pas eu lieu. Les archives restent verifiables
par SHA256 et par attestation de provenance GitHub.

## Activer la signature

Les hooks sont conditionnels : ils ne s'executent que si la variable de depot vaut
`true` **et** si les secrets existent. Aucun secret n'est affiche dans les logs.

### Windows (Authenticode)

| Nom | Type | Contenu |
|---|---|---|
| `WINDOWS_SIGNING_ENABLED` | variable | `true` pour activer |
| `WINDOWS_CERT_PFX_BASE64` | secret | certificat PFX encode en base64 |
| `WINDOWS_CERT_PASSWORD` | secret | mot de passe du PFX |
| `WINDOWS_TIMESTAMP_URL` | variable | optionnel, defaut `http://timestamp.digicert.com` |

```bash
gh variable set WINDOWS_SIGNING_ENABLED --body true
base64 -w0 certificat.pfx | gh secret set WINDOWS_CERT_PFX_BASE64
gh secret set WINDOWS_CERT_PASSWORD
```

Le workflow signe le MSI et `PAIE237.exe`, horodate en SHA256, puis execute
`signtool verify /pa /v` sur chaque cible. Un echec de verification fait echouer le job.

### macOS (Developer ID et notarisation)

| Nom | Type | Contenu |
|---|---|---|
| `MACOS_SIGNING_ENABLED` | variable | `true` pour activer |
| `APPLE_CERT_P12_BASE64` | secret | certificat Developer ID Application (.p12) en base64 |
| `APPLE_CERT_PASSWORD` | secret | mot de passe du .p12 |
| `APPLE_SIGNING_IDENTITY` | secret | identite complete, ex. `Developer ID Application: ... (TEAMID)` |
| `APPLE_ID` | secret | compte Apple pour `notarytool` |
| `APPLE_APP_PASSWORD` | secret | mot de passe d'application Apple |
| `APPLE_TEAM_ID` | secret | identifiant d'equipe Apple |

```bash
gh variable set MACOS_SIGNING_ENABLED --body true
base64 -i certificat.p12 | tr -d '\n' | gh secret set APPLE_CERT_P12_BASE64
gh secret set APPLE_CERT_PASSWORD
gh secret set APPLE_SIGNING_IDENTITY
gh secret set APPLE_ID
gh secret set APPLE_APP_PASSWORD
gh secret set APPLE_TEAM_ID
```

Le workflow importe le certificat dans un trousseau temporaire, signe l'app avec le
durcissement du runtime et `packaging/macos/entitlements.plist`, verifie avec
`codesign --verify --deep --strict`, recree le DMG, le signe, puis le notarise avec
`xcrun notarytool submit --wait`, l'agrafe avec `xcrun stapler staple` et l'evalue avec
`spctl`. Si les secrets de notarisation manquent, le DMG reste signe mais non notarise
et le workflow emet un avertissement.

### Verifier un artefact publie

```bash
# Linux
sha256sum -c SHA256SUMS
dpkg-deb -I paie237_*.deb
sudo dpkg -i paie237_*.deb

# Windows (PowerShell)
Get-FileHash .\paie237-windows.msi -Algorithm SHA256
signtool verify /pa /v .\paie237-windows.msi

# macOS
codesign --verify --deep --strict --verbose=2 /Applications/PAIE237.app
spctl --assess --type execute --verbose=2 /Applications/PAIE237.app

# Provenance GitHub (toutes plateformes)
gh attestation verify paie237-windows.msi --repo Zeusse-Neumbi/paie237
gh attestation verify mise-a-jour.properties --repo Zeusse-Neumbi/paie237
```

## Canal de mise a jour

Chaque release publie `mise-a-jour.properties` a cote des installateurs. Ce manifeste
est genere par `scripts/genere-manifeste-maj.sh` et reste accessible a l'URL stable :

```text
https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties
```

Il contient `format`, `version`, `tag`, `release.url`, puis pour chaque plateforme
`asset.<plateforme>.url` et `asset.<plateforme>.sha256` :

```properties
format=1
version=0.2.0
tag=v0.2.0
release.url=https://github.com/Zeusse-Neumbi/paie237/releases/tag/v0.2.0
asset.linux.deb.url=https://github.com/.../paie237-linux.deb
asset.linux.deb.sha256=...
```

`MiseAJourService` compare la version courante (lue dans `Implementation-Version` du
jar) et la version publiee selon SemVer. Il retourne `A_JOUR`, `DISPONIBLE` ou
`INDISPONIBLE` ; une panne reseau, un manifeste invalide ou une release anterieure au
manifeste ne levent pas d'exception et ne bloquent jamais la paie. **Aucune
installation automatique** : le service expose seulement la page de release et les
liens de telechargement HTTPS. Il n'est pas appele au demarrage : l'ouverture du
navigateur et l'ecran « A propos » declencheront la verification et restent a livrer.

Le manifeste n'est pas signe par une cle du projet. Son integrite repose sur HTTPS, sur
l'attestation de provenance GitHub (`gh attestation verify mise-a-jour.properties`) et
sur les SHA256 qu'il contient pour chaque installateur. Signer le manifeste avec une cle
dediee exigerait un stockage de cle publique dans le client et une rotation : hors
perimetre de #40, documente comme limite.

## Apres la release

`main` est maintenant en version `0.2.0` (sans `-SNAPSHOT`) : c'est l'exception
documentee a la regle SNAPSHOT, limitee a la fenetre entre le merge de la release et la
reprise du developpement. Ouvrir une PR de reprise :

```bash
./scripts/next-iteration.sh 0.3.0-SNAPSHOT
```

Le script passe `pom.xml` en `0.3.0-SNAPSHOT`, ajoute une section `[Unreleased]` si
necessaire, cree `chore/next-iteration`, commit, push et ouvre la PR.

Le gate `version` refuse une version de release sur une branche qui n'est pas
`release/*` ou un tag.

## Correctifs

Pour un correctif sur une version publiee :

1. creer une issue `fix:` et un milestone de correctif (`v0.2.1`) ;
2. brancher depuis `main` (ou depuis le tag si un backport est necessaire) ;
3. appliquer le correctif, tests et gates ;
4. PR, merge, puis `./scripts/tag-release.sh v0.2.1`.

## Rollback

- Ne jamais supprimer un tag publie.
- En cas de regression, publier un correctif `X.Y.Z+1`.
- Conserver les archives de release precedentes sur GitHub.
- Documenter l'incident dans `CHANGELOG.md` (section `Fixed`).

## CI et release

Le workflow de release verifie :

```text
tag Git vX.Y.Z == pom.xml X.Y.Z
CHANGELOG.md contient ## [X.Y.Z]
```

La CI GitHub Actions est active : `Gates`, `Conventional Commits`, `Dependency review`
et `CodeQL` sont obligatoires sur `main`, et les workflows `cross-platform`,
`smoke-packages` et `release` couvrent Windows et macOS. Les gates locaux restent la
reference de preparation ; ne jamais affirmer qu'un check CI est vert s'il n'a pas
tourne. Voir [`ci.md`](ci.md).
