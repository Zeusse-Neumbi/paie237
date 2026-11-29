package cm.paie237.infrastructure.persistence;

/** Erreur d'acces aux donnees, non destinee a etre affichee telle quelle a l'utilisateur. */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
