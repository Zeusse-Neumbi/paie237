#!/usr/bin/env bash
#
# PAIE 237 - generate the update manifest attached to a GitHub Release.
#
# Usage: ./scripts/genere-manifeste-maj.sh <version> <dist-dir> <owner/repo> <output>
#
# The manifest is a properties file read by
# cm.paie237.infrastructure.miseajour.CanalMiseAJourGithub. It is published as the
# stable asset URL:
#   https://github.com/<owner/repo>/releases/latest/download/mise-a-jour.properties
#
# It contains no secret. Installers remain verifiable with SHA256SUMS and the GitHub
# build provenance attestation; the manifest is not signed with a project key.
#
set -euo pipefail

VERSION="${1:-}"
DIST_DIR="${2:-}"
REPO="${3:-}"
OUTPUT="${4:-}"

if [[ -z "$VERSION" || -z "$DIST_DIR" || -z "$REPO" || -z "$OUTPUT" ]]; then
    echo "Usage: $0 <version> <dist-dir> <owner/repo> <output>" >&2
    exit 2
fi
if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+([-+][0-9A-Za-z.-]+)?$ ]]; then
    echo "Invalid SemVer version: $VERSION" >&2
    exit 2
fi
if [[ ! "$REPO" =~ ^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$ ]]; then
    echo "Invalid repository: $REPO (expected owner/repo)" >&2
    exit 2
fi
if [[ ! -d "$DIST_DIR" ]]; then
    echo "Distribution directory not found: $DIST_DIR" >&2
    exit 1
fi

KEYS=("linux.deb" "linux.app" "windows.msi" "windows.app" "macos.dmg" "macos.app")
FILES=(
    "paie237-linux.deb"
    "paie237-linux-app.tar.gz"
    "paie237-windows.msi"
    "paie237-windows-app.zip"
    "paie237-macos.dmg"
    "paie237-macos-app.tar.gz"
)

TAG="v$VERSION"
BASE="https://github.com/$REPO/releases/download/$TAG"
PAGE="https://github.com/$REPO/releases/tag/$TAG"

TEMP="$(mktemp "${TMPDIR:-/tmp}/paie237-manifeste.XXXXXX")"
trap 'rm -f "$TEMP"' EXIT

{
    echo "# PAIE 237 - manifeste de mise a jour"
    echo "# Genere par scripts/genere-manifeste-maj.sh ; ne pas modifier a la main."
    echo "format=1"
    echo "version=$VERSION"
    echo "tag=$TAG"
    echo "release.url=$PAGE"
    for i in "${!KEYS[@]}"; do
        cle="${KEYS[$i]}"
        fichier="${FILES[$i]}"
        chemin="$DIST_DIR/$fichier"
        if [[ ! -f "$chemin" ]]; then
            echo "Missing release artefact: $chemin" >&2
            exit 1
        fi
        echo "asset.$cle.url=$BASE/$fichier"
        echo "asset.$cle.sha256=$(sha256sum "$chemin" | cut -d ' ' -f 1)"
    done
} >"$TEMP"

mkdir -p "$(dirname "$OUTPUT")"
mv "$TEMP" "$OUTPUT"
trap - EXIT
echo "Update manifest written to $OUTPUT"
