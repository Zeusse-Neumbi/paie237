package cm.paie237.infrastructure.document;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.domain.calculation.BulletinCalcule;
import cm.paie237.domain.calculation.ContextePaie;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.calculation.ReferentielPaie;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.LigneBulletin;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests du rendu PDF : contenu, accents, totaux de reference et pagination. */
class BulletinPdfTest {

    @TempDir
    Path dossier;

    private final GenerateurBulletinPdfBox generateur = new GenerateurBulletinPdfBox();

    @Test
    void genereUnPdfFideleAvecAccentsEtMontantsDeReference() throws IOException {
        Bulletin bulletin = bulletinReference();
        Path fichier = dossier.resolve("bulletin.pdf");

        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(bulletin, employe(), periode(), entreprise(), sortie);
        }

        byte[] octets = Files.readAllBytes(fichier);
        assertThat(new String(octets, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(octets).hasSizeGreaterThan(3000);

        String texte = extraire(fichier);
        assertThat(texte)
                .contains(
                        "BULLETIN DE PAIE",
                        "Société Générale Cameroun",
                        "Yaoundé",
                        "Période : novembre 2026",
                        "SALARIÉ",
                        "Ngo Bell Élodie",
                        "Matricule : MAT-001",
                        "CNPS : CNPS-001",
                        "Désignation",
                        "Salaire de base",
                        "CNPS - pension",
                        "Credit foncier",
                        "NET À PAYER",
                        "COÛT EMPLOYEUR");
        assertThat(texte)
                .contains("300 000", "15 600", "15 573", "1 558", "267 269", "46 350", "346 350")
                .doesNotContain("null", "NaN");
    }

    @Test
    void afficheNonRenseignePourLesChampsFacultatifsAbsents() throws IOException {
        Employe sansCoordonnees = new Employe(
                1L,
                "MAT-002",
                "MBALLA",
                "Jean",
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
                LocalDate.of(2023, 6, 1),
                StatutEmploye.ACTIF,
                false);
        Entreprise employeurMinimal = new Entreprise(1L, "PAIE 237 SARL", null, null, null, null, null, null);
        Bulletin bulletin = bulletinVide();

        Path fichier = dossier.resolve("bulletin-minimal.pdf");
        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(bulletin, sansCoordonnees, periode(), employeurMinimal, sortie);
        }

        String texte = extraire(fichier);
        assertThat(texte)
                .contains("PAIE 237 SARL", "MBALLA Jean", "CNPS : Non renseigné", "N° contribuable : Non renseigné");
        assertThat(texte).contains("0");
    }

    @Test
    void pagineLesBulletinsVolumineuxEtRepeteLEnTete() throws IOException {
        List<LigneBulletin> lignes = new ArrayList<>();
        for (int index = 1; index <= 70; index++) {
            lignes.add(new LigneBulletin(
                    "PRIME_" + index,
                    "Prime exceptionnelle numéro " + index + " avec un libellé volontairement très long",
                    SensLigne.GAIN,
                    new BigDecimal("1000"),
                    new BigDecimal("0.05"),
                    new BigDecimal("1000"),
                    index));
        }
        Bulletin bulletin = bulletin(
                new BigDecimal("100000"),
                new BigDecimal("5000"),
                new BigDecimal("1000"),
                new BigDecimal("5000"),
                new BigDecimal("500"),
                BigDecimal.ZERO,
                new BigDecimal("88500"),
                new BigDecimal("15000"),
                new BigDecimal("115000"),
                lignes);

        Path fichier = dossier.resolve("bulletin-volumineux.pdf");
        try (OutputStream sortie = Files.newOutputStream(fichier)) {
            generateur.generer(bulletin, employe(), periode(), entreprise(), sortie);
        }

        try (PDDocument document = Loader.loadPDF(fichier.toFile())) {
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
        }
        String texte = extraire(fichier);
        assertThat(texte).contains("Prime exceptionnelle numéro 70", "Page 1 /", "Page 2 /", "NET À PAYER", "88 500");
    }

    private static String extraire(Path fichier) throws IOException {
        try (PDDocument document = Loader.loadPDF(fichier.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static Bulletin bulletinReference() {
        BulletinCalcule calcule = new MoteurPaieStandard()
                .calculer(new ContextePaie(
                        employe(),
                        new Contrat(
                                1L,
                                1L,
                                TypeContrat.CDI,
                                LocalDate.of(2024, 1, 15),
                                null,
                                new BigDecimal("300000"),
                                "Comptable",
                                "Comptabilité",
                                null,
                                true),
                        periode(),
                        List.of(),
                        ReferentielPaie.reference2026()));
        List<LigneBulletin> lignes = calcule.lignes().stream()
                .filter(ligne -> ligne.sens() != SensLigne.INFORMATION)
                .map(ligne -> new LigneBulletin(
                        ligne.code(),
                        ligne.libelle(),
                        ligne.sens(),
                        ligne.base() == null ? BigDecimal.ZERO : ligne.base(),
                        ligne.taux(),
                        ligne.montant(),
                        ligne.ordre()))
                .toList();
        return new Bulletin(
                1L,
                1L,
                1L,
                "PAIE-202611-MAT-001",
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
                lignes);
    }

    private static Bulletin bulletinVide() {
        return bulletin(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                List.of());
    }

    private static Bulletin bulletin(
            BigDecimal brut,
            BigDecimal cotisationsSalarie,
            BigDecimal cfcSalarie,
            BigDecimal irpp,
            BigDecimal cac,
            BigDecimal autresRetenues,
            BigDecimal net,
            BigDecimal cotisationsPatronales,
            BigDecimal coutEmployeur,
            List<LigneBulletin> lignes) {
        return new Bulletin(
                1L,
                1L,
                1L,
                "PAIE-202611-MAT-001",
                brut,
                cotisationsSalarie,
                cfcSalarie,
                irpp,
                cac,
                autresRetenues,
                net,
                cotisationsPatronales,
                coutEmployeur,
                StatutBulletin.CALCULE,
                lignes);
    }

    private static Employe employe() {
        return new Employe(
                1L,
                "MAT-001",
                "Ngo Bell",
                "Élodie",
                LocalDate.of(1990, 5, 12),
                Sexe.F,
                "Mariée",
                2,
                "Rue des Écoles",
                "699 00 00 01",
                "elodie.ngobell@paie237.cm",
                "CNPS-001",
                "M0000000000001",
                "Afriland First Bank",
                "00123456789",
                LocalDate.of(2024, 1, 15),
                StatutEmploye.ACTIF,
                false);
    }

    private static PeriodePaie periode() {
        return new PeriodePaie(
                1L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.CALCULEE);
    }

    private static Entreprise entreprise() {
        return new Entreprise(
                1L,
                "Société Générale Cameroun",
                "Boulevard de la Liberté",
                "Yaoundé",
                "+237 6 00 00 00 00",
                "contact@paie237.cm",
                "M0000000000000",
                "CNPS-ENT-001");
    }
}
