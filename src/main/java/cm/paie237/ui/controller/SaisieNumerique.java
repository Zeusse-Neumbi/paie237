package cm.paie237.ui.controller;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Analyse d'une saisie numerique de la grille des elements.
 *
 * <p>Le format est strict pour ne jamais transformer silencieusement une saisie
 * ambigue : un montant FCFA accepte des chiffres et, facultativement, des espaces de
 * milliers ; une quantite de jours accepte en plus une virgule decimale suivie d'un
 * ou deux chiffres. Tout autre texte est invalide et bloque l'enregistrement. Une
 * saisie vide est une suppression explicite.</p>
 */
final class SaisieNumerique {

    /** Etat d'une saisie analysee. */
    enum Etat {
        /** Champ vide : suppression explicite de la ligne. */
        VIDE,
        /** Valeur valide. */
        VALIDE,
        /** Format refuse : la valeur precedente est conservee et l'enregistrement est bloque. */
        INVALIDE
    }

    /** Resultat d'analyse. */
    record Resultat(Etat etat, @Nullable BigDecimal valeur) {

        Resultat {
            Objects.requireNonNull(etat, "etat");
            if (etat == Etat.VALIDE && valeur == null) {
                throw new IllegalArgumentException("Une saisie valide doit porter une valeur.");
            }
        }
    }

    private static final String GROUPES = "[0-9]{1,3}(?:[ \\u00A0\\u202F][0-9]{3})+";
    private static final Pattern MONTANT = Pattern.compile("(?:[0-9]+|" + GROUPES + ")");
    private static final Pattern QUANTITE = Pattern.compile("(?:[0-9]+|" + GROUPES + ")(?:,[0-9]{1,2})?");

    private SaisieNumerique() {}

    /**
     * Analyse une saisie.
     *
     * @param texte texte brut du champ, ou {@code null}
     * @param quantite {@code true} pour une quantite de jours, {@code false} pour un
     *     montant FCFA
     * @return vide, valide ou invalide, avec la valeur convertie si valide
     */
    static Resultat analyser(@Nullable String texte, boolean quantite) {
        if (texte == null || texte.isBlank()) {
            return new Resultat(Etat.VIDE, null);
        }
        String valeur = texte.strip();
        Pattern format = quantite ? QUANTITE : MONTANT;
        if (!format.matcher(valeur).matches()) {
            return new Resultat(Etat.INVALIDE, null);
        }
        String nettoye = valeur.replace(" ", "")
                .replace("\u00A0", "")
                .replace("\u202F", "")
                .replace(',', '.');
        return new Resultat(Etat.VALIDE, new BigDecimal(nettoye));
    }

    /**
     * Message d'aide affiche lorsqu'une saisie est invalide.
     *
     * @param quantite {@code true} pour une quantite de jours
     * @return message en langage clair
     */
    static String messageFormat(boolean quantite) {
        return quantite
                ? "Nombre de jours invalide. Utilisez des chiffres et, au plus, une virgule " + "décimale (ex. 2,5)."
                : "Montant FCFA invalide. Utilisez des chiffres et des espaces de milliers "
                        + "(ex. 50 000), sans virgule ni point.";
    }
}
