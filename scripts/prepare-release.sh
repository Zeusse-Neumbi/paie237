#!/usr/bin/env bash
#
# PAIE 237 - prepare a release branch and its PR.
#
# Usage: ./scripts/prepare-release.sh X.Y.Z
#
# The script:
# 1. checks a clean, up-to-date main branch;
# 2. runs every gate;
# 3. sets the Maven version to X.Y.Z;
# 4. inserts the release section in CHANGELOG.md;
# 5. creates release/vX.Y.Z, commits, pushes and opens the PR.
#
# After the PR is merged, run ./scripts/tag-release.sh vX.Y.Z.
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

VERSION="${1:-}"
if [[ -z "$VERSION" ]]; then
    echo "Usage: $0 X.Y.Z" >&2
    exit 2
fi
if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Invalid SemVer release version: $VERSION (expected X.Y.Z)" >&2
    exit 2
fi

if [[ -n "$(git status --porcelain)" ]]; then
    echo "Working tree is not clean." >&2
    exit 1
fi
if [[ "$(git branch --show-current)" != "main" ]]; then
    echo "Release must start from main." >&2
    exit 1
fi
git fetch origin main
if [[ "$(git rev-parse main)" != "$(git rev-parse origin/main)" ]]; then
    echo "Local main is not up to date with origin/main." >&2
    exit 1
fi

if ! grep -q '^## \[Unreleased\]' CHANGELOG.md; then
    echo "CHANGELOG.md has no Unreleased section." >&2
    exit 1
fi
if grep -q "^## \[$VERSION\]" CHANGELOG.md; then
    echo "CHANGELOG.md already contains $VERSION." >&2
    exit 1
fi

echo "Running all gates before release..."
./scripts/gates.sh all

# Keep project.build.outputTimestamp deterministic: versions:set defaults to
# updateBuildOutputTimestampPolicy=onchange and would stamp the bump time in the POM.
./mvnw -B -ntp versions:set -DnewVersion="$VERSION" -DgenerateBackupPoms=false \
    -DupdateBuildOutputTimestampPolicy=never

TODAY="$(date +%Y-%m-%d)"
python3 - "$VERSION" "$TODAY" <<'PY'
from pathlib import Path
import sys
version, today = sys.argv[1], sys.argv[2]
path = Path("CHANGELOG.md")
text = path.read_text(encoding="utf-8")
needle = "## [Unreleased]\n"
if needle not in text:
    raise SystemExit("CHANGELOG.md: Unreleased section missing")
section = f"## [Unreleased]\n\n## [{version}] - {today}\n"
path.write_text(text.replace(needle, section, 1), encoding="utf-8")
PY

git switch -c "release/v$VERSION"
git add pom.xml CHANGELOG.md
git commit -m "chore(release): v$VERSION"

if ! ./scripts/check-version.sh; then
    echo "Version gate failed after the bump; inspect the branch before pushing." >&2
    exit 1
fi

git push -u origin "release/v$VERSION"

cat > /tmp/paie237-release-pr.md <<EOF
## Release v$VERSION

- [x] Tous les gates sont verts avant le bump.
- [x] \`pom.xml\` passe en $VERSION.
- [x] \`CHANGELOG.md\` contient la section [$VERSION].
- [ ] Merge via PR.
- [ ] Apres merge : \`./scripts/tag-release.sh v$VERSION\`.
- [ ] Verifier la release GitHub : DEB, MSI, DMG, images applicatives, SHA256SUMS,
      \`mise-a-jour.properties\` et statut de signature (non signe par defaut).
- [ ] Lire \`docs/release-runbook.md\` pour les verifications et la signature optionnelle.

EOF

gh pr create --base main --head "release/v$VERSION" \
    --title "chore(release): v$VERSION" \
    --body-file /tmp/paie237-release-pr.md \
    --label "type:chore" --label "area:build" --label "priority:p0"
