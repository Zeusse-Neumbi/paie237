package cm.paie237.domain.exception;

/**
 * Mot de passe refuse par la politique de securite.
 *
 * <p>Le message ne contient jamais le mot de passe fourni ni son hash.</p>
 */
public class MotDePasseInvalideException extends DonneesInvalidesException {

    private static final long serialVersionUID = 1L;

    public MotDePasseInvalideException(String message) {
        super(message);
    }
}
