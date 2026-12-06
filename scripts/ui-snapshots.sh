#!/usr/bin/env bash
#
# PAIE 237 - captures des vrais ecrans, planche contact et rapport de fidelite.
#
# Le harnais JavaFX (SnapshotApp) charge les vrais FXML et controleurs sur une base
# de demonstration temporaire. La fenetre n'est jamais affichee : la scene est forcee
# a 1440x1024 puis 1280x800. Les PNG, la planche contact, les diffs ImageMagick et le
# rapport sont ecrits dans target/ui-snapshots/ (jamais versionne).
#
# Prerequis : un affichage reel (DISPLAY), ImageMagick 6 (convert, montage, compare)
# et le JDK du projet. Xvfb n'est pas installe : ce harnais n'est pas un prerequis CI.
#
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

SORTIE="target/ui-snapshots"
BASE="$SORTIE/demo/demo.db"
REFERENCE="design/reference"

die() {
    printf 'ERREUR: %s\n' "$*" >&2
    exit 1
}

[[ -n "${DISPLAY:-}" ]] || die "DISPLAY est vide. Lancer sur un affichage reel (DISPLAY=:0)."
for outil in java convert montage compare identify; do
    command -v "$outil" >/dev/null 2>&1 || die "$outil introuvable (ImageMagick 6 requis)."
done

mkdir -p "$SORTIE"

