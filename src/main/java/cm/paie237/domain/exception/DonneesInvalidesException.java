package cm.paie237.domain.exception;

/** Donnees saisies invalides, refusees avant tout enregistrement. */
public class DonneesInvalidesException extends RegleMetierException {

    private static final long serialVersionUID = 1L;

    public DonneesInvalidesException(String message) {
        super(message);
    }
}
