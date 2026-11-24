package cm.paie237.domain.exception;

/** Echec de connexion. Le message reste volontairement generique. */
public class AuthentificationException extends RuntimeException {

    public AuthentificationException(String message) {
        super(message);
    }
}
