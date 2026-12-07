#!/usr/bin/env bash
#
# PAIE 237 - executable quality gates.
#
# Every gate prints its scope, the exact command, and a final PASS/FAIL line.
# Exit code is 0 only when every requested gate passed.
#
set -uo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

FAILED=()

usage() {
    cat <<'EOF'
Usage: ./scripts/gates.sh <gate> [gate...]

Gates:
  compile       Compilation stricte (Error Prone, NullAway, -Werror)
  format        Spotless check (Palantir, 120 colonnes)
  tests         Tests JUnit 5 (unitaires, integration)
  architecture  ArchUnit uniquement
  coverage      Tests + JaCoCo report + seuils
  forbidden     Forbidden APIs (System.out, locale/charset par defaut, internes)
  dependencies  Analyse des dependances declarees/utilisees
  version       Coherence version Maven, CHANGELOG, tag
  mutation      PIT moteur + cycle de vie periode (profil mutation)
  package       Image jpackage de l'OS courant
  smoke         Paquet de l'OS courant : lanceur en mode smoke, base temporaire
  fast          compile + format + tests + architecture + coverage
  ci            fast + forbidden + dependencies + version
  all           ci + mutation + package + smoke
  list          Affiche la matrice des gates
  help          Cette aide

Examples:
  ./scripts/gates.sh format
  ./scripts/gates.sh all
  ./scripts/gates.sh compile tests
EOF
}

list_gates() {
    cat <<'EOF'
GATE          SCOPE                                                    COMMAND
compile       Toutes les sources principales                           ./mvnw -B -ntp clean -DskipTests compile
format        Tous les fichiers Java                                  ./mvnw -B -ntp spotless:check
tests         Toutes les classes de test                               ./mvnw -B -ntp clean test
architecture  Regles ArchUnit                                          ./mvnw -B -ntp clean test -Dtest=ArchitectureTest
coverage      Tests + JaCoCo (bundle 80/65, moteur 95/85)              ./mvnw -B -ntp clean test jacoco:report jacoco:check
forbidden     Bytecode principal contre les APIs interdites            ./mvnw -B -ntp clean compile de.thetaphi:forbiddenapis:check
dependencies  Dependances declarees/utilisees                          ./mvnw -B -ntp clean compile dependency:analyze-only
version       Version Maven + CHANGELOG + tag                          ./scripts/check-version.sh
mutation      domain.calculation + PeriodePaieService, seuil 90 %      ./mvnw -B -ntp -Pmutation clean verify
package       Installateur + image applicative de l'OS courant      ./mvnw -B -ntp -Pdist clean -DskipTests package
smoke         Lanceur du paquet, base temporaire, schema verifie    ./scripts/smoke-package.sh
fast          compile + format + tests + architecture + coverage       (aggregat)
ci            fast + forbidden + dependencies + version                (aggregat)
all           ci + mutation + package + smoke                          (aggregat)
EOF
}

run_gate() {
    local name="$1"
    local scope="$2"
    shift 2

    printf '\n=== GATE %s ===\n' "$name"
    printf 'scope:   %s\n' "$scope"
    printf 'command: %s\n' "$*"

    "$@"
    local code=$?
    if ((code == 0)); then
        printf 'GATE %s: PASS\n' "$name"
        return 0
    fi

    printf 'GATE %s: FAIL (exit %s)\n' "$name" "$code"
    FAILED+=("$name")
    return 1
}

gate_compile() {
    run_gate "compile" "sources principales, compilation stricte" \
        ./mvnw -B -ntp clean -DskipTests compile
}

gate_format() {
    run_gate "format" "tous les fichiers Java, Spotless check" \
        ./mvnw -B -ntp spotless:check
}

gate_tests() {
    run_gate "tests" "tests unitaires et d'integration, sans JavaFX" \
        ./mvnw -B -ntp clean test
}

