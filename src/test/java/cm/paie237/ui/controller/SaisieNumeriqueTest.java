package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Verifie le format strict des saisies de la grille des elements. */
class SaisieNumeriqueTest {

    @Test
    void analyseUnMontantValideAvecOuSansEspacesDeMilliers() {
        SaisieNumerique.Resultat resultat = SaisieNumerique.analyser("50 000", false);
        assertThat(resultat.etat()).isEqualTo(SaisieNumerique.Etat.VALIDE);
        assertThat(resultat.valeur()).isEqualByComparingTo("50000");
        assertThat(SaisieNumerique.analyser("50\u00A0000", false).valeur()).isEqualByComparingTo("50000");
        assertThat(SaisieNumerique.analyser("50000", false).valeur()).isEqualByComparingTo("50000");
        assertThat(SaisieNumerique.analyser("0", false).valeur()).isEqualByComparingTo("0");
    }

    @Test
    void uneSaisieVideEstUneSuppressionExplicite() {
        assertThat(SaisieNumerique.analyser("", false).etat()).isEqualTo(SaisieNumerique.Etat.VIDE);
        assertThat(SaisieNumerique.analyser("   ", true).etat()).isEqualTo(SaisieNumerique.Etat.VIDE);
        assertThat(SaisieNumerique.analyser(null, false).etat()).isEqualTo(SaisieNumerique.Etat.VIDE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.2.3", "12,34,56", "50.000", "50,000", "-50", "5 00", "50 000,00"})
    void refuseUnMontantAmbigu(String texte) {
        SaisieNumerique.Resultat resultat = SaisieNumerique.analyser(texte, false);
        assertThat(resultat.etat()).isEqualTo(SaisieNumerique.Etat.INVALIDE);
        assertThat(resultat.valeur()).isNull();
    }

    @Test
    void analyseUneQuantiteDeJoursAvecUneVirguleDecimale() {
        assertThat(SaisieNumerique.analyser("2", true).valeur()).isEqualByComparingTo("2");
        assertThat(SaisieNumerique.analyser("2,5", true).valeur()).isEqualByComparingTo("2.5");
        assertThat(SaisieNumerique.analyser("1 234,25", true).valeur()).isEqualByComparingTo("1234.25");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2.5", "2,555", "1,2,3", "-1", "1 2"})
    void refuseUneQuantiteAmbigue(String texte) {
        assertThat(SaisieNumerique.analyser(texte, true).etat()).isEqualTo(SaisieNumerique.Etat.INVALIDE);
    }
}
