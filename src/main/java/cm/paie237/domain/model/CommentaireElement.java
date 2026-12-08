package cm.paie237.domain.model;

import org.jspecify.annotations.Nullable;

/**
 * Regles communes du commentaire libre d'un element de paie.
 *
 * <p>Le commentaire est facultatif : une valeur nulle, vide ou composee uniquement
 * d'espaces est normalisee a {@code null}. Les espaces de debut et de fin sont retires
 * et la longueur est bornee a {@value #LONGUEUR_MAX} caracteres a l'ecriture.</p>
 *
 * <p>La lecture reste tolerante : une valeur historique plus longue que la limite est
 * conservee telle quelle pour ne pas la perdre, puis signalee par l'interface. Seule
 * une nouvelle saisie ou une modification explicite passe par {@link #normaliser}.</p>
 */
public final class CommentaireElement {

    /** Longueur maximale du commentaire, en caracteres. */
    public static final int LONGUEUR_MAX = 500;

    /** Message affiche lorsqu'un commentaire depasse la longueur maximale. */
    public static final String MESSAGE_TROP_LONG =
            "Le commentaire ne peut pas depasser " + LONGUEUR_MAX + " caracteres.";

    /** Message affiche lorsqu'un commentaire historique depasse la longueur maximale. */
    public static final String MESSAGE_HISTORIQUE_TROP_LONG =
            "Commentaire historique de %d caracteres, au-dela de la limite de " + LONGUEUR_MAX
                    + ". Raccourcissez-le pour l'enregistrer.";

    private CommentaireElement() {}

    /**
     * Normalise un commentaire pour une ecriture.
     *
     * @param commentaire commentaire saisi, eventuellement {@code null}
     * @return commentaire sans espaces de bord, ou {@code null} si vide
     * @throws IllegalArgumentException si le commentaire depasse la longueur maximale
     */
    public static @Nullable String normaliser(@Nullable String commentaire) {
        String nettoye = nettoyer(commentaire);
        if (nettoye == null) {
            return null;
        }
        if (nettoye.length() > LONGUEUR_MAX) {
            throw new IllegalArgumentException(MESSAGE_TROP_LONG);
        }
        return nettoye;
    }

    /**
     * Normalise un commentaire lu depuis la base sans appliquer la limite d'ecriture.
     *
     * <p>Une valeur historique trop longue reste intacte : l'interface la signale et
     * refuse son enregistrement tant qu'elle n'a pas ete raccourcie.</p>
     *
     * @param commentaire commentaire stocke, eventuellement {@code null}
     * @return commentaire sans espaces de bord, ou {@code null} si vide
     */
    public static @Nullable String normaliserLecture(@Nullable String commentaire) {
        return nettoyer(commentaire);
    }

    /**
     * Longueur normalisee d'un commentaire : espaces de bord exclus.
     *
     * @param commentaire commentaire, eventuellement {@code null}
     * @return longueur apres nettoyage, zero si vide
     */
    public static int longueur(@Nullable String commentaire) {
        String nettoye = nettoyer(commentaire);
        return nettoye == null ? 0 : nettoye.length();
    }

    /**
     * Indique si un commentaire depasse la limite d'ecriture.
     *
     * @param commentaire commentaire, eventuellement {@code null}
     * @return {@code true} si sa longueur normalisee depasse {@value #LONGUEUR_MAX}
     */
    public static boolean estTropLong(@Nullable String commentaire) {
        return longueur(commentaire) > LONGUEUR_MAX;
    }

    /** Message explicite pour un commentaire historique trop long. */
    public static String messageHistoriqueTropLong(@Nullable String commentaire) {
        return MESSAGE_HISTORIQUE_TROP_LONG.formatted(longueur(commentaire));
    }

    private static @Nullable String nettoyer(@Nullable String commentaire) {
        if (commentaire == null) {
            return null;
        }
        String nettoye = commentaire.strip();
        return nettoye.isEmpty() ? null : nettoye;
    }
}
