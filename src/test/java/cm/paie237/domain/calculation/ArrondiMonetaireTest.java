package cm.paie237.domain.calculation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArrondiMonetaireTest {

    @Test
    void arronditAuFrancAvecHalfUp() {
        assertThat(ArrondiMonetaire.arrondir(new BigDecimal("123.49")))
                .isEqualByComparingTo("123");
        assertThat(ArrondiMonetaire.arrondir(new BigDecimal("123.50")))
                .isEqualByComparingTo("124");
        assertThat(ArrondiMonetaire.arrondir(new BigDecimal("267268.5")))
                .isEqualByComparingTo("267269");
    }

    @Test
    void appliqueUnTauxAvecQuatreDecimales() {
        assertThat(ArrondiMonetaire.appliquerTaux(new BigDecimal("300000"),
                new BigDecimal("0.042"))).isEqualByComparingTo("12600.0000");
    }

    @Test
    void arronditAuMillierInferieur() {
        assertThat(ArrondiMonetaire.auMillierInferieur(new BigDecimal("1999999")))
                .isEqualByComparingTo("1999000");
        assertThat(ArrondiMonetaire.auMillierInferieur(new BigDecimal("2000000")))
                .isEqualByComparingTo("2000000");
    }

    @Test
    void refuseUnMontantNegatifAuMillierInferieur() {
        assertThatThrownBy(() -> ArrondiMonetaire.auMillierInferieur(new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
