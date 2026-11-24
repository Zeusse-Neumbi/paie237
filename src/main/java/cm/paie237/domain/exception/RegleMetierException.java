package cm.paie237.domain.exception;

/** Erreur de regle metier qui doit etre presentee a l'utilisateur. */
public class RegleMetierException extends RuntimeException {

    public RegleMetierException(String message) {
        super(message);
    }

    public RegleMetierException(String message, Throwable cause) {
        super(message, cause);
    }
}
