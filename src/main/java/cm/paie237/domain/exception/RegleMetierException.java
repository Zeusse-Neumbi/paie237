package cm.paie237.domain.exception;

/** Erreur de regle metier qui doit etre presentee a l'utilisateur. */
public class RegleMetierException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RegleMetierException(String message) {
        super(message);
    }

    public RegleMetierException(String message, Throwable cause) {
        super(message, cause);
    }
}
