#!/usr/bin/env bash
#
# PAIE 237 - captures des vrais ecrans, planche contact et rapport de fidelite.
#
# Le harnais JavaFX (SnapshotApp) charge les vrais FXML et controleurs sur une base
# de demonstration temporaire. Les captures sont forcees a 1440x1024 puis 1280x800.
# La fenetre n'est montree que pour l'audit clavier, dans une scene 1280x800.
# Les PNG, planches contact, diffs ImageMagick et rapports sont ecrits dans
# target/ui-snapshots/ (jamais versionne).
#
# Le script est volontairement strict : code de sortie de SnapshotApp, presence de
# SNAPSHOTS_OK, 34 captures, 2 planches, 9 diffs et 5 fichiers d'audit sont verifies
# avant d'afficher PASS. Un compare en erreur fait echouer la campagne.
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
LOG="$SORTIE/snapshot-app.log"
ECRANS=(
    connexion
    tableau-de-bord
    employes
    dossier-employe
    elements-de-paie
    calcul-de-la-paie
    etat-des-paies
    fiches-de-paie
    parametres
)
VUES_COMPLEMENTAIRES=(validation-paie variance-paie)
ETATS_PARAMETRES=(
    parametres-modale
    parametres-etat-vide
    parametres-etat-aucun-resultat
    parametres-etat-chargement
    parametres-etat-erreur
    parametres-etat-permission
)
TAILLES=(1440x1024 1280x800)

die() {
    printf 'ERREUR: %s\n' "$*" >&2
    exit 1
}

verifier_fichier() {
    [[ -s "$1" ]] || die "Fichier manquant ou vide : $1"
}

[[ -n "${DISPLAY:-}" ]] || die "DISPLAY est vide. Lancer sur un affichage reel (DISPLAY=:0)."
for outil in java convert montage compare identify; do
    command -v "$outil" >/dev/null 2>&1 || die "$outil introuvable (ImageMagick 6 requis)."
done

mkdir -p "$SORTIE"

