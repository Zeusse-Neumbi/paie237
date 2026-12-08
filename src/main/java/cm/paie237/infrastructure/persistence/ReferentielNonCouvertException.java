package cm.paie237.infrastructure.persistence;

/**
 * Aucune version du referentiel ne couvre la date demandee.
 *
 * <p>Cette erreur est volontairement distincte de {@link DataAccessException} : le
 * chargement ne doit pas masquer un trou de version par le referentiel de repli 2026.
 * Une base sans aucun parametre conserve le repli historique pour l'amorcage et les
 * tests.</p>
 */
public class ReferentielNonCouvertException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReferentielNonCouvertException(String message) {
        super(message);
    }
}
