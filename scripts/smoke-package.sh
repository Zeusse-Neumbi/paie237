#!/usr/bin/env bash
#
# PAIE 237 - smoke test des paquets natifs Linux et macOS.
#
# Construit (ou reutilise) l'image applicative jpackage, lance le lanceur du paquet
# en mode smoke avec une base temporaire, verifie le code de sortie, PRAGMA
# user_version, les tables du noyau et l'integrite SQLite, puis nettoie.
#
# Windows n'est pas couvert par ce script : le workflow de smoke utilise PowerShell
# sur l'image applicative MSI/EXE. Voir docs/smoke-packages.md.
#
set -uo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

EXPECTED_VERSION=1
TABLES_CORE=(
    entreprise
    utilisateur
    employe
    contrat
    rubrique
    periode_paie
    element_paie
    bulletin
    ligne_bulletin
    parametre_paie
    bareme_irpp
    journal_audit
    parametre_app
)

BUILD_MODE=auto

usage() {
    cat <<'EOF'
Usage: ./scripts/smoke-package.sh [options]

Options:
  --skip-build  Reutilise target/dist sans recompiler (echec si l'image manque).
  --build       Reconstruit l'image et l'installateur avec -Pdist.
  -h, --help    Affiche cette aide.

La base de smoke est un fichier temporaire : PAIE237_HOME et PAIE237_DB ne pointent
jamais vers les donnees de l'utilisateur. Aucun mot de passe n'est lu ni journalise.
EOF
}

for argument in "$@"; do
    case "$argument" in
        --skip-build) BUILD_MODE=skip ;;
        --build) BUILD_MODE=force ;;
        -h | --help)
            usage
            exit 0
            ;;
        *)
            printf 'Argument inconnu : %s\n\n' "$argument" >&2
            usage >&2
            exit 2
            ;;
    esac
done

fail() {
    printf 'SMOKE PACKAGE: FAIL (%s)\n' "$*" >&2
    exit 1
}

info() {
    printf 'SMOKE PACKAGE: %s\n' "$*"
}

case "$(uname -s)" in
    Linux*)
        PLATFORM=linux
        APP_IMAGE="target/dist/app-image/PAIE237/bin/PAIE237"
        INSTALLER_MOTIF="*.deb"
        ;;
    Darwin*)
        PLATFORM=macos
        APP_IMAGE="target/dist/app-image/PAIE237.app/Contents/MacOS/PAIE237"
        INSTALLER_MOTIF="*.dmg"
        ;;
    *)
        fail "systeme non supporte par ce script ; sous Windows, voir docs/smoke-packages.md"
        ;;
esac

if [[ "$BUILD_MODE" == force || ( "$BUILD_MODE" == auto && ! -x "$APP_IMAGE" ) ]]; then
    info "construction du paquet $PLATFORM avec ./mvnw -Pdist"
    if ! ./mvnw -B -ntp -Pdist clean -DskipTests package; then
        fail "construction du paquet"
    fi
fi

[[ -x "$APP_IMAGE" ]] || fail "image applicative absente ou non executable : $APP_IMAGE"

WORK_ROOT="${RUNNER_TEMP:-${TMPDIR:-/tmp}}"
mkdir -p "$WORK_ROOT" || fail "dossier temporaire indisponible : $WORK_ROOT"
TMP_DIR="$(mktemp -d "$WORK_ROOT/paie237-smoke.XXXXXX")" || fail "creation du dossier temporaire"
cleanup() {
    rm -rf "$TMP_DIR"
}
trap cleanup EXIT INT TERM

export PAIE237_HOME="$TMP_DIR/home"
mkdir -p "$PAIE237_HOME" || fail "creation du dossier PAIE237_HOME"
# Aucun compte initial, aucune fixture de demonstration, aucun smoke imbrique.
unset PAIE237_ADMIN_PASSWORD PAIE237_COMPTABLE_PASSWORD PAIE237_DEMO PAIE237_SMOKE 2>/dev/null || true

expected_version="$(
    sed -n 's/.*VERSION_SCHEMA = \([0-9][0-9]*\).*/\1/p' \
        src/main/java/cm/paie237/infrastructure/persistence/Database.java | head -n 1
)"
[[ -n "$expected_version" ]] || expected_version="$EXPECTED_VERSION"