# Repartir d'un dossier propre : aucune capture, planche, diff ou log perime ne
# doit pouvoir satisfaire les verifications de dimensions ou de nombre de fichiers.
rm -f "$SORTIE"/*.png "$SORTIE"/rapport-captures.txt "$SORTIE"/audit-*.txt \
    "$SORTIE"/classpath.txt "$SORTIE"/snapshot-app.log

# #83 ajoute un verrou <base>.lock : le retirer avec les fichiers SQLite annexes.
nettoyer_base() {
    rm -f "$BASE" "$BASE-wal" "$BASE-shm" "$BASE.lock"
}
nettoyer_base

printf '=== Compilation des sources et des tests ===\n'
# `clean` evite de reutiliser des classes d'une fusion ou d'une release precedente :
# l'audit de banniere a deja echoue sur un target incremental obsolete.
./mvnw -q -B -ntp clean test-compile
mkdir -p "$SORTIE"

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
statut_java=0
java -Dfile.encoding=UTF-8 \
    --module-path "$JFX_MODULE_PATH" \
    --add-modules javafx.controls,javafx.fxml \
    -cp "target/classes:target/test-classes:$CLASSPATH" \
    cm.paie237.ui.snapshot.SnapshotApp \
    --sortie="$SORTIE" --base="$BASE" 2>&1 | tee "$LOG" || statut_java=$?
if ((statut_java != 0)); then
    die "SnapshotApp a echoue (exit $statut_java). Voir $LOG."
fi
grep -qx 'SNAPSHOTS_OK' "$LOG" || die "SnapshotApp n'a pas signale SNAPSHOTS_OK. Voir $LOG."

# Le harnais doit produire exactement les dimensions annoncees, sans dependre du WM.
for ecran in "${ECRANS[@]}"; do
    for taille in "${TAILLES[@]}"; do
        capture="$SORTIE/$ecran-$taille.png"
        verifier_fichier "$capture"
        dimensions="$(identify -format '%wx%h' "$capture")"
        [[ "$dimensions" == "$taille" ]] || die "$capture fait $dimensions au lieu de $taille."
    done
done
for ecran in "${VUES_COMPLEMENTAIRES[@]}" "${ETATS_PARAMETRES[@]}"; do
    for taille in "${TAILLES[@]}"; do
        capture="$SORTIE/$ecran-$taille.png"
        verifier_fichier "$capture"
        dimensions="$(identify -format '%wx%h' "$capture")"
        [[ "$dimensions" == "$taille" ]] || die "$capture fait $dimensions au lieu de $taille."
    done
done

printf '=== Planches contact ===\n'
for taille in "${TAILLES[@]}"; do
    args=()
    while IFS= read -r capture; do
        args+=(-label "$(basename "$capture")" "$capture")
    done < <(find "$SORTIE" -maxdepth 1 -name "*-$taille.png" -print | sort)
    (( ${#args[@]} > 0 )) || die "Aucune capture pour la planche $taille."
    planche="$SORTIE/planche-contact-$taille.png"
    montage "${args[@]}" \
        -tile 3x -geometry 480x341+12+12 \
        -background '#0B2447' -fill '#FFFFFF' -pointsize 18 -depth 8 \
        "$planche"
    verifier_fichier "$planche"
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
    [elements-de-paie]="reel (#28)"
    [calcul-de-la-paie]="reel (#62)"
    [etat-des-paies]="reel (#62)"
    [fiches-de-paie]="reel (#32)"
    [parametres]="reel (#35, #63)"
)

lignes_diff=()
for ecran in "${ECRANS[@]}"; do
    reference="$REFERENCE/${REFERENCES[$ecran]}"
    capture="$SORTIE/$ecran-1440x1024.png"
    diff="$SORTIE/diff-$ecran.png"
    verifier_fichier "$reference"
    metric_file="$(mktemp)"
    code_compare=0
    LC_ALL=C compare -metric RMSE "$capture" "$reference" "$diff" 2> "$metric_file" || code_compare=$?
    # compare retourne 0 (identiques) ou 1 (difference) ; 2+ est une erreur reelle.
    if ((code_compare > 1)); then
        rm -f "$metric_file"
        die "compare a echoue pour $ecran (exit $code_compare)."
    fi
    metrique="$(cat "$metric_file")"
    rm -f "$metric_file"
    verifier_fichier "$diff"
    [[ "$metrique" =~ ^[0-9]+([.][0-9]+)?[[:space:]]+\([0-9.]+\)$ ]] \
        || die "Metrique RMSE illisible pour $ecran : '$metrique'."
    absolu="${metrique%% (*}"
    normalise="$(sed -n 's/.*(\(.*\))/\1/p' <<< "$metrique")"
    pourcentage="$(awk -v n="$normalise" 'BEGIN { printf "%.2f", n * 100 }')"
    lignes_diff+=("$ecran|${STATUTS[$ecran]}|${REFERENCES[$ecran]}|$absolu|$normalise|$pourcentage")
done

printf '=== Rapport ===\n'
verifier_fichier "$SORTIE/audit-contraste.txt"
verifier_fichier "$SORTIE/audit-clavier.txt"
grep -qx 'AUDIT_CLAVIER: PASS' "$SORTIE/audit-clavier.txt" \
    || die "L'audit clavier n'a pas rendu AUDIT_CLAVIER: PASS."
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
    echo "9 ecrans x 2 tailles = 18 PNG, 2 vues complementaires x 2 = 4 PNG,"
    echo "modale + 5 etats Parametres x 2 = 12 PNG, soit 34 PNG au total,"
    echo "dimensions verifiees par identify."
    echo "Les captures 1280x800 n'ont pas de reference : design/reference est en 1440x1024."
    echo
    printf '%-22s %-20s %s\n' "ECRAN" "STATUT" "FICHIERS"
    for ecran in "${ECRANS[@]}"; do
        printf '%-22s %-20s %s\n' "$ecran" "${STATUTS[$ecran]}" "$ecran-{1440x1024,1280x800}.png"
    done
    echo
    echo "Vues additionnelles : validation-paie et variance-paie (#62), puis"
    echo "parametres-modale et parametres-etat-{vide,aucun-resultat,chargement,erreur,permission}."
    echo "Les cinq etats et la modale sont produits sur la vraie page Parametres (#63)."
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
    echo "3. Ecrans et vues reels"
    echo "------------------------"
    echo "- Neuf ecrans reels, sans ecran provisoire : connexion, tableau de bord,"
    echo "  employes, dossier employe, elements de paie (#28), calcul et etat des"
    echo "  paies (#62), fiches de paie (#32), parametres (#35, #63)."
    echo "- Deux vues complementaires : recu de validation et variance (#62)."
    echo "- Parametres : modale Nouvelle version et cinq etats transverses captures"
    echo "  au-dessus de la vraie page (#63). Les etats vide, aucun resultat, chargement"
    echo "  et erreur sont forces sur la vraie page (ParametresEtatBridge, source de"
    echo "  test) ; l'etat permission utilise une session COMPTABLE."
    echo
    cat "$SORTIE/audit-contraste.txt"
    echo
    echo "5. Fichiers generes (non versionnes)"
    echo "-------------------------------------"
    echo "- 34 captures PNG"
    echo "- planche-contact-1440x1024.png et planche-contact-1280x800.png"
    echo "- 9 diffs PNG nommes diff-<ecran>.png"
    echo "- audit-contraste.txt, audit-clavier.txt, audit-focus-*.png"
    echo "- rapport-captures.txt (ce fichier), snapshot-app.log"
} > "$RAPPORT"

# Preuves d'audit : toutes doivent exister, et les captures de focus doivent etre
# exactement en 1280x800 comme annonce dans les documents.
verifier_fichier "$RAPPORT"
for image in audit-focus-connexion.png audit-focus-navigation.png audit-focus-nav-actif.png; do
    verifier_fichier "$SORTIE/$image"
    dimensions="$(identify -format '%wx%h' "$SORTIE/$image")"
    [[ "$dimensions" == "1280x800" ]] || die "$SORTIE/$image fait $dimensions au lieu de 1280x800."
done
for ecran in "${ECRANS[@]}"; do
    verifier_fichier "$SORTIE/diff-$ecran.png"
done

# Le fichier de classpath et la base ne sont pas des preuves de fidelite.
rm -f "$SORTIE/classpath.txt"
nettoyer_base

echo
printf 'Rapport : %s\n' "$RAPPORT"
printf 'GATE captures: PASS\n'
