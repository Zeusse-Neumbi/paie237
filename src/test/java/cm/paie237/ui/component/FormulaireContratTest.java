package cm.paie237.ui.component;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FormulaireContratTest {

    @Test
    void rattacheLesMessagesMetierAuChampConcerne() {
        assertThat(FormulaireContrat.champPourMessage("Un contrat CDD doit avoir une date de fin."))
                .isEqualTo(FormulaireContrat.ChampContrat.DATE_FIN);
        assertThat(FormulaireContrat.champPourMessage("La date de fin ne peut pas précéder la date de début."))
                .isEqualTo(FormulaireContrat.ChampContrat.DATE_FIN);
        assertThat(FormulaireContrat.champPourMessage("La date de début ne peut pas être postérieure à aujourd'hui."))
                .isEqualTo(FormulaireContrat.ChampContrat.DATE_DEBUT);
        assertThat(FormulaireContrat.champPourMessage("Le nouveau contrat doit commencer après le 01/09/2026."))
                .isEqualTo(FormulaireContrat.ChampContrat.DATE_DEBUT);
        assertThat(FormulaireContrat.champPourMessage("Le contrat chevauche le contrat du 01/01/2024."))
                .isEqualTo(FormulaireContrat.ChampContrat.DATE_DEBUT);
        assertThat(FormulaireContrat.champPourMessage("Le salaire de base doit être strictement positif."))
                .isEqualTo(FormulaireContrat.ChampContrat.SALAIRE);
        assertThat(FormulaireContrat.champPourMessage("Le type de contrat est obligatoire."))
                .isEqualTo(FormulaireContrat.ChampContrat.TYPE);
        assertThat(FormulaireContrat.champPourMessage("Une erreur inattendue est survenue."))
                .isNull();
    }
}
