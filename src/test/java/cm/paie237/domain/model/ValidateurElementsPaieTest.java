package cm.paie237.domain.model;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.RegleMetierException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Verrouille les regles de saisie d'un lot d'elements de paie. */
class ValidateurElementsPaieTest {

    private static final long EMPLOYE_ID = 1L;
    private static final long PERIODE_ID = 2L;

    @Test
    void refuseUneRubriqueNonMultipleSaisieDeuxFois() {
        Rubrique absence = rubrique(1L, "ABSENCE", false);
        ElementPaie premiere = element(absence, 1, new BigDecimal("10000"));
        ElementPaie seconde = element(absence, 2, new BigDecimal("20000"));

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(List.of(premiere, seconde), EMPLOYE_ID, PERIODE_ID))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("ABSENCE")
                .hasMessageContaining("non multiple");
    }

    @Test
    void refuseUnDoublonNonMultipleMemeAvecDeuxInstancesDeRubrique() {
        Rubrique premiereRubrique = rubrique(1L, "ABSENCE", false);
        Rubrique secondeRubrique = rubrique(9L, "absence", false);

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(
                        List.of(
                                element(premiereRubrique, 1, BigDecimal.ONE),
                                element(secondeRubrique, 2, BigDecimal.ONE)),
                        EMPLOYE_ID,
                        PERIODE_ID))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("ABSENCE")
                .hasMessageContaining("non multiple");
    }

    @Test
    void accepteUneRubriqueMultipleSaisiePlusieursFois() {
        Rubrique prime = rubrique(2L, "PRIME", true);

        assertThatCode(() -> ValidateurElementsPaie.valider(
                        List.of(element(prime, 1, new BigDecimal("10000")), element(prime, 2, new BigDecimal("20000"))),
                        EMPLOYE_ID,
                        PERIODE_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void accepteDesRubriquesNonMultiplesDistinctes() {
        Rubrique absence = rubrique(1L, "ABSENCE", false);
        Rubrique avance = rubrique(2L, "AVANCE", false);

        assertThatCode(() -> ValidateurElementsPaie.valider(
                        List.of(element(absence, 1, BigDecimal.ONE), element(avance, 1, BigDecimal.ONE)),
                        EMPLOYE_ID,
                        PERIODE_ID))
                .doesNotThrowAnyException();
    }

    @Test
    void refuseUnElementDUnAutreEmploye() {
        Rubrique prime = rubrique(2L, "PRIME", true);
        ElementPaie element =
                new ElementPaie(null, 9L, PERIODE_ID, prime, 1, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(List.of(element), EMPLOYE_ID, PERIODE_ID))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PRIME")
                .hasMessageContaining("employe");
    }

    @Test
    void refuseUnElementDUneAutrePeriode() {
        Rubrique prime = rubrique(2L, "PRIME", true);
        ElementPaie element =
                new ElementPaie(null, EMPLOYE_ID, 9L, prime, 1, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(List.of(element), EMPLOYE_ID, PERIODE_ID))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("PRIME")
                .hasMessageContaining("periode");
    }

    @Test
    void refuseUnMelangeDEmployesQuandLaReferenceEstAbsente() {
        Rubrique prime = rubrique(2L, "PRIME", true);
        ElementPaie premier = new ElementPaie(
                null, EMPLOYE_ID, PERIODE_ID, prime, 1, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);
        ElementPaie second =
                new ElementPaie(null, 9L, PERIODE_ID, prime, 2, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(List.of(premier, second), null, null))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("employe");
    }

    @Test
    void refuseUnMelangeDePeriodesQuandLaReferenceEstAbsente() {
        Rubrique prime = rubrique(2L, "PRIME", true);
        ElementPaie premier = new ElementPaie(
                null, EMPLOYE_ID, PERIODE_ID, prime, 1, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);
        ElementPaie second =
                new ElementPaie(null, EMPLOYE_ID, 9L, prime, 2, BigDecimal.ZERO, BigDecimal.ONE, null, BigDecimal.ONE);

        assertThatThrownBy(() -> ValidateurElementsPaie.valider(List.of(premier, second), null, null))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("periode");
    }

    @Test
    @SuppressWarnings("NullAway")
    void refuseUneListeOuUnElementNull() {
        assertThatThrownBy(() -> ValidateurElementsPaie.valider(null, EMPLOYE_ID, PERIODE_ID))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ValidateurElementsPaie.valider(
                        java.util.Arrays.asList(element(rubrique(2L, "PRIME", true), 1, BigDecimal.ONE), null),
                        EMPLOYE_ID,
                        PERIODE_ID))
                .isInstanceOf(NullPointerException.class);
    }

    private static Rubrique rubrique(long id, String code, boolean multiple) {
        return new Rubrique(id, code, code, TypeRubrique.GAIN, true, true, true, multiple, 10, true);
    }

    private static ElementPaie element(Rubrique rubrique, int ligneNo, BigDecimal montant) {
        return new ElementPaie(
                null, EMPLOYE_ID, PERIODE_ID, rubrique, ligneNo, BigDecimal.ZERO, BigDecimal.ONE, null, montant);
    }
}
