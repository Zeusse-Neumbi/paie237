#!/usr/bin/env bash
#
# PAIE 237 - start the next development iteration after a release.
#
# Usage: ./scripts/next-iteration.sh X.Y.Z-SNAPSHOT
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

VERSION="${1:-}"
if [[ -z "$VERSION" ]]; then
    echo "Usage: $0 X.Y.Z-SNAPSHOT" >&2
    exit 2
fi
if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+-SNAPSHOT$ ]]; then
    echo "Invalid snapshot version: $VERSION (expected X.Y.Z-SNAPSHOT)" >&2
    exit 2
fi
if [[ -n "$(git status --porcelain)" ]]; then
    echo "Working tree is not clean." >&2
    exit 1
fi
if [[ "$(git branch --show-current)" != "main" ]]; then
    echo "Start the next iteration from main." >&2
    exit 1
fi
git fetch origin main
if [[ "$(git rev-parse main)" != "$(git rev-parse origin/main)" ]]; then
    echo "Local main is not up to date with origin/main." >&2
    exit 1
fi

# Keep project.build.outputTimestamp deterministic: versions:set defaults to
# updateBuildOutputTimestampPolicy=onchange and would stamp the bump time in the POM.
./mvnw -B -ntp versions:set -DnewVersion="$VERSION" -DgenerateBackupPoms=false \
    -DupdateBuildOutputTimestampPolicy=never

python3 - <<'PY'
from pathlib import Path
path = Path("CHANGELOG.md")
text = path.read_text(encoding="utf-8")
if "## [Unreleased]" not in text:
    marker = "## ["
    index = text.find(marker)
    if index == -1:
        text = text.rstrip() + "\n\n## [Unreleased]\n"
    else:
        text = text[:index] + "## [Unreleased]\n\n" + text[index:]
    path.write_text(text, encoding="utf-8")
PY

git switch -c chore/next-iteration
git add pom.xml CHANGELOG.md
git commit -m "chore: reprend le developpement en $VERSION"
./scripts/check-version.sh
git push -u origin HEAD
gh pr create --base main \
    --title "chore: reprend le developpement en $VERSION" \
    --body "Reprise du developpement apres release.

- [x] Version Maven : $VERSION
- [x] Section Unreleased dans CHANGELOG.md
- [ ] Merge via PR" \
    --label "type:chore" --label "area:build" --label "priority:p1"
