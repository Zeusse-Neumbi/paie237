package cm.paie237.ui.controller;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.RubriqueDto;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.TypeRubrique;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Verifie le compteur de la grille, y compris les lignes hors colonnes editables. */
class ElementsControllerTest {

    @Test
    void compteUneLigneHorsGrilleEtUneModificationEnAttente() {
        ElementsController.LigneElement ligne =
                new ElementsController.LigneElement(employe(), List.of(element("INDEMNITE", "20000")));

        assertThat(ligne.aUneSaisie()).isTrue();
        assertThat(ligne.nombreElements()).isEqualTo(1);

        ligne.cellule("PRIME").appliquer(new BigDecimal("50000"));

        assertThat(ligne.aUneSaisie()).isTrue();
        assertThat(ligne.nombreElements()).isEqualTo(2);
    }

    @Test
    void compteUneSuppressionEnAttenteSansPerdreLaLigneHorsGrille() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(
                employe(), List.of(element("PRIME", "50000"), element("INDEMNITE", "20000")));

        ligne.cellule("PRIME").appliquer(null);

        assertThat(ligne.aUneSaisie()).isTrue();
        assertThat(ligne.nombreElements()).isEqualTo(1);
    }

    @Test
    void afficheUneQuantiteDeJoursAvecUneVirgule() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(employe(), List.of());

        ligne.cellule("ABSENCE").appliquer(new BigDecimal("2.5"));

        assertThat(ligne.cellule("ABSENCE").texte()).isEqualTo("2,5");
        assertThat(ligne.nombreElements()).isEqualTo(1);
    }

    @Test
    void uneSaisieInvalideConserveLaValeurPrecedenteEtBloqueLEnregistrement() {
        ElementsController.LigneElement ligne =
                new ElementsController.LigneElement(employe(), List.of(element("PRIME", "50000")));

        ElementsController.CelluleSaisie cellule = ligne.cellule("PRIME");
        cellule.marquerInvalide("1.2.3");

        assertThat(cellule.valeur()).isEqualByComparingTo("50000");
        assertThat(cellule.texte()).isEqualTo("1.2.3");
        assertThat(cellule.invalide()).isTrue();
        assertThat(ligne.estModifie()).isFalse();
        assertThat(ligne.aDesErreurs()).isTrue();
    }

    @Test
    void uneSuppressionSeuleNaffichePasLaLigneDansAvecElements() {
        ElementsController.LigneElement ligne =
                new ElementsController.LigneElement(employe(), List.of(element("PRIME", "50000")));

        ligne.cellule("PRIME").appliquer(null);

        assertThat(ligne.aUneSaisie()).isFalse();
        assertThat(ligne.nombreElements()).isZero();
        assertThat(ligne.detailsDisponibles()).isFalse();
        assertThat(ligne.lignesDetail()).isEmpty();
    }

    @Test
    void uneCreationEnAttenteApparaitDansLesDetails() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(employe(), List.of());

        ligne.cellule("PRIME").appliquer(new BigDecimal("50000"));

        assertThat(ligne.nombreElements()).isEqualTo(1);
        assertThat(ligne.detailsDisponibles()).isTrue();
        assertThat(ligne.lignesDetail()).singleElement().satisfies(detail -> {
            assertThat(detail.code()).isEqualTo("PRIME");
            assertThat(detail.enAttente()).isTrue();
            assertThat(detail.elementId()).isNull();
            assertThat(detail.montant()).isEqualByComparingTo("50000");
        });
    }

    @Test
    void uneModificationEnAttenteRemplaceLaLignePersisteeDansLesDetails() {
        ElementsController.LigneElement ligne =
                new ElementsController.LigneElement(employe(), List.of(element("PRIME", "50000")));

        ligne.cellule("PRIME").appliquer(new BigDecimal("60000"));

        assertThat(ligne.lignesDetail()).singleElement().satisfies(detail -> {
            assertThat(detail.code()).isEqualTo("PRIME");
            assertThat(detail.enAttente()).isTrue();
            assertThat(detail.elementId()).isEqualTo(1L);
            assertThat(detail.montant()).isEqualByComparingTo("60000");
        });
    }

    @Test
    void uneSuppressionEnAttenteEstExclueDesDetails() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(
                employe(), List.of(element("PRIME", "50000"), element("INDEMNITE", "20000")));

        ligne.cellule("PRIME").appliquer(null);

        assertThat(ligne.lignesDetail()).singleElement().satisfies(detail -> {
            assertThat(detail.code()).isEqualTo("INDEMNITE");
            assertThat(detail.enAttente()).isFalse();
        });
    }

    @Test
    void uneRubriqueInactiveVerrouilleLaCellule() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(
                employe(), List.of(element("PRIME", "50000", false)), Set.of("HEURE_SUP", "ABSENCE", "AVANCE"));

        ElementsController.CelluleSaisie cellule = ligne.cellule("PRIME");
        assertThat(cellule.verrouillee()).isTrue();
        assertThat(cellule.motifVerrouillage()).contains("inactive");

        cellule.appliquer(new BigDecimal("90000"));

        assertThat(cellule.valeur()).isEqualByComparingTo("50000");
        assertThat(ligne.nombreElements()).isEqualTo(1);
    }

    @Test
    void uneLigneSansElementNiSaisieNafficheAucunElement() {
        ElementsController.LigneElement ligne = new ElementsController.LigneElement(employe(), List.of());

        assertThat(ligne.aUneSaisie()).isFalse();
        assertThat(ligne.nombreElements()).isZero();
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