verifier_schema() {
    local label="$1"
    local base="$2"
    local python_cmd=""

    if command -v python3 >/dev/null 2>&1; then
        python_cmd="python3"
    elif command -v python >/dev/null 2>&1; then
        python_cmd="python"
    fi

    if [[ -n "$python_cmd" ]]; then
        "$python_cmd" - "$base" "$expected_version" <<'PY' || return 1
import sqlite3
import sys

base, expected_version = sys.argv[1], int(sys.argv[2])
tables = [
    "entreprise", "utilisateur", "employe", "contrat", "rubrique", "periode_paie",
    "element_paie", "bulletin", "ligne_bulletin", "parametre_paie", "bareme_irpp",
    "journal_audit", "parametre_app",
]
connection = sqlite3.connect(base)
try:
    version = connection.execute("PRAGMA user_version").fetchone()[0]
    if version != expected_version:
        raise SystemExit(f"user_version={version}, attendu {expected_version}")
    existantes = {row[0] for row in connection.execute(
        "SELECT name FROM sqlite_master WHERE type = 'table'")}
    manquantes = [table for table in tables if table not in existantes]
    if manquantes:
        raise SystemExit("tables manquantes : " + ", ".join(manquantes))
    integrite = connection.execute("PRAGMA integrity_check").fetchone()[0]
    if integrite.lower() != "ok":
        raise SystemExit(f"integrite SQLite : {integrite}")
    print(f"SMOKE DB OK user_version={version} tables={len(tables)} integrity={integrite}")
finally:
    connection.close()
PY
        return $?
    fi

    if command -v sqlite3 >/dev/null 2>&1; then
        local version
        version="$(sqlite3 "$base" 'PRAGMA user_version;')" || return 1
        [[ "$version" == "$expected_version" ]] || {
            printf 'user_version=%s, attendu %s\n' "$version" "$expected_version" >&2
            return 1
        }
        local table
        for table in "${TABLES_CORE[@]}"; do
            [[ "$(sqlite3 "$base" "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '$table';")" == "1" ]] || {
                printf 'table manquante : %s\n' "$table" >&2
                return 1
            }
        done
        local integrite
        integrite="$(sqlite3 "$base" 'PRAGMA integrity_check;')" || return 1
        [[ "$integrite" == "ok" ]] || {
            printf 'integrite SQLite : %s\n' "$integrite" >&2
            return 1
        }
        printf 'SMOKE DB OK user_version=%s tables=%s integrity=%s\n' "$version" "${#TABLES_CORE[@]}" "$integrite"
        return 0
    fi

    info "$label: verification SQL externe ignoree (python3/python/sqlite3 absents)"
    return 0
}

smoke_one() {
    local label="$1"
    local launcher="$2"
    local base="$3"
    local log="$4"
    local mode="$5"

    [[ -x "$launcher" ]] || fail "$label : lanceur absent ou non executable ($launcher)"

    local code
    if [[ "$mode" == env ]]; then
        PAIE237_SMOKE=true PAIE237_DB="$base" "$launcher" >"$log" 2>&1
        code=$?
    else
        PAIE237_DB="$base" "$launcher" --smoke-test >"$log" 2>&1
        code=$?
    fi

    if ((code != 0)); then
        printf -- '--- sortie %s ---\n' "$label" >&2
        cat "$log" >&2
        fail "$label : code de sortie $code"
    fi
    [[ -s "$base" ]] || fail "$label : base temporaire absente ou vide"
    verifier_schema "$label" "$base" || fail "$label : schema non conforme"
    info "$label : PASS (code 0)"
}

smoke_one "image applicative" "$APP_IMAGE" "$TMP_DIR/app-image.db" "$TMP_DIR/app-image.log" arg

if [[ "$PLATFORM" == linux ]]; then
    deb="$(find target/dist -maxdepth 1 -type f -name "$INSTALLER_MOTIF" -print -quit)"
    if [[ -n "$deb" ]]; then
        if command -v dpkg-deb >/dev/null 2>&1; then
            extraction="$TMP_DIR/deb"
            mkdir -p "$extraction" || fail "creation du dossier d'extraction DEB"
            dpkg-deb -x "$deb" "$extraction" || fail "extraction du DEB"
            deb_launcher="$(find "$extraction" -type f -path '*/bin/PAIE237' -print -quit)"
            [[ -n "$deb_launcher" ]] || fail "lanceur PAIE237 introuvable dans le DEB extrait"
            smoke_one "DEB extrait (variable PAIE237_SMOKE)" "$deb_launcher" "$TMP_DIR/deb.db" "$TMP_DIR/deb.log" env
        else
            info "DEB ignore : dpkg-deb absent"
        fi
    else
        info "installateur DEB absent : verification limitee a l'image applicative"
    fi
fi

info "PASS sur $PLATFORM : image applicative, schema $expected_version, base temporaire nettoyee"
