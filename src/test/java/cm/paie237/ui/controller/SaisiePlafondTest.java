package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Test de la saisie du plafond : valeurs invalides, valides et vides. */
class SaisiePlafondTest {

    @Test
    void refuseUneSaisieAmbigueMemeOptionnelle() {
        SaisiePlafond.Resultat virgule = SaisiePlafond.analyser("12,5", false);
        SaisiePlafond.Resultat negatif = SaisiePlafond.analyser("-5", false);

        assertThat(virgule.estEnErreur()).isTrue();
        assertThat(virgule.valeur()).isNull();
        assertThat(virgule.erreur()).contains("Montant FCFA invalide");
        assertThat(negatif.estEnErreur()).isTrue();
        assertThat(negatif.valeur()).isNull();
    }

    @Test
    void accepteUnMontantEntierAvecEspacesDeMilliers() {
        SaisiePlafond.Resultat resultat = SaisiePlafond.analyser("750 000", false);

        assertThat(resultat.estValide()).isTrue();
        assertThat(resultat.valeur()).isEqualByComparingTo(new BigDecimal("750000"));
    }

    @Test
    void distingueUnChampVideOptionnelDUnChampObligatoire() {
        SaisiePlafond.Resultat optionnel = SaisiePlafond.analyser("  ", false);
        SaisiePlafond.Resultat obligatoire = SaisiePlafond.analyser(null, true);

        assertThat(optionnel.estValide()).isTrue();
        assertThat(optionnel.valeur()).isNull();
        assertThat(obligatoire.estEnErreur()).isTrue();
        assertThat(obligatoire.erreur()).contains("obligatoire");
    }
}
