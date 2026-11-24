package cm.paie237.domain.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Point unique d'arrondi monetaire.
 *
 * <p>Les calculs intermediaires conservent quatre decimales ; les montants presentes
 * sont arrondis au franc avec {@link RoundingMode#HALF_UP}. Aucun calculateur ne doit
 * arrondir directement avec {@code double} ou {@code float}.</p>
 */
public final class ArrondiMonetaire {

    public static final int ECHELLE_CALCUL = 4;
    private static final BigDecimal MILLE = new BigDecimal("1000");

    private ArrondiMonetaire() {
    }

    /** Arrondit un montant au franc. */
    public static BigDecimal arrondir(BigDecimal montant) {
        return montant.setScale(0, RoundingMode.HALF_UP);
    }

    /** Conserve quatre decimales pour un resultat intermediaire. */
    public static BigDecimal calcul(BigDecimal montant) {
        return montant.setScale(ECHELLE_CALCUL, RoundingMode.HALF_UP);
    }

    /** Applique un taux a une base, avec l'echelle intermediaire. */
    public static BigDecimal appliquerTaux(BigDecimal base, BigDecimal taux) {
        return calcul(base.multiply(taux));
    }

    /** Arrondit au millier inferieur, conformement a l'assiette du CFC et de l'IRPP. */
    public static BigDecimal auMillierInferieur(BigDecimal montant) {
        if (montant.signum() < 0) {
            throw new IllegalArgumentException("Le montant a arrondir ne peut pas etre negatif.");
        }
        return montant.divide(MILLE, 0, RoundingMode.FLOOR).multiply(MILLE);
    }
}
