package cm.paie237.infrastructure.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.domain.calculation.BulletinCalcule;
import cm.paie237.domain.calculation.ContextePaie;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.document.LigneEtatPaie;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests du classeur d'etat des paies : contenu, totaux numeriques, accents et flux. */
class EtatPaieExcelTest {

    private static final PeriodePaie PERIODE = new PeriodePaie(
            1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.CALCULEE);
    private static final Entreprise ENTREPRISE = new Entreprise(
            1L,
            "Société Générale Cameroun",
            "Boulevard de la Liberté",
            "Yaoundé",
            "+237 6 00 00 00 00",
            "contact@paie237.cm",
            "M0000000000000",
            "CNPS-ENT-001");
    private static final MoteurPaieStandard MOTEUR = new MoteurPaieStandard();
    private static final LigneEtatPaie LIGNE_1 = ligne(1L, "MAT-001", "Ngo Bell", "Élodie", "300000");
    private static final LigneEtatPaie LIGNE_2 = ligne(2L, "MAT-002", "Mbarga", "André", "900000");
    private static final List<LigneEtatPaie> LIGNES = List.of(LIGNE_1, LIGNE_2);

    private static final int LIGNE_ENTETES = 4;
    private static final int LIGNE_PREMIERE_DONNEE = 5;
    private static final int NOMBRE_COLONNES = 12;

    @TempDir
    Path dossier;

    private final GenerateurEtatPaieExcelPoi generateur = new GenerateurEtatPaieExcelPoi();

    @Test
    void exporteLesLignesLesTotauxEtLesAccents() throws IOException {
        Path fichier = dossier.resolve("etat-des-paies.xlsx");
        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(PERIODE, ENTREPRISE, LIGNES, sortie);
        }

        try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
            Sheet feuille = classeur.getSheet("État des paies");
            assertThat(feuille).isNotNull();
            assertThat(feuille.getSheetName()).isEqualTo("État des paies");
            assertThat(feuille.getRow(0).getCell(0).getStringCellValue()).isEqualTo("ÉTAT DES PAIES");
            assertThat(feuille.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Société Générale Cameroun");
            assertThat(feuille.getRow(2).getCell(0).getStringCellValue())
                    .contains("Période : novembre 2026", "Montants en FCFA");
            assertThat(feuille.getRow(3)).isNull();

            Row entetes = Objects.requireNonNull(feuille.getRow(LIGNE_ENTETES), "Ligne des entetes");
            List<String> libelles = new ArrayList<>();
            for (int colonne = 0; colonne < NOMBRE_COLONNES; colonne++) {
                libelles.add(entetes.getCell(colonne).getStringCellValue());
            }
            assertThat(libelles)
                    .containsExactly(
                            "Matricule",
                            "Employé",
                            "Brut",
                            "CNPS salarié",
                            "CFC salarié",
                            "IRPP",
                            "CAC",
                            "Autres retenues",
                            "Total retenues",
                            "Net à payer",
                            "Cotisations patronales",
                            "Coût employeur");

            Row premiere = Objects.requireNonNull(feuille.getRow(LIGNE_PREMIERE_DONNEE), "Premiere ligne");
            assertThat(premiere.getCell(0).getStringCellValue()).isEqualTo("MAT-001");
            assertThat(premiere.getCell(1).getStringCellValue()).isEqualTo("Ngo Bell Élodie");
            assertLigne(premiere, LIGNE_1);
            assertMontant(premiere.getCell(3), new BigDecimal("12600"));
            assertMontant(premiere.getCell(8), new BigDecimal("32731"));

            Row seconde = Objects.requireNonNull(feuille.getRow(LIGNE_PREMIERE_DONNEE + 1), "Seconde ligne");
            assertThat(seconde.getCell(0).getStringCellValue()).isEqualTo("MAT-002");
            assertThat(seconde.getCell(1).getStringCellValue()).isEqualTo("Mbarga André");
            assertLigne(seconde, LIGNE_2);

            Row totaux =
                    Objects.requireNonNull(feuille.getRow(LIGNE_PREMIERE_DONNEE + LIGNES.size()), "Ligne des totaux");
            assertThat(totaux.getCell(0).getStringCellValue()).isEqualTo("TOTAL");
            assertThat(totaux.getCell(1).getStringCellValue()).isEqualTo("Effectif : 2");
            assertMontant(totaux.getCell(2), somme(LIGNES, Bulletin::brut));
            assertMontant(totaux.getCell(3), somme(LIGNES, EtatPaieExcelTest::cnpsSalarie));
            assertMontant(totaux.getCell(4), somme(LIGNES, Bulletin::cfcSalarie));
            assertMontant(totaux.getCell(5), somme(LIGNES, Bulletin::irpp));
            assertMontant(totaux.getCell(6), somme(LIGNES, Bulletin::cac));
            assertMontant(totaux.getCell(7), somme(LIGNES, Bulletin::autresRetenues));
            assertMontant(totaux.getCell(8), somme(LIGNES, Bulletin::totalRetenues));
            assertMontant(totaux.getCell(9), somme(LIGNES, Bulletin::net));
            assertMontant(totaux.getCell(10), somme(LIGNES, Bulletin::cotisationsPatronales));
            assertMontant(totaux.getCell(11), somme(LIGNES, Bulletin::coutEmployeur));

            BigDecimal totalBrut = somme(LIGNES, Bulletin::brut);
            BigDecimal totalNet = somme(LIGNES, Bulletin::net);
            BigDecimal totalRetenues = somme(LIGNES, Bulletin::totalRetenues);
            assertThat(totalBrut.subtract(totalNet)).isEqualByComparingTo(totalRetenues);

            assertThat(feuille.getColumnWidth(0)).isPositive();
            assertThat(feuille.getColumnWidth(1)).isGreaterThan(feuille.getColumnWidth(0));
            assertThat(feuille.getColumnWidth(11)).isPositive();
        }

