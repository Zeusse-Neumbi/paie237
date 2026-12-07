package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.EtatPaieDto;
import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.domain.model.StatutPeriode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests du presentateur KPI, sans toolkit JavaFX. */
class CalculKpisTest {

    @Test
    void deuxRendusALaMemeLargeurRemplacentLesValeursDesCartes() {
        CalculKpis.Presenter presentateur = new CalculKpis.Presenter();
        presentateur.setValeurs(CalculKpis.valeurs(vue("1000000", "800000")));
        assertThat(presentateur.doitRendre(980)).isTrue();
        List<List<CalculKpis.Valeur>> premier = presentateur.rendre(980);
        String ancienneValeur = premier.getFirst().getFirst().valeur();
        assertThat(premier).hasSize(2);
        assertThat(ancienneValeur).isEqualTo(CalculKpis.formater(new BigDecimal("1000000")));
        assertThat(presentateur.doitRendre(980)).isFalse();

        presentateur.setValeurs(CalculKpis.valeurs(vue("2000000", "1500000")));
        assertThat(presentateur.doitRendre(980)).isTrue();
        List<List<CalculKpis.Valeur>> second = presentateur.rendre(980);
        String nouvelleValeur = second.getFirst().getFirst().valeur();
        assertThat(nouvelleValeur).isEqualTo(CalculKpis.formater(new BigDecimal("2000000")));
        assertThat(nouvelleValeur).isNotEqualTo(ancienneValeur);
        assertThat(second).hasSize(2);
    }

    private static EtatPaieVueDto vue(String brut, String net) {
        PeriodePaieDto periode = new PeriodePaieDto(
                1L,
                2026,
                11,
                "novembre 2026",
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                StatutPeriode.CALCULEE);
        EtatPaieDto totaux = new EtatPaieDto(
                1, new BigDecimal(brut), new BigDecimal("300000"), new BigDecimal(net), new BigDecimal("1200000"));
        return new EtatPaieVueDto(periode, null, List.of(), List.of(), totaux, 0);
    }
}
