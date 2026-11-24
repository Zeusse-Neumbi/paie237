package cm.paie237.domain.exception;

/** Donnees saisies invalides, refusees avant tout enregistrement. */
public class DonneesInvalidesException extends RegleMetierException {

    public DonneesInvalidesException(String message) {
        super(message);
    }
}