# Repartir d'un dossier propre : aucune capture, planche ou diff perime ne doit
# pouvoir satisfaire les verifications de dimensions ou de nombre de fichiers.
rm -f "$SORTIE"/*.png "$SORTIE"/rapport-captures.txt "$SORTIE"/audit-*.txt "$SORTIE"/classpath.txt

# #83 ajoute un verrou <base>.lock : le retirer avec les fichiers SQLite annexes.
nettoyer_base() {
    rm -f "$BASE" "$BASE-wal" "$BASE-shm" "$BASE.lock"
}
nettoyer_base

printf '=== Compilation des sources et des tests ===\n'
./mvnw -q -B -ntp test-compile

printf '=== Resolution du classpath ===\n'
./mvnw -q -B -ntp dependency:build-classpath \
    -Dmdep.outputFile="$SORTIE/classpath.txt" \
    -Dmdep.includeScope=test

JFX_VERSION="$(sed -n 's:.*<javafx.version>\(.*\)</javafx.version>.*:\1:p' pom.xml)"
[[ -n "$JFX_VERSION" ]] || die "javafx.version introuvable dans pom.xml."
JFX_MODULE_PATH="$(
    find "$HOME/.m2/repository/org/openjfx" -path "*/$JFX_VERSION/*" \
        -name '*.jar' ! -name '*-sources.jar' ! -name '*-javadoc.jar' -size +1k \
        | sort | paste -sd:
)"
[[ -n "$JFX_MODULE_PATH" ]] || die "Modules JavaFX $JFX_VERSION introuvables dans ~/.m2."
CLASSPATH="$(
    tr ':' '\n' < "$SORTIE/classpath.txt" \
        | grep -v '/org/openjfx/' \
        | paste -sd:
)"

printf '=== Captures JavaFX (1440x1024 et 1280x800) ===\n'
java -Dfile.encoding=UTF-8 \
    --module-path "$JFX_MODULE_PATH" \
    --add-modules javafx.controls,javafx.fxml \
    -cp "target/classes:target/test-classes:$CLASSPATH" \
    cm.paie237.ui.snapshot.SnapshotApp \
    --sortie="$SORTIE" --base="$BASE"

# Le harnais doit produire exactement les dimensions annoncees, sans dependre du WM.
for taille in 1440x1024 1280x800; do
    for capture in "$SORTIE"/*-"$taille".png; do
        [[ -e "$capture" ]] || die "Aucune capture $taille."
        dimensions="$(identify -format '%wx%h' "$capture")"
        [[ "$dimensions" == "$taille" ]] || die "$capture fait $dimensions au lieu de $taille."
    done
done
[[ "$(find "$SORTIE" -maxdepth 1 -name '*-1440x1024.png' | wc -l)" -eq 9 ]] \
    || die "9 captures 1440x1024 attendues."
[[ "$(find "$SORTIE" -maxdepth 1 -name '*-1280x800.png' | wc -l)" -eq 9 ]] \
    || die "9 captures 1280x800 attendues."

printf '=== Planches contact ===\n'
for taille in 1440x1024 1280x800; do
    args=()
    for capture in $(find "$SORTIE" -maxdepth 1 -name "*-$taille.png" | sort); do
        args+=(-label "$(basename "$capture")" "$capture")
    done
    montage "${args[@]}" \
        -tile 3x -geometry 480x341+12+12 \
        -background '#0B2447' -fill '#FFFFFF' -pointsize 18 -depth 8 \
        "$SORTIE/planche-contact-$taille.png"
done

printf '=== Diffs RMSE contre design/reference ===\n'
declare -A REFERENCES=(
    [connexion]="page-1-001.png"
    [tableau-de-bord]="page-2-002.png"
    [employes]="page-3-003.png"
    [dossier-employe]="page-53-053.png"
    [elements-de-paie]="page-4-004.png"
    [calcul-de-la-paie]="page-5-005.png"
    [etat-des-paies]="page-6-006.png"
    [fiches-de-paie]="page-7-007.png"
    [parametres]="page-8-008.png"
)
declare -A STATUTS=(
    [connexion]="reel"
    [tableau-de-bord]="reel"
    [employes]="reel"
    [dossier-employe]="reel"
    [elements-de-paie]="placeholder (#28)"
    [calcul-de-la-paie]="placeholder (#62)"
    [etat-des-paies]="placeholder (#62)"
    [fiches-de-paie]="placeholder (#32)"
    [parametres]="placeholder (#63)"
)

lignes_diff=()
for ecran in connexion tableau-de-bord employes dossier-employe elements-de-paie \
    calcul-de-la-paie etat-des-paies fiches-de-paie parametres; do
    reference="$REFERENCE/${REFERENCES[$ecran]}"
    capture="$SORTIE/$ecran-1440x1024.png"
    diff="$SORTIE/diff-$ecran.png"
    [[ -f "$reference" ]] || die "Reference absente : $reference"
    metric_file="$(mktemp)"
    compare -metric RMSE "$capture" "$reference" "$diff" 2> "$metric_file" || true
    metrique="$(cat "$metric_file")"
    rm -f "$metric_file"
    absolu="${metrique%% (*}"
    normalise="$(sed -n 's/.*(\(.*\))/\1/p' <<< "$metrique")"
    [[ -n "$normalise" ]] || normalise="0"
    pourcentage="$(awk -v n="$normalise" 'BEGIN { printf "%.2f", n * 100 }')"
    lignes_diff+=("$ecran|${STATUTS[$ecran]}|${REFERENCES[$ecran]}|$absolu|$normalise|$pourcentage")
done

printf '=== Rapport ===\n'
RAPPORT="$SORTIE/rapport-captures.txt"
{
    echo "PAIE 237 - rapport de captures et de fidelite"
    echo "Genere le : $(date '+%Y-%m-%d %H:%M:%S %Z')"
    echo "Affichage  : DISPLAY=$DISPLAY"
    echo "Java       : $(java -version 2>&1 | head -1)"
    echo "JavaFX     : $JFX_VERSION"
    echo "ImageMagick: $(convert -version | head -1)"
    echo
    echo "1. Captures produites"
    echo "---------------------"
    echo "9 ecrans x 2 tailles = 18 PNG, dimensions verifiees par identify."
    echo "Les captures 1280x800 n'ont pas de reference : design/reference est en 1440x1024."
    echo
    printf '%-22s %-20s %s\n' "ECRAN" "STATUT" "FICHIERS"
    for ecran in connexion tableau-de-bord employes dossier-employe elements-de-paie \
        calcul-de-la-paie etat-des-paies fiches-de-paie parametres; do
        printf '%-22s %-20s %s\n' "$ecran" "${STATUTS[$ecran]}" "$ecran-{1440x1024,1280x800}.png"
    done
    echo
    echo "2. Diffs RMSE (1440x1024, ImageMagick compare)"
    echo "----------------------------------------------"
    printf '%-22s %-20s %-22s %-12s %-11s %s\n' "ECRAN" "STATUT" "REFERENCE" "RMSE" "NORMALISE" "ECART"
    for ligne in "${lignes_diff[@]}"; do
        IFS='|' read -r ecran statut reference absolu normalise pourcentage <<< "$ligne"
        printf '%-22s %-20s %-22s %-12s %-11s %s %%\n' \
            "$ecran" "$statut" "$reference" "$absolu" "$normalise" "$pourcentage"
    done
    echo
    echo "Lecture : le RMSE est indicatif. Les references sont des maquettes 1440x1024"
    echo "avec la marque et les donnees de demonstration d'origine ; l'application livre"
    echo "PAIE 237 et la fixture 42 employes. La structure, les tokens et les tailles se"
    echo "verifient sur les captures, pas sur un seuil RMSE global."
    echo
    echo "3. Ecarts et proprietaires"
    echo "---------------------------"
    echo "- Elements de paie : ecran a venir, capture honnete. Proprietaire #28."
    echo "- Calcul de la paie et etat des paies : ecrans a venir. Proprietaire #62."
    echo "- Fiches de paie et documents : ecran a venir. Proprietaire #32."
    echo "- Parametres, modales et etats transverses : ecran a venir. Proprietaire #63."
    echo "- Aucune fidelite n'est revendiquee pour ces cinq routes : le placeholder est"
    echo "  la preuve du perimetre reellement livre."
    echo
    if [[ -f "$SORTIE/audit-contraste.txt" ]]; then
        cat "$SORTIE/audit-contraste.txt"
    else
        echo "4. Audit de contraste : non execute (audit-contraste.txt absent)."
    fi
    echo
    echo "5. Fichiers generes (non versionnes)"
    echo "-------------------------------------"
    echo "- 18 captures PNG"
    echo "- planche-contact-1440x1024.png et planche-contact-1280x800.png"
    echo "- 9 diffs PNG nommes diff-<ecran>.png"
    echo "- rapport-captures.txt (ce fichier), classpath.txt, demo/demo.db"
} > "$RAPPORT"

# Le fichier de classpath n'est pas une preuve de fidelite.
rm -f "$SORTIE/classpath.txt"
nettoyer_base

echo
printf 'Rapport : %s\n' "$RAPPORT"
printf 'GATE captures: PASS\n'
