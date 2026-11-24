package cm.paie237.domain.exception;

/** Operation refusee au profil connecte. */
public class AccesRefuseException extends RegleMetierException {

    public AccesRefuseException(String message) {
        super(message);
    }
}
