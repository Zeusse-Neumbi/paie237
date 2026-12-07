# Smoke tests des paquets natifs

Un smoke test demarre le **lanceur du paquet natif** avec une base SQLite temporaire,
verifie que le schema est applique et que la base est saine, puis quitte sans ouvrir
JavaFX. Il ne calcule aucune paie et ne remplace pas les tests applicatifs.

## 1. Mode smoke

Le lanceur `cm.paie237.Launcher` reconnait deux formes equivalentes :

| Forme | Exemple |
|---|---|
| Argument | `PAIE237 ... --smoke-test` |
| Variable d'environnement | `PAIE237_SMOKE=true PAIE237 ...` |

La base ciblee vient de `PAIE237_DB` ; les journaux vont sous `PAIE237_HOME`. Le mode :

1. initialise la base avec les migrations versionnees (`PRAGMA user_version`) ;
2. verifie que `user_version` vaut `Database.VERSION_SCHEMA` ;
3. verifie les 13 tables du noyau (`entreprise`, `utilisateur`, `employe`, `contrat`,
   `rubrique`, `periode_paie`, `element_paie`, `bulletin`, `ligne_bulletin`,
   `parametre_paie`, `bareme_irpp`, `journal_audit`, `parametre_app`) ;
4. execute `PRAGMA integrity_check` ;
5. affiche `SMOKE OK schema=<n> tables=<n> taille=<octets> db=<chemin>` et retourne
   `0`, ou `SMOKE ECHEC` et `1`.

Le mode ne cree **aucun compte** : il n'appelle pas `DatabaseSeeder`, ne lit pas
`PAIE237_ADMIN_PASSWORD` / `PAIE237_COMPTABLE_PASSWORD` et ne journalise ni mot de passe
ni hash. Le demarrage normal n'est pas modifie : sans argument ni variable, le lanceur
appelle toujours `Application.launch(...)`.

## 2. Linux

```bash
# 1. Construire le DEB et l'image applicative
./scripts/gates.sh package

# 2. Tester l'image applicative et le lanceur extrait du DEB
./scripts/smoke-package.sh --skip-build

# Variante : le gate construit le paquet s'il est absent
./scripts/gates.sh smoke
```

`scripts/smoke-package.sh` :

- reutilise `target/dist/app-image/PAIE237/` avec `--skip-build`, ou construit avec
  `./mvnw -B -ntp -Pdist clean -DskipTests package` ;
- cree un dossier temporaire, y place `PAIE237_HOME` et `PAIE237_DB`, puis lance
  `PAIE237 --smoke-test` ;
- si `dpkg-deb` est disponible, extrait le DEB dans le dossier temporaire et rejoue le
  smoke avec `PAIE237_SMOKE=true` (sans argument) ;
- verifie le code de sortie, la presence de la base, `user_version`, les tables du noyau
  et `PRAGMA integrity_check` avec `python3` ou `sqlite3` ;
- nettoie le dossier temporaire dans un `trap`.

Verification manuelle :

```bash
work="$(mktemp -d)"
PAIE237_HOME="$work/home" PAIE237_DB="$work/paie.db" \
  target/dist/app-image/PAIE237/bin/PAIE237 --smoke-test
echo "code=$?"
python3 - "$work/paie.db" <<'PY'
import sqlite3, sys
connection = sqlite3.connect(sys.argv[1])
print("user_version", connection.execute("PRAGMA user_version").fetchone()[0])
print("tables", connection.execute(
    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table'").fetchone()[0])
print("integrity", connection.execute("PRAGMA integrity_check").fetchone()[0])
PY
rm -rf "$work"
```

DEB extrait :

```bash
work="$(mktemp -d)"
dpkg-deb -x target/dist/paie237_*.deb "$work/deb"
launcher="$(find "$work/deb" -type f -path '*/bin/PAIE237' -print -quit)"
PAIE237_DB="$work/paie.db" PAIE237_SMOKE=true "$launcher"
rm -rf "$work"
```

## 3. Windows

Le lanceur graphique ne doit pas etre lance avec `&` depuis PowerShell : utiliser
`Start-Process -Wait` pour attendre le code de sortie.

