# Runbook de release et d'installation

Procedure operatoire pour publier PAIE 237, verifier les installateurs et alimenter le
canal de mise a jour. Les gates locaux restent la reference ; le workflow de release
rejoue le packaging sur chaque systeme.

Pour la release 1.0, la checklist de sortie, les preuves Go/No-Go, les limites connues et
la procedure de tag sont detaillees dans [`release-1.0.md`](release-1.0.md).

## 1. Prerequis

- La PR documentaire #128 (issue #42) est mergee : manuel, exploitation, checklist 1.0, README,
  CHANGELOG et planning a jour.
- `main` propre, a jour, en `1.0.0-SNAPSHOT`, avec tous les checks verts.
- `CHANGELOG.md` contient la section `[Unreleased]` complete ; `prepare-release.sh`
  ajoutera `## [1.0.0]`.
- `./scripts/gates.sh all` est `PASS` (dont `package`, `smoke` et `version`).
- Aucun secret de signature n'est necessaire pour une release non signee : c'est l'etat
  par defaut (ADR 0006).

## 2. Preparer et tagger la 1.0.0

```bash
git switch main
git pull --ff-only
./scripts/prepare-release.sh 1.0.0
```

Le script execute `gates.sh all`, passe `pom.xml` en `1.0.0`, insere
`## [1.0.0] - AAAA-MM-JJ`, cree `release/v1.0.0` et ouvre la PR. Merger la PR de
release en squash apres les checks requis, puis :

```bash
git switch main
git pull --ff-only
./scripts/tag-release.sh v1.0.0
```

Le tag pousse declenche `.github/workflows/release.yml` et publie la release. Un
declenchement manuel (`workflow_dispatch`) sans entree construit les artefacts depuis le
ref choisi sans publier. Avec l'entree `release_tag`, il reconstruit ce tag existant et
publie la release sans creer ni deplacer de tag (voir section 7).

## 3. Surveiller le workflow

```bash
gh run list --workflow release.yml --limit 1
gh run watch <run-id>
```

Jobs attendus :

1. `Preparer la release` : determine le tag a construire et si la release doit etre
   publiee (push de tag ou `release_tag`).
2. `Paquet (ubuntu-latest)` : DEB + image applicative, puis smoke du lanceur.
3. `Paquet (windows-latest)` : MSI + image applicative, puis smoke du lanceur.
4. `Paquet (macos-latest)` : DMG + image applicative, puis smoke du lanceur.
5. `Checksums et manifeste de mise a jour` : `SHA256SUMS` (six archives) et
   `mise-a-jour.properties`.
6. `Publier la release` : attache les six archives, les checksums et le manifeste, puis
   complete les notes generees avec le resume et les limitations connues via
   `./scripts/complete-release-notes.sh "$RELEASE_TAG"`, ou `RELEASE_TAG` est le tag
   selectionne par le job `prepare`. Les limitations 1.0 sont : installateurs non signes
   (ADR 0006), packaging Windows/macOS valide en CI uniquement, mise a jour manuelle sans
   ecran « A propos », absence d'ecran dedie de comptes/audit (journal `BASE_DONNEES` en
   lecture seule dans Maintenance). Le script lit `.github/release-limitations.md`,
   utilise `GH_REPO`/`GITHUB_REPOSITORY` (ou le depot du checkout) et est idempotent :
   si `### Limitations connues` est deja present, il ne modifie rien. Si l'etape echoue
   apres la creation de la release, la rejouer depuis un checkout pour restaurer les
   limitations :

   ```bash
   GH_REPO=Zeusse-Neumbi/paie237 ./scripts/complete-release-notes.sh v1.0.0
   ```

Le smoke echoue si le lanceur ne cree pas le schema attendu (`user_version`, tables du
noyau, integrite SQLite). Il ne teste ni connexion, ni paie, ni installation MSI/DMG.
Commandes et limites : [`smoke-packages.md`](smoke-packages.md).

Le resume de chaque job `Paquet` indique explicitement `signes` ou `non signes`. Ne
jamais supposer qu'un artefact est signe sans lire ce resume.

## 4. Verifier les artefacts

Verifier que les notes publiees contiennent le resume et la section
« Limitations connues » :

```bash
gh release view v1.0.0 --json body --jq .body
```

Depuis la GitHub Release :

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

# Smoke sans interface, base temporaire (Linux)
work="$(mktemp -d)"
PAIE237_HOME="$work/home" PAIE237_DB="$work/paie.db" \
  target/dist/app-image/PAIE237/bin/PAIE237 --smoke-test
rm -rf "$work"

# macOS
codesign --verify --deep --strict --verbose=2 /Applications/PAIE237.app
spctl --assess --type execute --verbose=2 /Applications/PAIE237.app

