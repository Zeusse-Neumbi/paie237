package cm.paie237.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * Cas de reference externes, lisibles par un comptable ou un agent.
 *
 * <p>Le fichier {@code src/test/resources/cas-reference.csv} peut etre complete sans
 * ecrire de Java : une ligne = un bulletin complet.</p>
 */
class MoteurPaieReferenceTest {

    private final MoteurPaieStandard moteur = new MoteurPaieStandard();

    @ParameterizedTest(name = "{0} : brut {1}")
    @CsvFileSource(resources = "/cas-reference.csv", delimiter = ';', numLinesToSkip = 1)
    void casDeReference(
            String cas, String brut, String cotisations, String cfc, String irpp, String cac, String net, String cout) {
        BulletinCalcule bulletin = moteur.calculer(contexte(brut));

        assertThat(bulletin.cotisationsSalarie()).as("cotisations " + cas).isEqualByComparingTo(cotisations);
        assertThat(bulletin.cfcSalarie()).as("CFC " + cas).isEqualByComparingTo(cfc);
        assertThat(bulletin.irpp()).as("IRPP " + cas).isEqualByComparingTo(irpp);
        assertThat(bulletin.cac()).as("CAC " + cas).isEqualByComparingTo(cac);
        assertThat(bulletin.netAPayer()).as("net " + cas).isEqualByComparingTo(net);
        assertThat(bulletin.coutEmployeur()).as("cout " + cas).isEqualByComparingTo(cout);
        assertThat(bulletin.lignes()).as("lignes " + cas).isNotEmpty();
    }

    private static ContextePaie contexte(String salaire) {
        return new ContextePaie(
                new Employe(
                        1L,
                        "MAT-001",
                        "NGONO",
                        "Marie",
                        null,
                        Sexe.F,
                        null,
                        0,
                        null,
                        null,
                        null,
                        "CNPS-001",
                        null,
                        null,
                        null,
                        LocalDate.of(2024, 1, 15),
                        StatutEmploye.ACTIF,
                        false),
                new Contrat(
                        1L,
                        1L,
                        TypeContrat.CDI,
                        LocalDate.of(2024, 1, 15),
                        null,
                        new BigDecimal(salaire),
                        "Comptable",
                        "Comptabilite",
                        null,
                        true),
                new PeriodePaie(
                        1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON),
                List.of(),
                ReferentielPaie.reference2026());
    }
}
