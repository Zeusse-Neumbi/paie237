#!/usr/bin/env bash
#
# PAIE 237 - tag a merged release and trigger the release workflow.
#
# Usage: ./scripts/tag-release.sh vX.Y.Z
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

TAG="${1:-}"
if [[ -z "$TAG" ]]; then
    echo "Usage: $0 vX.Y.Z" >&2
    exit 2
fi
if [[ ! "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Invalid tag: $TAG (expected vX.Y.Z)" >&2
    exit 2
fi

if [[ -n "$(git status --porcelain)" ]]; then
    echo "Working tree is not clean." >&2
    exit 1
fi
if [[ "$(git branch --show-current)" != "main" ]]; then
    echo "Tag the release from main." >&2
    exit 1
fi
git fetch origin main
if [[ "$(git rev-parse main)" != "$(git rev-parse origin/main)" ]]; then
    echo "Local main is not up to date with origin/main." >&2
    exit 1
fi

VERSION="$(./mvnw -q -DforceStdout help:evaluate -Dexpression=project.version 2>/dev/null | tail -n 1)"
if [[ "v$VERSION" != "$TAG" ]]; then
    echo "Tag $TAG does not match Maven version $VERSION." >&2
    exit 1
fi
if [[ "$VERSION" == *-SNAPSHOT ]]; then
    echo "Cannot tag a SNAPSHOT version." >&2
    exit 1
fi
if git rev-parse "$TAG" >/dev/null 2>&1; then
    echo "Tag $TAG already exists." >&2
    exit 1
fi

git tag -a "$TAG" -m "PAIE 237 $TAG"
git push origin "$TAG"
echo "Pushed $TAG. The release workflow will build Linux DEB, Windows MSI, macOS DMG,"
echo "their application images, SHA256SUMS and the update manifest (unsigned by default)."