# Windows (PowerShell)
Get-FileHash .\paie237-windows.msi -Algorithm SHA256
signtool verify /pa /v .\paie237-windows.msi
```

Provenance :

```bash
gh attestation verify paie237-linux.deb --repo Zeusse-Neumbi/paie237
gh attestation verify mise-a-jour.properties --repo Zeusse-Neumbi/paie237
```

Sur une release non signee, `codesign` et `signtool verify` echouent : c'est attendu.
Utiliser `xattr -dr com.apple.quarantine /Applications/PAIE237.app` sur macOS et
verifier manuellement l'editeur sous Windows.

## 5. Activer la signature (optionnel)

Les hooks sont dans `release.yml` et ne s'executent que si la variable de depot vaut
`true` et si les secrets existent. Aucun secret n'est ecrit dans les logs.

### Windows

```bash
gh variable set WINDOWS_SIGNING_ENABLED --body true
base64 -w0 certificat.pfx | gh secret set WINDOWS_CERT_PFX_BASE64
gh secret set WINDOWS_CERT_PASSWORD
# optionnel : gh variable set WINDOWS_TIMESTAMP_URL --body "http://timestamp.digicert.com"
```

Le workflow signe le MSI et `PAIE237.exe`, horodate, puis `signtool verify /pa /v`.
Relancer un dispatch manuel pour valider la chaine avant de tagger une release.

### macOS

```bash
gh variable set MACOS_SIGNING_ENABLED --body true
base64 -i certificat.p12 | tr -d '\n' | gh secret set APPLE_CERT_P12_BASE64
gh secret set APPLE_CERT_PASSWORD
gh secret set APPLE_SIGNING_IDENTITY
gh secret set APPLE_ID
gh secret set APPLE_APP_PASSWORD
gh secret set APPLE_TEAM_ID
```

Le workflow signe l'app avec `packaging/macos/entitlements.plist`, verifie avec
`codesign --verify --deep --strict`, recree et signe le DMG, puis le notarise avec
`notarytool`, l'agrafe et l'evalue avec `spctl`. Sans les trois secrets de notarisation,
le DMG est signe mais non notarise : le job emet un avertissement.

### Verifier apres activation

- Le resume du job dit `signes` et non `non signes`.
- `signtool verify /pa /v` est present dans les logs Windows et passe.
- `codesign --verify --deep --strict` et `spctl` passent sur macOS.
- Aucun secret n'apparait dans les logs (GitHub masque les valeurs, mais verifier le
  diff et les commandes).
- Le MSI signe s'installe sur une VM Windows propre et l'URL de mise a jour affichee
  pointe vers `https://github.com/Zeusse-Neumbi/paie237/releases/latest`.

## 6. Canal de mise a jour

Le manifeste publie est accessible a l'URL stable :

```text
https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties
```

Verifier apres publication :

```bash
curl -fsSL https://github.com/Zeusse-Neumbi/paie237/releases/latest/download/mise-a-jour.properties
```

Controles :

- `version=1.0.0` et `tag=v1.0.0` ;
- exactement six URL et six SHA256 :

```bash
test "$(grep -c '^asset\..*\.url=' mise-a-jour.properties)" -eq 6
test "$(grep -c '^asset\..*\.sha256=' mise-a-jour.properties)" -eq 6
```

- chaque `asset.*.url` repond en HTTPS ;
- chaque `asset.*.sha256` correspond au fichier telecharge ;
- `release.url` ouvre la bonne page.

`MiseAJourService` lit ce manifeste, compare les versions SemVer et retourne
`A_JOUR`, `DISPONIBLE` ou `INDISPONIBLE`. Il ne telecharge ni n'installe rien. L'ecran
« A propos » et l'ouverture du navigateur restent a livrer.

## 7. Echec et reprise

- Un job en echec ne publie pas la release : corriger, puis utiliser la reprise
  ci-dessous (`release_tag`) ou repousser un nouveau tag de correctif. `gh run rerun`
  rejoue la definition d'origine : il ne corrige pas un workflow deja pousse.
- Ne jamais supprimer ni deplacer un tag publie.
- En cas de regression apres publication, livrer `X.Y.Z+1` et documenter l'incident
  dans `CHANGELOG.md`.
- Ne jamais remplacer un artefact publie a la main : les checksums et attestations
  deviendraient faux.

### Reprendre un tag existant

Quand le workflow a echoue apres la construction des paquets (manifeste, checksums ou
publication), corriger `release.yml` sur `main`, merger la PR, puis rejouer le workflow
corrige en visant le tag deja pousse :

```bash
gh workflow run release.yml --ref main -f release_tag=v1.0.0
```

- `--ref main` selectionne la version corrigee du workflow ; sans cela, GitHub rejoue
  l'ancienne definition portee par le tag.
- `release_tag` doit etre un tag existant au format `vX.Y.Z`. Chaque job fait un
  checkout de ce tag (`ref: ${{ inputs.release_tag || github.ref }}`) : le contenu
  construit est celui du tag, et le tag lui-meme n'est ni cree ni deplace.