        assertThat(LIGNE_1.bulletin().cotisationsSalarie()).isEqualByComparingTo("15600");
        assertThat(LIGNE_1.bulletin().cfcSalarie()).isEqualByComparingTo("3000");
        assertThat(cnpsSalarie(LIGNE_1.bulletin())).isEqualByComparingTo("12600");
        assertThat(LIGNE_1.bulletin().totalRetenues()).isEqualByComparingTo("32731");
        assertThat(LIGNE_1.bulletin().brut().subtract(LIGNE_1.bulletin().net())).isEqualByComparingTo("32731");
        assertThat(LIGNE_1.bulletin().net()).isEqualByComparingTo("267269");
        assertThat(LIGNE_1.bulletin().coutEmployeur()).isEqualByComparingTo("346350");
    }

    @Test
    void genereUnClasseurVideAvecEntetesEtTotauxAZero() throws IOException {
        Path fichier = dossier.resolve("etat-vide.xlsx");
        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(PERIODE, ENTREPRISE, List.of(), sortie);
        }

        try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
            Sheet feuille = classeur.getSheet("État des paies");
            assertThat(feuille).isNotNull();
            assertThat(feuille.getRow(LIGNE_ENTETES).getCell(1).getStringCellValue())
                    .isEqualTo("Employé");

            Row totaux = Objects.requireNonNull(feuille.getRow(LIGNE_PREMIERE_DONNEE), "Ligne des totaux");
            assertThat(totaux.getCell(0).getStringCellValue()).isEqualTo("TOTAL");
            assertThat(totaux.getCell(1).getStringCellValue()).isEqualTo("Effectif : 0");
            for (int colonne = 2; colonne < NOMBRE_COLONNES; colonne++) {
                assertMontant(totaux.getCell(colonne), BigDecimal.ZERO);
            }
            assertThat(feuille.getLastRowNum()).isEqualTo(LIGNE_PREMIERE_DONNEE);
        }
    }

    @Test
    void neFermePasLeFluxDeSortieDeLAppelant() throws IOException {
        ByteArrayOutputStream memoire = new ByteArrayOutputStream();
        FluxSuivi flux = new FluxSuivi(memoire);

        generateur.generer(PERIODE, ENTREPRISE, LIGNES, flux);

        assertThat(flux.estFerme()).isFalse();
        assertThat(memoire.size()).isPositive();
        try (Workbook classeur = WorkbookFactory.create(new ByteArrayInputStream(memoire.toByteArray()))) {
            assertThat(classeur.getSheet("État des paies")).isNotNull();
        }
    }

    @Test
    void refuseUneLigneDontLeBulletinNeCorrespondPasALEmploye() {
        Employe autre = employe(99L, "MAT-099", "Autre", "Salarie");

        assertThatThrownBy(() -> new LigneEtatPaie(LIGNE_1.bulletin(), autre))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ne correspond pas");
    }

    @Test
    void ecritLePlusGrandEntierFCFAExactementDansUneCelluleNumerique() throws IOException {
        long montantMax = 9_007_199_254_740_991L;
        BigDecimal montant = new BigDecimal(montantMax);
        Bulletin bulletin = new Bulletin(
                4L,
                4L,
                1L,
                "PAIE-202611-MAT-004",
                montant,
                montant,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                StatutBulletin.CALCULE,
                List.of());
        LigneEtatPaie ligne = new LigneEtatPaie(bulletin, employe(4L, "MAT-004", "Limite", "Exacte"));

        Path fichier = dossier.resolve("etat-limite.xlsx");
        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(PERIODE, ENTREPRISE, List.of(ligne), sortie);
        }

        try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
            Sheet feuille = Objects.requireNonNull(classeur.getSheet("État des paies"), "Feuille");
            Cell brut = Objects.requireNonNull(feuille.getRow(LIGNE_PREMIERE_DONNEE), "Ligne")
                    .getCell(2);
            assertMontant(brut, montant);
            assertThat(brut.getNumericCellValue()).isEqualTo((double) montantMax);
        }
    }

    @Test
    void refuseUnMontantHorsDeLaPrecisionNumeriqueExacte() {
        Bulletin horsPrecision = new Bulletin(
                3L,
                3L,
                1L,
                "PAIE-202611-MAT-003",
                new BigDecimal("9007199254740992"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                StatutBulletin.CALCULE,
                List.of());
        Employe employe = employe(3L, "MAT-003", "Test", "Maxime");
        LigneEtatPaie ligne = new LigneEtatPaie(horsPrecision, employe);

        assertThatThrownBy(() -> generateur.generer(PERIODE, ENTREPRISE, List.of(ligne), new ByteArrayOutputStream()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("precision numerique exacte");
    }

    private static void assertMontant(Cell cellule, BigDecimal attendu) {
        assertThat(cellule.getCellType()).isEqualTo(CellType.NUMERIC);
        assertThat(BigDecimal.valueOf(cellule.getNumericCellValue())).isEqualByComparingTo(attendu);
        assertThat(cellule.getCellStyle().getDataFormatString()).contains("FCFA");
        assertThat(new DataFormatter(Locale.FRANCE).formatCellValue(cellule)).contains("FCFA");
    }

    private static void assertLigne(Row ligne, LigneEtatPaie donnees) {
        Bulletin bulletin = donnees.bulletin();
        assertMontant(ligne.getCell(2), bulletin.brut());
        assertMontant(ligne.getCell(3), cnpsSalarie(bulletin));
        assertMontant(ligne.getCell(4), bulletin.cfcSalarie());
        assertMontant(ligne.getCell(5), bulletin.irpp());
        assertMontant(ligne.getCell(6), bulletin.cac());
        assertMontant(ligne.getCell(7), bulletin.autresRetenues());
        assertMontant(ligne.getCell(8), bulletin.totalRetenues());
        assertMontant(ligne.getCell(9), bulletin.net());
        assertMontant(ligne.getCell(10), bulletin.cotisationsPatronales());
        assertMontant(ligne.getCell(11), bulletin.coutEmployeur());
        assertThat(bulletin.brut().subtract(bulletin.net())).isEqualByComparingTo(bulletin.totalRetenues());
    }

    private static BigDecimal cnpsSalarie(Bulletin bulletin) {
        return bulletin.cotisationsSalarie().subtract(bulletin.cfcSalarie());
    }

    private static BigDecimal somme(List<LigneEtatPaie> lignes, Function<Bulletin, BigDecimal> champ) {
        return lignes.stream().map(ligne -> champ.apply(ligne.bulletin())).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static LigneEtatPaie ligne(long id, String matricule, String nom, String prenom, String salaire) {
        Employe employe = employe(id, matricule, nom, prenom);
        Contrat contrat = new Contrat(
                1L,
                id,
                TypeContrat.CDI,
                LocalDate.of(2024, 1, 15),
                null,
                new BigDecimal(salaire),
                "Comptable",
                "Comptabilité",
                null,
                true);
        BulletinCalcule calcule = MOTEUR.calculer(
                new ContextePaie(employe, contrat, PERIODE, List.of(), ReferentielPaie.reference2026()));
        Bulletin bulletin = new Bulletin(
                id,
                id,
                Objects.requireNonNull(PERIODE.id(), "Identifiant periode"),
                "PAIE-202611-" + matricule,
                calcule.brut(),
                calcule.cotisationsSalarie(),
                calcule.cfcSalarie(),
                calcule.irpp(),
                calcule.cac(),
                calcule.autresRetenues().add(calcule.avances()),
                calcule.netAPayer(),
                calcule.cotisationsPatronales(),
                calcule.coutEmployeur(),
                StatutBulletin.CALCULE,
                List.of());
        return new LigneEtatPaie(bulletin, employe);
    }

    private static Employe employe(long id, String matricule, String nom, String prenom) {
        return new Employe(
                id,
                matricule,
                nom,
                prenom,
                LocalDate.of(1990, 5, 12),
                null,
                "Marié(e)",
                0,
                "Rue des Écoles",
                "699 00 00 01",
                "salarie@paie237.cm",
                "CNPS-" + matricule,
                "M0000000000001",
                "Afriland First Bank",
                "00123456789",
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false);
    }

    private static final class FluxSuivi extends FilterOutputStream {

        private boolean ferme;

        private FluxSuivi(OutputStream sortie) {
            super(sortie);
        }

        @Override
        public void close() throws IOException {
            ferme = true;
            super.close();
        }

        private boolean estFerme() {
            return ferme;
        }
    }
}
