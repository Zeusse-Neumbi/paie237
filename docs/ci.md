# CI, protection de branche et hooks

Ce document decrit la chaine de qualite qui protege `main`. Les gates locaux
restent la reference d'execution ; la CI les rejoue et bloque la fusion.

## 1. Workflows

| Workflow | Fichier | Declencheur | Role |
|---|---|---|---|
| `CI` | `.github/workflows/ci.yml` | PR, push `main`, manuel | `./scripts/gates.sh ci` sur Ubuntu |
| `Cross-platform` | `.github/workflows/cross-platform.yml` | push `main`, manuel | tests Windows et macOS |
| `PR title` | `.github/workflows/pr-title.yml` | PR | Conventional Commits |
| `Dependency review` | `.github/workflows/dependency-review.yml` | PR | vulnerabilites hautes |
| `Mutation testing` | `.github/workflows/mutation.yml` | lundi 03:00, PR calcul, manuel | PIT >= 90 % |
| `Release` | `.github/workflows/release.yml` | tag `v*`, manuel | installateurs DEB/MSI/DMG, checksums, manifeste, attestations |
| `Smoke packages` | `.github/workflows/smoke-packages.yml` | PR (Linux), push `main`, manuel | demarrage des images natives en mode smoke |

Les actions sont epinglees par SHA de commit. Dependabot met a jour les pins
(`github-actions`) et les dependances Maven chaque semaine.

## 2. Checks requis sur `main`

La protection de branche exige :

- une pull request (aucun push direct, **proprietaire inclus**) ;
- les checks `Gates`, `Conventional Commits`, `Dependency review` et `CodeQL` ;
- une branche a jour (`strict`) ;
- la resolution des conversations ;
- un historique lineaire ;
- aucun force-push et aucune suppression ;
- `enforce_admins: true`, sans acteur de contournement.

Les checks `Cross-platform (...)` et `PIT sur le moteur de paie` ne sont pas
requis sur chaque PR : ils tournent sur `main`, en hebdomadaire ou sur les
chemins de calcul.

### Pourquoi 0 approbation ?

Le depot est mono-mainteneur : exiger une approbation externe bloquerait le
proprietaire, qui ne peut pas approuver sa propre PR. La PR reste obligatoire.
Des qu'un second mainteneur existe, passer `required_approving_review_count`
a 1.

## 3. Protection des tags

Un ruleset protege `refs/tags/v*` : pas de suppression, pas de mise a jour, pas
de force-update. La creation reste possible pour `scripts/tag-release.sh`.

## 4. Hook local

```bash
./scripts/install-hooks.sh
```

Le hook `.githooks/pre-push` :

- refuse un push sur `main` ;
- lance `./scripts/gates.sh fast` avant le push.

Derogation ponctuelle pour un WIP :

```bash
SKIP_GATES=1 git push
```

Ne jamais utiliser `SKIP_GATES=1` pour merger : la CI reste obligatoire.

## 5. Facturation GitHub Actions

L'ancien contournement `CI_BILLING_BLOCKED=true` est supprime : il faisait
sauter les jobs et rendait les checks requis inutiles. Si les minutes Actions
sont indisponibles, la CI ne peut pas demarrer et `main` reste **volontairement**
bloque. Les gates locaux permettent de preparer la PR, pas de la merger.

Diagnostic :

```bash
gh run list --limit 20
gh variable list
```

## 6. Commandes utiles

```bash
./scripts/gates.sh list
./scripts/gates.sh ci
./scripts/gates.sh all
gh pr checks <numero>
```

## 7. Ajouter ou modifier un check requis

1. Modifier le workflow et verifier le nom exact du job.
2. Ouvrir une PR de test et laisser le check tourner.
3. Mettre a jour la protection :

```bash
gh api -X PUT repos/Zeusse-Neumbi/paie237/branches/main/protection \
  --input protection.json
```

4. Mettre a jour ce document et `docs/gates.md`.

## 8. Release, installateurs et signature

Le workflow `release.yml` ne tourne pas sur les PR : il part d'un tag `v*` ou d'un
declenchement manuel. Il construit, par systeme :

| Job | Sortie |
|---|---|
| `Paquet (ubuntu-latest)` | `paie237-linux.deb`, `paie237-linux-app.tar.gz` |
| `Paquet (windows-latest)` | `paie237-windows.msi`, `paie237-windows-app.zip` |
| `Paquet (macos-latest)` | `paie237-macos.dmg`, `paie237-macos-app.tar.gz` |

Chaque job publie un resume de signature. **Par defaut, tous les artefacts sont non
signes.** Les hooks de signature ne s'activent que si `WINDOWS_SIGNING_ENABLED` ou
`MACOS_SIGNING_ENABLED` vaut `true` et si les secrets correspondants existent :
`signtool` + `signtool verify` pour le MSI et `PAIE237.exe`, `codesign --verify`,
`notarytool`, `stapler` et `spctl` pour l'app et le DMG. Le detail des secrets et des
commandes d'activation est dans [`versioning.md`](versioning.md#activer-la-signature).

Le job `checksums` verifie les six archives, genere `SHA256SUMS` et
`mise-a-jour.properties`, le manifeste lu par `MiseAJourService`, et atteste leur
provenance. Le job `release` attache les six archives, les checksums et le manifeste a la
GitHub Release. Les archives, les checksums et le manifeste sont attestes par
`actions/attest-build-provenance`.

Un `workflow_dispatch` avec l'entree `release_tag` reconstruit et publie un tag existant
sans le deplacer ; sans cette entree, il construit les artefacts sans publier. Procedure :
[`release-runbook.md`](release-runbook.md#reprendre-un-tag-existant).

Le job `package` execute aussi le smoke du lanceur natif avant de signer et d'archiver :
`./scripts/smoke-package.sh --skip-build` sur Linux et macOS, `Start-Process -Wait` sur
Windows. Le workflow `smoke-packages.yml` rejoue ce controle sur les PR (Linux) et sur
`main` (Linux, Windows, macOS). Voir [`smoke-packages.md`](smoke-packages.md).

Limites :

- `./scripts/gates.sh package` ne valide que le DEB et l'image applicative Linux ;
  Windows et macOS ne sont verifiables que par le workflow de release, sur un tag ou
  un dispatch manuel.
- Le smoke des paquets natifs ne teste que le demarrage et le schema SQLite : pas de
  connexion, pas de paie, pas d'installation MSI/DMG, pas de verification de signature.
  Voir [`smoke-packages.md`](smoke-packages.md).
- macOS : le bundle est construit avec `1.MINEUR.CORRECTIF` car `jpackage` refuse un
  majeur `0`; la version Maven et le manifeste de mise a jour restent en `0.x.y`.
- Aucun secret de signature n'existe dans le depot : les artefacts publies resteront
  non signes tant que les variables et secrets ne sont pas configures.
- Le manifeste de mise a jour est servi en HTTPS et atteste par GitHub Actions, mais
  n'est pas signe par une cle du projet ; voir la limite documentee dans
  `versioning.md`.
