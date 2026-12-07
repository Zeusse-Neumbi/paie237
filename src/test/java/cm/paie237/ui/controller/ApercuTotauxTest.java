package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.RubriqueDto;
import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.TypeRubrique;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Verifie que l'apercu suit le meme perimetre que les totaux du service. */
class ApercuTotauxTest {

    @Test
    void ignoreUneRubriqueInactiveEtSaCelluleVerrouillee() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(
                employe(), List.of(element("PRIME", "50000", false)), Set.of("HEURE_SUP", "ABSENCE", "AVANCE"));

        ApercuTotaux.Resultat resultat = ApercuTotaux.calculer(vide(), List.of(ligne));

        assertThat(resultat.primes()).isEqualByComparingTo("0");
        assertThat(resultat.nombreElements()).isZero();
    }

    @Test
    void appliqueUneSuppressionEnAttente() {
        ElementsController.LigneElement ligne =
                new ElementsController.LigneElement(employe(), List.of(element("PRIME", "50000")));
        ligne.cellule("PRIME").appliquer(null);

        ApercuTotaux.Resultat resultat = ApercuTotaux.calculer(totaux("50000"), List.of(ligne));

        assertThat(resultat.primes()).isEqualByComparingTo("0");
        assertThat(resultat.nombreElements()).isZero();
    }

    @Test
    void appliqueUneCreationEnAttente() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(employe(), List.of());
        ligne.cellule("PRIME").appliquer(new BigDecimal("25000"));

        ApercuTotaux.Resultat resultat = ApercuTotaux.calculer(vide(), List.of(ligne));

        assertThat(resultat.primes()).isEqualByComparingTo("25000");
        assertThat(resultat.nombreElements()).isEqualTo(1);
    }

    private static TotauxElementsDto vide() {
        return new TotauxElementsDto(0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static TotauxElementsDto totaux(String primes) {
        return new TotauxElementsDto(1, 1, new BigDecimal(primes), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    private static EmployeDto employe() {
        return new EmployeDto(
                1L,
                "MAT-001",
                "NGONO",
                "Alice",
                null,
                null,
                null,
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false,
                null);
    }

    private static ElementPaieDto element(String code, String montant) {
        return element(code, montant, true);
    }

    private static ElementPaieDto element(String code, String montant, boolean actif) {
        RubriqueDto rubrique = new RubriqueDto(1L, code, code, TypeRubrique.GAIN, true, true, true, true, 20, actif);
        return new ElementPaieDto(
                1L, 1L, 10L, rubrique, 1, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal(montant));
    }
}
