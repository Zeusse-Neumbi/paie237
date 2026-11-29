package cm.paie237.domain.exception;

/** Operation refusee au profil connecte. */
public class AccesRefuseException extends RegleMetierException {

    private static final long serialVersionUID = 1L;

    public AccesRefuseException(String message) {
        super(message);
    }
}
