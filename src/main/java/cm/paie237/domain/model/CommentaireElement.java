package cm.paie237.domain.model;

import org.jspecify.annotations.Nullable;

/**
 * Regles communes du commentaire libre d'un element de paie.
 *
 * <p>Le commentaire est facultatif : une valeur nulle, vide ou composee uniquement
 * d'espaces est normalisee a {@code null}. Les espaces de debut et de fin sont retires
 * et la longueur est bornee a {@value #LONGUEUR_MAX} caracteres.</p>
 */
public final class CommentaireElement {

    /** Longueur maximale du commentaire, en caracteres. */
    public static final int LONGUEUR_MAX = 500;

    /** Message affiche lorsqu'un commentaire depasse la longueur maximale. */
    public static final String MESSAGE_TROP_LONG =
            "Le commentaire ne peut pas depasser " + LONGUEUR_MAX + " caracteres.";

    private CommentaireElement() {}

    /**
     * Normalise un commentaire facultatif.
     *
     * @param commentaire commentaire saisi, eventuellement {@code null}
     * @return commentaire sans espaces de bord, ou {@code null} si vide
     * @throws IllegalArgumentException si le commentaire depasse la longueur maximale
     */
    public static @Nullable String normaliser(@Nullable String commentaire) {
        if (commentaire == null) {
            return null;
        }
        String nettoye = commentaire.strip();
        if (nettoye.isEmpty()) {
            return null;
        }
        if (nettoye.length() > LONGUEUR_MAX) {
            throw new IllegalArgumentException(MESSAGE_TROP_LONG);
        }
        return nettoye;
    }
}
