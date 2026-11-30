#!/usr/bin/env bash
#
# Installe les hooks Git du depot (pre-push) sans dependance externe.
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

chmod +x .githooks/*
git config core.hooksPath .githooks

echo "Hooks installes : core.hooksPath=.githooks"
echo "Le hook pre-push refuse main et lance ./scripts/gates.sh fast."
echo "Derogation ponctuelle : SKIP_GATES=1 git push"
