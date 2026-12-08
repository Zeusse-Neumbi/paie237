package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.StatutPeriode;
import org.junit.jupiter.api.Test;

/** Tests des calculs d'affichage du controleur Calcul, sans toolkit JavaFX. */
class CalculControllerTest {

    @Test
    void deuxColonnesKpiALaPlaceDeQuatreEn1280() {
        assertThat(CalculController.colonnesKpi(980)).isEqualTo(2);
        assertThat(CalculController.colonnesKpi(1140)).isEqualTo(4);
        assertThat(CalculController.colonnesKpi(0)).isEqualTo(2);
    }

    @Test
    void lEtapeCalculEstActivePendantLeCalcul() {
        assertThat(CalculController.etapeStepper(StatutPeriode.BROUILLON, true)).isEqualTo(1);
        assertThat(CalculController.etapeStepper(StatutPeriode.BROUILLON, false))
                .isZero();
        assertThat(CalculController.etapeStepper(StatutPeriode.CALCULEE, false)).isEqualTo(2);
    }
}