gate_architecture() {
    run_gate "architecture" "regles ArchUnit" \
        ./mvnw -B -ntp clean test -Dtest=ArchitectureTest
}

gate_coverage() {
    run_gate "coverage" "tests + JaCoCo, bundle 80/65 et moteur 95/85" \
        ./mvnw -B -ntp clean test jacoco:report jacoco:check
}

gate_forbidden() {
    run_gate "forbidden" "bytecode principal, APIs interdites" \
        ./mvnw -B -ntp clean compile de.thetaphi:forbiddenapis:check
}

gate_dependencies() {
    run_gate "dependencies" "analyse des dependances declarees/utilisees" \
        ./mvnw -B -ntp clean compile dependency:analyze-only
}

gate_version() {
    run_gate "version" "version Maven, CHANGELOG et tag" \
        ./scripts/check-version.sh
}

gate_mutation() {
    run_gate "mutation" "PIT sur domain.calculation et PeriodePaieService, seuil 90 %" \
        ./mvnw -B -ntp -Pmutation clean verify
}

gate_package() {
    run_gate "package" "installateur et image applicative de l'OS courant" \
        ./mvnw -B -ntp -Pdist clean -DskipTests package || return 1

    local motif
    case "$(uname -s)" in
        Linux*) motif="*.deb" ;;
        Darwin*) motif="*.dmg" ;;
        MINGW*|MSYS*|CYGWIN*) motif="*.msi" ;;
        *) motif="" ;;
    esac

    if [[ -n "$motif" ]] && ! find target/dist -type f -name "$motif" -print -quit | grep -q .; then
        printf 'GATE package: FAIL (aucun installateur %s dans target/dist)\n' "$motif"
        FAILED+=("package-artifact")
        return 1
    fi
    if [[ ! -d target/dist/app-image ]]; then
        printf 'GATE package: FAIL (image applicative absente de target/dist/app-image)\n'
        FAILED+=("package-artifact")
        return 1
    fi
    printf 'GATE package: PASS (installateur %s + image applicative)\n' "${motif:-non defini}"
    return 0
}

gate_smoke() {
    run_gate "smoke" "lanceur du paquet de l'OS courant en mode smoke, base temporaire" \
        ./scripts/smoke-package.sh
}

gate_fast() {
    gate_compile || true
    gate_format || true
    gate_tests || true
    gate_architecture || true
    gate_coverage || true
}

gate_ci() {
    # Les gates "fast" terminent par coverage et laissent target/surefire-reports
    # et target/site/jacoco pour les artefacts CI. Les gates bytecode passent
    # avant pour ne pas les effacer.
    gate_forbidden || true
    gate_dependencies || true
    gate_version || true
    gate_fast || true
}

gate_all() {
    gate_ci || true
    gate_mutation || true
    gate_package || true
    gate_smoke || true
}

summary() {
    printf '\n=== SUMMARY ===\n'
    if ((${#FAILED[@]} == 0)); then
        printf 'ALL REQUESTED GATES: PASS\n'
        return 0
    fi
    printf 'FAILED GATES: %s\n' "${FAILED[*]}"
    printf 'RESULT: FAIL\n'
    return 1
}

if (($# == 0)); then
    usage
    exit 2
fi

for gate in "$@"; do
    case "$gate" in
        compile) gate_compile ;;
        format) gate_format ;;
        tests) gate_tests ;;
        architecture) gate_architecture ;;
        coverage) gate_coverage ;;
        forbidden) gate_forbidden ;;
        dependencies) gate_dependencies ;;
        version) gate_version ;;
        mutation) gate_mutation ;;
        package) gate_package ;;
        smoke) gate_smoke ;;
        fast) gate_fast ;;
        ci) gate_ci ;;
        all) gate_all ;;
        list) list_gates ;;
        help|-h|--help) usage ;;
        *)
            printf 'Unknown gate: %s\n\n' "$gate" >&2
            usage >&2
            exit 2
            ;;
    esac
done

summary