```powershell
$work = Join-Path $env:TEMP "paie237-smoke"
New-Item -ItemType Directory -Force $work | Out-Null
$env:PAIE237_HOME = Join-Path $work "home"
$env:PAIE237_DB = Join-Path $work "paie.db"
$exe = "target\dist\app-image\PAIE237\PAIE237.exe"
$process = Start-Process -FilePath $exe -ArgumentList "--smoke-test" -Wait -PassThru
if ($process.ExitCode -ne 0) { throw "smoke exit $($process.ExitCode)" }
if (-not (Test-Path $env:PAIE237_DB)) { throw "base absente" }
Get-Item $env:PAIE237_DB | Select-Object FullName, Length
Remove-Item $work -Recurse -Force
```

Le MSI n'est pas installe par la CI : l'image applicative `PAIE237.exe` produite par
`-Pdist` est le lanceur teste.

## 4. macOS

```bash
work="$(mktemp -d)"
PAIE237_HOME="$work/home" PAIE237_DB="$work/paie.db" \
  "target/dist/app-image/PAIE237.app/Contents/MacOS/PAIE237" --smoke-test
echo "code=$?"
rm -rf "$work"
```

Le DMG n'est pas monte par la CI ; l'image `PAIE237.app` est signee ou non signee selon
les secrets de release, puis testee par son executable interne. Un artefact non signe
reste executable depuis le terminal ; Gatekeeper peut bloquer un lancement par Finder.

> **Limite connue macOS 0.x** : `jpackage` refuse de construire un DMG dont
> `--app-version` commence par `0`. Le job de smoke macOS construit donc uniquement
> l'image `PAIE237.app` avec la cible Maven `jpackage:jpackage@package-app-image` ; le
> DMG de `release.yml` reste bloque tant que la version majeure est `0`. Ce point doit
> etre resolu (version majeure `1` ou mapping de version documente) avant une release
> macOS.

## 5. CI

| Workflow | Job | Declencheur | Paquet teste |
|---|---|---|---|
| `.github/workflows/smoke-packages.yml` | `Smoke Linux` | PR, push `main`, manuel | image Linux + DEB extrait |
| `.github/workflows/smoke-packages.yml` | `Smoke paquet (windows/macos)` | push `main`, manuel | image Windows (MSI construit) ou image macOS (DMG non construit en 0.x) |
| `.github/workflows/release.yml` | `Paquet (...)` | tag `v*`, manuel | image native avant signature/archivage |

Les actions sont epinglees par SHA. Aucun installateur n'est telecharge depuis une source
externe : seuls les artefacts construits par le workflow sont utilises.

En local, `./scripts/gates.sh smoke` et `./scripts/smoke-package.sh` ne prennent en
charge que Linux et macOS. Sous Windows, utiliser les commandes PowerShell ci-dessus ou
le workflow `smoke-packages.yml`.

## 6. Limites

- **Demarrage uniquement** : pas de connexion, pas de navigation, pas de calcul de paie,
  pas de PDF/Excel, pas d'interaction clavier ou souris.
- Le mode smoke ne teste pas l'installation MSI/DMG ni la mise a jour ; seul le lanceur
  de l'image applicative est execute. Sous Linux, le DEB est seulement extrait pour
  tester son lanceur, pas installe.
- Aucun test de signature : les artefacts restent **non signes par defaut** et
  SmartScreen/Gatekeeper ne sont pas evalues par le smoke.
- Windows et macOS ne sont verifiables qu'en CI (push `main`, dispatch manuel ou tag de
  release), pas par `./scripts/gates.sh package` sur Linux.
- macOS : `jpackage` refuse `--app-version 0.x` pour un DMG. Le smoke CI construit
  seulement l'image applicative ; le DMG de release reste bloque tant que la version
  majeure vaut `0`.
- Si `python3`, `python` et `sqlite3` sont absents, la verification SQL externe est
  ignoree ; le mode smoke du lanceur verifie deja `user_version`, les tables et
  l'integrite, et un code de sortie non nul fait echouer le script.
- `EXPECTED_VERSION` est lu dans `Database.java` ; la liste des tables externes doit etre
  mise a jour avec toute migration qui ajoute une table du noyau.
- Le smoke ne remplace pas `./scripts/gates.sh package` : il valide le demarrage du
  paquet apres sa construction.