- Sans `release_tag`, un dispatch depuis `main` construit les artefacts mais ne cree
  aucune release.

Surveiller et verifier :

```bash
gh run list --workflow release.yml --limit 1
gh run watch <run-id>

gh release view v1.0.0 --json tagName,assets \
  --jq '{tag: .tagName, assets: [.assets[].name]}'
gh release download v1.0.0 --dir paie237-v1.0.0
cd paie237-v1.0.0
test "$(wc -l < SHA256SUMS)" -eq 6
sha256sum -c SHA256SUMS
grep -c '^asset\..*\.url=' mise-a-jour.properties      # 6
grep -c '^asset\..*\.sha256=' mise-a-jour.properties   # 6
gh release view v1.0.0 --json body --jq .body | grep -F '### Limitations connues'
gh attestation verify paie237-linux-app.tar.gz --repo Zeusse-Neumbi/paie237
gh attestation verify mise-a-jour.properties --repo Zeusse-Neumbi/paie237
```

Attendu : six archives (`paie237-linux.deb`, `paie237-linux-app.tar.gz`,
`paie237-windows.msi`, `paie237-windows-app.zip`, `paie237-macos.dmg`,
`paie237-macos-app.tar.gz`), un `SHA256SUMS` de six lignes, un manifeste avec six URL
et six SHA256, et des notes contenant les limitations. En cas d'echec avant publication,
relancer la meme commande de reprise ; elle reste sure tant que le tag n'est pas deplace.
Ne jamais supprimer, recreer, forcer ou repousser un tag publie.

## 8. Limites connues

Les notes de release reprennent `.github/release-limitations.md`. Pour la 1.0.0 :

- Installateurs **non signes** par decision (ADR 0006) : SmartScreen (Windows) et
  Gatekeeper (macOS) peuvent avertir ou bloquer. Verifier le SHA256 et l'attestation de
  provenance avant de contourner l'avertissement.
- Le packaging Windows et macOS est valide **en CI uniquement**. Aucune installation sur
  VM propre Windows/macOS n'est revendiquee par la release : c'est un controle mainteneur
  s'il dispose d'un poste de chaque famille, ou une limite CI-only acceptee et
  documentee.
- La mise a jour est **manuelle** : aucune installation automatique, aucun appel reseau
  au demarrage, pas d'ecran « A propos » (#40). Le manifeste est publie mais n'est pas
  appele par l'application.
- Aucun ecran dedie de gestion des comptes ni de consultation du journal d'audit : les
  services #34/#36 existent ; seul le journal `BASE_DONNEES` est affiche en lecture seule
  dans Maintenance pour un administrateur, et le journal complet s'interroge en lecture
  seule sur la base.
- Linux local : `./scripts/gates.sh package` valide le DEB et l'image applicative.
  Windows et macOS ne sont pas verifiables localement ; les workflows `smoke-packages`
  et `release` construisent et demarrent leurs images.
- Le smoke des paquets ne teste que le demarrage et le schema SQLite, pas la connexion,
  la paie, l'installation MSI/DMG, la mise a jour ni la signature. Voir
  [`smoke-packages.md`](smoke-packages.md).
- macOS : `jpackage` refuse un majeur `0`; le bundle est construit en
  `1.MINEUR.CORRECTIF`, tandis que la version Maven et le manifeste restent en `0.x.y`.
  Pour `1.0.0`, bundle et version Maven sont alignes ; le mapping est documente dans
  [`versioning.md`](versioning.md#installateurs-produits).
- Le DEB n'est pas signe et aucun depot APT n'est publie.
- Le manifeste de mise a jour n'est pas signe par une cle du projet ; il est servi en
  HTTPS, atteste par GitHub Actions et ses SHA256 permettent de verifier les
  installateurs.
- La base SQLite n'est pas chiffree au repos, le modele est mono-poste et les sauvegardes
  ne sont ni planifiees ni chiffrees par l'application.
- Le DMG signe est recree avec `hdiutil` apres signature : la mise en page simple ne
  contient pas de fond personnalise.

## 9. Checklist de cloture

- [ ] Tag `v1.0.0` pousse depuis `main`.
- [ ] Tous les jobs attendus sont verts.
- [ ] `SHA256SUMS` verifie (six archives).
- [ ] `mise-a-jour.properties` present et coherent (six URL et six SHA256).
- [ ] Resume de signature lu et rapporte tel quel.
- [ ] Installateur installe sur au moins un systeme de chaque famille disponible ;
      consigner s'il s'agit d'une VM mainteneur ou d'une validation CI-only.
- [ ] Notes de release avec `### Limitations connues`.
- [ ] `CHANGELOG.md` et issue de release #125 mis a jour ; epic #18 clos apres
      verification des artefacts.
