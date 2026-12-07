package cm.paie237.domain.exception;

/**
 * Canal de mise a jour injoignable ou manifeste invalide.
 *
 * <p>Cette erreur est attendue en mode hors ligne : l'application doit rester utilisable
 * et afficher un message neutre, sans tenter d'installation automatique.</p>
 */
public class MiseAJourIndisponibleException extends RegleMetierException {

    private static final long serialVersionUID = 1L;

    public MiseAJourIndisponibleException(String message) {
        super(message);
    }

    public MiseAJourIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
