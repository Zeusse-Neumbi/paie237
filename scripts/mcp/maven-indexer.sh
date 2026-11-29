#!/usr/bin/env bash
#
# Lance le serveur MCP maven-indexer avec un Node compatible.
#
# maven-indexer utilise better-sqlite3, dont les binaires precompiles peuvent ne pas
# exister pour la derniere version de Node. On prefere Node 22 LTS quand nvm est present.
#
set -euo pipefail

NVM_DIR="${NVM_DIR:-$HOME/.nvm}"
if [[ -s "$NVM_DIR/nvm.sh" ]]; then
    # shellcheck disable=SC1091
    source "$NVM_DIR/nvm.sh"
    if nvm use 22 >/dev/null 2>&1; then
        exec npx --yes maven-indexer-mcp@1.2.1
    fi
fi

exec npx --yes maven-indexer-mcp@1.2.1
