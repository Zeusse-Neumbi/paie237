package cm.paie237.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.ElementPaie;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Rubrique;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.TypeRubrique;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cas de reference T7 a T12 de la grille de tests du rapport. */
class MoteurPaieStandardTest {

    private final MoteurPaieStandard moteur = new MoteurPaieStandard();

    @Test
    void t7_calculDeReference_sansElement() {
        BulletinCalcule bulletin = moteur.calculer(contexte("300000", List.of()));

        assertThat(bulletin.brut()).isEqualByComparingTo("300000");
        assertThat(bulletin.baseCnps()).isEqualByComparingTo("300000");
        assertThat(bulletin.cotisationsSalarie()).isEqualByComparingTo("15600");
        assertThat(bulletin.cfcSalarie()).isEqualByComparingTo("3000");
        assertThat(bulletin.irpp()).isEqualByComparingTo("15573");
        assertThat(bulletin.cac()).isEqualByComparingTo("1558");
        assertThat(bulletin.netAPayer()).isEqualByComparingTo("267269");
        assertThat(bulletin.cotisationsPatronales()).isEqualByComparingTo("46350");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("346350");
    }

    @Test
    void t8_plafondCnps_estApplique() {
        BulletinCalcule bulletin = moteur.calculer(contexte("900000", List.of()));

        assertThat(bulletin.baseCnps()).isEqualByComparingTo("750000");
        assertThat(ligne(bulletin, "CNPS_PENSION").montant()).isEqualByComparingTo("31500");
        assertThat(bulletin.cfcSalarie()).isEqualByComparingTo("9000");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("1022250");
    }

    @Test
    void t10_absenceNonPayee_reduitLeBrutEtLesAssiettes() {
        Rubrique absence =
                rubrique(5L, "ABSENCE", "Absence non payee", TypeRubrique.RETENUE, false, true, true, false, 50);
        ElementPaie element = new ElementPaie(
                1L, 1L, 1L, absence, 1, new BigDecimal("300000"), new BigDecimal("2"), null, BigDecimal.ZERO);

        BulletinCalcule bulletin = moteur.calculer(contexte("300000", List.of(element)));

        assertThat(bulletin.brut()).isEqualByComparingTo("270000");
        assertThat(bulletin.baseCnps()).isEqualByComparingTo("270000");
        assertThat(ligne(bulletin, "ABSENCE").montant()).isEqualByComparingTo("30000");
        assertThat(bulletin.netAPayer()).isLessThan(new BigDecimal("267269"));
    }

    @Test
    void t11_heuresSupplementaires_ajoutentUneLigneDeGain() {
        Rubrique heuresSup =
                rubrique(4L, "HEURE_SUP", "Heures supplementaires", TypeRubrique.GAIN, true, true, true, true, 40);
        ElementPaie element = new ElementPaie(
                1L,
                1L,
                1L,
                heuresSup,
                1,
                BigDecimal.ZERO,
                new BigDecimal("8"),
                new BigDecimal("1500"),
                BigDecimal.ZERO);

        BulletinCalcule bulletin = moteur.calculer(contexte("300000", List.of(element)));

        assertThat(bulletin.brut()).isEqualByComparingTo("312000");
        assertThat(ligne(bulletin, "HEURE_SUP").montant()).isEqualByComparingTo("12000");
    }

    @Test
    void t12_avance_estDeduiteApresLeNet() {
        Rubrique avance =
                rubrique(6L, "AVANCE", "Avance sur salaire", TypeRubrique.RETENUE, false, false, false, true, 60);
        ElementPaie element =
                new ElementPaie(1L, 1L, 1L, avance, 1, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("50000"));

        BulletinCalcule bulletin = moteur.calculer(contexte("300000", List.of(element)));

        assertThat(bulletin.netAvantAvances()).isEqualByComparingTo("267269");
        assertThat(bulletin.avances()).isEqualByComparingTo("50000");
        assertThat(bulletin.netAPayer()).isEqualByComparingTo("217269");
    }

    @Test
    void t12_avanceSuperieureAuNet_estRefusee() {
        Rubrique avance =
                rubrique(6L, "AVANCE", "Avance sur salaire", TypeRubrique.RETENUE, false, false, false, true, 60);
        ElementPaie element =
                new ElementPaie(1L, 1L, 1L, avance, 1, BigDecimal.ZERO, BigDecimal.ONE, null, new BigDecimal("300000"));

        assertThatThrownBy(() -> moteur.calculer(contexte("300000", List.of(element))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("avance");
    }

    @Test
    void lesLignesDeCotisationsPatronales_sontDesInformations() {
        BulletinCalcule bulletin = moteur.calculer(contexte("300000", List.of()));

        LigneCalculee patronale = ligne(bulletin, "CNPS_PENSION_PATRONAL");
        assertThat(patronale.sens()).isEqualTo(cm.paie237.domain.model.SensLigne.INFORMATION);
        assertThat(patronale.montant()).isEqualByComparingTo("12600");
    }

    private static LigneCalculee ligne(BulletinCalcule bulletin, String code) {
        return bulletin.lignes().stream()
                .filter(ligne -> ligne.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Ligne absente : " + code));
    }

    private static ContextePaie contexte(String salaire, List<ElementPaie> elements) {
        return new ContextePaie(employe(), contrat(salaire), periode(), elements, ReferentielPaie.reference2026());
    }

    private static Employe employe() {
        return new Employe(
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
                false);
    }

    private static Contrat contrat(String salaire) {
        return new Contrat(
                1L,
                1L,
                TypeContrat.CDI,
                LocalDate.of(2024, 1, 15),
                null,
                new BigDecimal(salaire),
                "Comptable",
                "Comptabilite",
                null,
                true);
    }

    private static PeriodePaie periode() {
        return new PeriodePaie(
                1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.BROUILLON);
    }

    private static Rubrique rubrique(
            long id,
            String code,
            String libelle,
            TypeRubrique type,
            boolean imposable,
            boolean soumisCnps,
            boolean soumisCfc,
            boolean multiple,
            int ordre) {
        return new Rubrique(id, code, libelle, type, imposable, soumisCnps, soumisCfc, multiple, ordre, true);
    }
}
