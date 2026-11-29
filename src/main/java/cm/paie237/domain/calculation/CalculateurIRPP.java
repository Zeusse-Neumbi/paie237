package cm.paie237.domain.calculation;

import cm.paie237.domain.model.SensLigne;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Etape 3 du moteur : impot sur le revenu des personnes physiques et centimes
 * additionnels communaux.
 *
 * <p>La base est annualisee, diminuee de l'abattement de 30 % pour frais professionnels,
 * de la cotisation pension CNPS annuelle et de l'abattement annuel de 500 000 FCFA. Le
 * bareme est progressif. L'impot annuel et les CAC sont ensuite ramenes au mois ; l'ecart
 * d'arrondi est impute aux CAC pour que le total corresponde a l'arrondi unique prevu par
 * le rapport.</p>
 */
public final class CalculateurIRPP {

    private static final BigDecimal DOUZE = new BigDecimal("12");

    public ResultatIRPP calculer(
            BigDecimal brutImposableMensuel,
            BigDecimal brutMensuel,
            BigDecimal cnpsSalarieMensuel,
            ReferentielPaie referentiel) {
        if (brutMensuel.compareTo(referentiel.seuilExonerationIrppMensuel()) < 0) {
            return ResultatIRPP.zero();
        }

        BigDecimal assietteAnnuelle = brutImposableMensuel
                .max(BigDecimal.ZERO)
                .multiply(DOUZE)
                .multiply(BigDecimal.ONE.subtract(referentiel.abattementFraisProfessionnels()))
                .subtract(cnpsSalarieMensuel.max(BigDecimal.ZERO).multiply(DOUZE))
                .subtract(referentiel.abattementAnnuelIrpp())
                .max(BigDecimal.ZERO);

        return calculerSurBaseAnnuelle(assietteAnnuelle, referentiel);
    }

    /** Calcule l'IRPP et les CAC a partir d'une base annuelle deja connue. */
    public ResultatIRPP calculerSurBaseAnnuelle(BigDecimal baseAnnuelle, ReferentielPaie referentiel) {
        // L'exemple de reference T7 (1 868 800 -> 186 880) et la grille de tests
        // imposent la base exacte, sans arrondi prealable au millier.
        BigDecimal base = baseAnnuelle.max(BigDecimal.ZERO);
        BigDecimal irppAnnuel = ArrondiMonetaire.arrondir(referentiel.calculerImpotAnnuel(base));
        BigDecimal cacAnnuel =
                ArrondiMonetaire.arrondir(ArrondiMonetaire.appliquerTaux(irppAnnuel, referentiel.tauxCac()));

        BigDecimal totalMensuel = ArrondiMonetaire.arrondir(
                irppAnnuel.add(cacAnnuel).divide(DOUZE, ArrondiMonetaire.ECHELLE_CALCUL, RoundingMode.HALF_UP));
        BigDecimal irppMensuel = ArrondiMonetaire.arrondir(
                irppAnnuel.divide(DOUZE, ArrondiMonetaire.ECHELLE_CALCUL, RoundingMode.HALF_UP));
        BigDecimal cacMensuel = totalMensuel.subtract(irppMensuel);

        List<LigneCalculee> lignes = totalMensuel.signum() == 0
                ? List.of()
                : List.of(
                        new LigneCalculee(
                                "IRPP", "Impot sur le revenu", SensLigne.RETENUE, base, null, irppMensuel, 90),
                        new LigneCalculee(
                                "CAC",
                                "Centimes additionnels communaux",
                                SensLigne.RETENUE,
                                irppMensuel,
                                referentiel.tauxCac(),
                                cacMensuel,
                                95));

        return new ResultatIRPP(base, irppAnnuel, cacAnnuel, irppMensuel, cacMensuel, totalMensuel, lignes);
    }

    public record ResultatIRPP(
            BigDecimal baseAnnuelle,
            BigDecimal irppAnnuel,
            BigDecimal cacAnnuel,
            BigDecimal irppMensuel,
            BigDecimal cacMensuel,
            BigDecimal totalMensuel,
            List<LigneCalculee> lignes) {

        public ResultatIRPP {
            lignes = List.copyOf(lignes);
        }

        public static ResultatIRPP zero() {
            return new ResultatIRPP(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    List.of());
        }
    }
}
