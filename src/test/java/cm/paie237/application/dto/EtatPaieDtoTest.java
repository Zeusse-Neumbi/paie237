package cm.paie237.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.StatutBulletin;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verifie la semantique canonique des totaux de retenues. */
class EtatPaieDtoTest {

    @Test
    void leTotalDesRetenuesNeComptePasLaCfcDeuxFois() {
        BulletinDto bulletin = new BulletinDto(
                null,
                1L,
                2L,
                "PAIE-202611-MAT-0001",
                "MAT-0001",
                "NDZANA Alain",
                "novembre 2026",
                new BigDecimal("300000"),
                new BigDecimal("15600"),
                new BigDecimal("3000"),
                new BigDecimal("15573"),
                new BigDecimal("1558"),
                BigDecimal.ZERO,
                new BigDecimal("267269"),
                new BigDecimal("46350"),
                new BigDecimal("346350"),
                StatutBulletin.CALCULE,
                List.of());

        EtatPaieDto etat = EtatPaieDto.depuis(List.of(bulletin));

        assertThat(bulletin.totalRetenues()).isEqualByComparingTo("32731");
        assertThat(etat.totalRetenues()).isEqualByComparingTo("32731");
        assertThat(etat.totalRetenues())
                .isEqualByComparingTo(etat.totalBrut().subtract(etat.totalNet()).subtract(BigDecimal.ZERO));
        assertThat(etat.nombreBulletins()).isEqualTo(1);
    }
}
