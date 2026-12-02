#!/usr/bin/env bash
set -euo pipefail

ROOT="design/prototype"
test -f "$ROOT/index.html"
test -f "$ROOT/styles.css"
test -f "$ROOT/app.js"

if grep -nE 'https?://' "$ROOT/index.html" "$ROOT/styles.css" "$ROOT/app.js" \
    | grep -vE 'localhost|127\.0\.0\.1' >/dev/null; then
    echo "External URL found in prototype" >&2
    exit 1
fi

grep -q 'styles.css' "$ROOT/index.html"
grep -q 'app.js' "$ROOT/index.html"

echo "Prototype files:"
wc -c "$ROOT/index.html" "$ROOT/styles.css" "$ROOT/app.js"
echo "No external URLs; CSS/JS linked."
