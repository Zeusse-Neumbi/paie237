#!/usr/bin/env bash
#
# PAIE 237 - version gate.
#
# Checks:
# - Maven project version is readable.
# - Main/feature branches keep a -SNAPSHOT version.
# - Release branches and tags use a release version.
# - A tag vX.Y.Z matches the Maven version X.Y.Z.
# - CHANGELOG.md contains an Unreleased section (dev) or the release section.
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

VERSION="$(./mvnw -q -DforceStdout help:evaluate -Dexpression=project.version 2>/dev/null | tail -n 1)"
if [[ -z "$VERSION" ]]; then
    echo "GATE version: FAIL (cannot read project.version)"
    exit 1
fi

# GitHub Actions checks out a detached HEAD on pull_request events; GITHUB_HEAD_REF
# carries the source branch and keeps the release-branch rule enforceable in CI.
BRANCH="${GITHUB_HEAD_REF:-$(git branch --show-current 2>/dev/null || true)}"
LOCAL_TAG="$(git describe --tags --exact-match 2>/dev/null || true)"
TAG="${GITHUB_REF_NAME:-$LOCAL_TAG}"
REF_TYPE="${GITHUB_REF_TYPE:-}"

echo "version: $VERSION"
echo "branch:  ${BRANCH:-<detached>}"
echo "tag:     ${TAG:-<none>}"

if [[ -n "$TAG" && ( "$REF_TYPE" == "tag" || -n "$LOCAL_TAG" ) ]]; then
    if [[ "$TAG" != "v$VERSION" ]]; then
        echo "GATE version: FAIL (tag $TAG does not match v$VERSION)"
        exit 1
    fi
elif [[ "$BRANCH" == release/v* ]]; then
    if [[ "$VERSION" == *-SNAPSHOT ]]; then
        echo "GATE version: FAIL (release branch must not use -SNAPSHOT)"
        exit 1
    fi
else
    if [[ "$VERSION" != *-SNAPSHOT ]]; then
        echo "GATE version: FAIL (non-release branch must use -SNAPSHOT)"
        exit 1
    fi
fi

if [[ ! -f CHANGELOG.md ]]; then
    echo "GATE version: FAIL (CHANGELOG.md missing)"
    exit 1
fi

if [[ "$VERSION" == *-SNAPSHOT ]]; then
    if ! grep -q '^## \[Unreleased\]' CHANGELOG.md; then
        echo "GATE version: FAIL (CHANGELOG.md has no Unreleased section)"
        exit 1
    fi
else
    if ! grep -q "^## \[$VERSION\]" CHANGELOG.md; then
        echo "GATE version: FAIL (CHANGELOG.md has no section for $VERSION)"
        exit 1
    fi
fi

