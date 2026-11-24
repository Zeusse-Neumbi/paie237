package cm.paie237.domain.calculation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CalculateurIRPPTest {

    private final CalculateurIRPP calculateur = new CalculateurIRPP();
    private final ReferentielPaie referentiel = ReferentielPaie.reference2026();

    @Test
    void t9_baseAnnuelleDeuxMillionsCinqCentMille() {
        CalculateurIRPP.ResultatIRPP resultat = calculateur.calculerSurBaseAnnuelle(
                new BigDecimal("2500000"), referentiel);

        assertThat(resultat.irppAnnuel()).isEqualByComparingTo("275000");
        assertThat(resultat.cacAnnuel()).isEqualByComparingTo("27500");
        assertThat(resultat.totalMensuel()).isEqualByComparingTo("25208");
    }

    @Test
    void exonereLeSalaireSousLeSeuilMensuel() {
        CalculateurIRPP.ResultatIRPP resultat = calculateur.calculer(
                new BigDecimal("50000"), new BigDecimal("50000"),
                new BigDecimal("2100"), referentiel);

        assertThat(resultat.totalMensuel()).isEqualByComparingTo("0");
        assertThat(resultat.lignes()).isEmpty();
    }

    @Test
    void appliqueLeBaremeProgressifSurLesTranchesHautes() {
        // 6 000 000 : 200 000 + 150 000 + 500 000 + 350 000 = 1 200 000
        assertThat(referentiel.calculerImpotAnnuel(new BigDecimal("6000000")))
                .isEqualByComparingTo("1200000");
    }
}
