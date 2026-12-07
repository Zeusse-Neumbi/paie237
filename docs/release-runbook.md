# Runbook de release et d'installation

Procedure operatoire pour publier PAIE 237, verifier les installateurs et alimenter le
canal de mise a jour. Les gates locaux restent la reference ; le workflow de release
rejoue le packaging sur chaque systeme.

## 1. Prerequis

- `main` propre, a jour, avec tous les checks verts.
- `CHANGELOG.md` contient la section de la version a publier.
- `./scripts/gates.sh all` est `PASS` (dont `package` et `version`).
- Aucun secret de signature n'est necessaire pour une release non signee : c'est l'etat
  par defaut.

## 2. Preparer et tagger

```bash
git switch main
git pull --ff-only
./scripts/prepare-release.sh 0.2.0
```

Merger la PR de release (squash), puis :

```bash
git switch main
git pull --ff-only
./scripts/tag-release.sh v0.2.0
```

Le tag pousse declenche `.github/workflows/release.yml`. Un declenchement manuel
(`workflow_dispatch`) construit les artefacts sans publier de release.

## 3. Surveiller le workflow

```bash
gh run list --workflow release.yml --limit 1
gh run watch <run-id>
```

Jobs attendus :

1. `Paquet (ubuntu-latest)` : DEB + image applicative, puis smoke du lanceur.
2. `Paquet (windows-latest)` : MSI + image applicative, puis smoke du lanceur.
3. `Paquet (macos-latest)` : DMG + image applicative, puis smoke du lanceur.
4. `Checksums et manifeste de mise a jour` : `SHA256SUMS` + `mise-a-jour.properties`.
5. `Publier la release` : attache les six archives, les checksums et le manifeste, puis
   complete les notes generees avec le resume et les limitations connues (artefacts non
   signes, #61/#55, packaging Windows/macOS valide en CI, mise a jour manuelle) via
   `./scripts/complete-release-notes.sh "$GITHUB_REF_NAME"`. Le script lit
   `.github/release-limitations.md`, utilise `GH_REPO`/`GITHUB_REPOSITORY` (ou le depot
   du checkout) et est idempotent : si `### Limitations connues` est deja present, il ne
   modifie rien. Si l'etape echoue apres la creation de la release, la rejouer depuis un
   checkout pour restaurer les limitations :

   ```bash
   GH_REPO=Zeusse-Neumbi/paie237 ./scripts/complete-release-notes.sh v0.2.0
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
gh release view v0.2.0 --json body --jq .body
```

Depuis la GitHub Release :

```bash
gh release download v0.2.0 --dir paie237-v0.2.0
cd paie237-v0.2.0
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

- `version` et `tag` correspondent a la release ;
- chaque `asset.*.url` repond en HTTPS ;
- chaque `asset.*.sha256` correspond au fichier telecharge ;
- `release.url` ouvre la bonne page.

`MiseAJourService` lit ce manifeste, compare les versions SemVer et retourne
`A_JOUR`, `DISPONIBLE` ou `INDISPONIBLE`. Il ne telecharge ni n'installe rien. L'ecran
« A propos » et l'ouverture du navigateur restent a livrer.

## 7. Echec et rollback

- Un job en echec ne publie pas la release : corriger, puis relancer le workflow
  (`gh run rerun <run-id>`) ou repousser un nouveau tag de correctif.
- Ne jamais supprimer ni deplacer un tag publie.
- En cas de regression apres publication, livrer `X.Y.Z+1` et documenter l'incident
  dans `CHANGELOG.md`.
- Ne jamais remplacer un artefact publie a la main : les checksums et attestations
  deviendraient faux.

## 8. Limites connues

- Linux local : `./scripts/gates.sh package` valide le DEB et l'image applicative.
  Windows et macOS ne sont pas verifiables localement ; les workflows `smoke-packages`
  et `release` construisent et demarrent leurs images.
- Le smoke des paquets ne teste que le demarrage et le schema SQLite, pas la connexion,
  la paie, l'installation MSI/DMG, la mise a jour ni la signature. Voir
  [`smoke-packages.md`](smoke-packages.md).
- macOS : `jpackage` refuse un majeur `0`; le bundle est construit en
  `1.MINEUR.CORRECTIF`, tandis que la version Maven et le manifeste restent en `0.x.y`.
  Le mapping est documente dans [`versioning.md`](versioning.md#installateurs-produits).
- Par defaut, tous les installateurs sont non signes. SmartScreen (Windows) et
  Gatekeeper (macOS) peuvent avertir ou bloquer.
- Le DEB n'est pas signe et aucun depot APT n'est publie.
- Le manifeste de mise a jour n'est pas signe par une cle du projet ; il est servi en
  HTTPS, atteste par GitHub Actions et ses SHA256 permettent de verifier les
  installateurs.
- Le DMG signe est recree avec `hdiutil` apres signature : la mise en page simple ne
  contient pas de fond personnalise.

## 9. Checklist de cloture

- [ ] Tag `vX.Y.Z` pousse depuis `main`.
- [ ] Tous les jobs attendus sont verts.
- [ ] `SHA256SUMS` verifie.
- [ ] `mise-a-jour.properties` present et coherent.
- [ ] Resume de signature lu et rapporte tel quel.
- [ ] Installateur installe sur au moins un systeme de chaque famille disponible.
- [ ] `CHANGELOG.md` et issue de release mis a jour.
