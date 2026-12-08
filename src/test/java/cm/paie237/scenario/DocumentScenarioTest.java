package cm.paie237.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Sexe;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.TypeContrat;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import cm.paie237.ui.document.AtelierDocuments;
import cm.paie237.ui.document.DocumentLigne;
import cm.paie237.ui.document.GenerateurDocumentsServices;
import cm.paie237.ui.document.TypeDocument;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Scenario documentaire de bout en bout : un bulletin calcule et fige en base, puis
 * genere en PDF et dans l'etat Excel, est controle sur son contenu, ses accents, ses
 * totaux et le nom du fichier enregistre.
 *
 * <p>Le test part d'une base SQLite neuve et du moteur de paie reel. Il ne fabrique aucun
 * bulletin a la main : les valeurs affichees par les documents doivent etre celles du
 * bulletin fige, avec le cas de reference 300 000 / net 267 269 / cout 346 350. Aucun
 * fichier genere n'est commite, tout reste dans {@code @TempDir}.</p>
 */
class DocumentScenarioTest {

    private static final String MOT_DE_PASSE_ADMIN = "Admin@237!2026";
    private static final String MOT_DE_PASSE_COMPTABLE = "Comptable@237!2026";
    private static final String MATRICULE = "MAT-DOC-001";
    private static final int ANNEE = 2026;
    private static final int MOIS = 11;
    private static final String LIBELLE_PERIODE = "novembre 2026";
    private static final BigDecimal SALAIRE_BASE = new BigDecimal("300000");

    @TempDir
    Path dossier;

    private AppConfig config;
    private Session session;
    private Path documents;
    private @Nullable Path destination;
    private final List<String> nomsProposes = new ArrayList<>();
    private final List<TypeDocument> typesProposes = new ArrayList<>();
    private AtelierDocuments atelier;
    private long periodeId;
    private BulletinDto bulletin;

    @BeforeEach
    void initialiser() throws IOException {
        config = AppConfig.creer(
                dossier.resolve("scenario-documents.db"), false, MOT_DE_PASSE_ADMIN, MOT_DE_PASSE_COMPTABLE);
        session = config.authentificationService().connecter("admin", MOT_DE_PASSE_ADMIN);
        documents = Files.createDirectories(dossier.resolve("documents"));
        preparerEmployeEtPaie();
        atelier = new AtelierDocuments(
                (id, sessionCourante) -> config.paieService().bulletinsPeriode(id, sessionCourante),
                new GenerateurDocumentsServices(config.bulletinDocumentService(), config.etatPaieDocumentService()),
                config.apercuDocumentService(),
                (titre, nomPropose, type) -> {
                    nomsProposes.add(nomPropose);
                    typesProposes.add(type);
                    return destination;
                },
                fichier -> {});
    }

    @AfterEach
    void fermer() {
        config.fermer();
    }

    @Test
    void genereLePdfEtLEtatExcelAvecLeContenuDuBulletinFige() throws IOException {
        List<DocumentLigne> lignes = atelier.lister(periode(), session);

        assertThat(lignes).hasSize(2);
        DocumentLigne etat = lignes.getFirst();
        DocumentLigne bulletinPdf = lignes.get(1);
        assertThat(etat.type()).isEqualTo(TypeDocument.ETAT_PAIE_EXCEL);
        assertThat(etat.nomFichier()).isEqualTo("etat-paies-2026-11.xlsx");
        assertThat(bulletinPdf.type()).isEqualTo(TypeDocument.BULLETIN_PDF);
        assertThat(bulletin.numero()).isEqualTo("PAIE-202611-MAT-DOC-001");
        assertThat(bulletinPdf.nomFichier()).isEqualTo("PAIE-202611-MAT-DOC-001.pdf");
        assertThat(List.of(etat.nomFichier(), bulletinPdf.nomFichier()))
                .allSatisfy(DocumentScenarioTest::verifierNomSimple);

        assertThat(bulletin.net()).isEqualByComparingTo("267269");
        assertThat(bulletin.coutEmployeur()).isEqualByComparingTo("346350");
        assertThat(bulletin.brut()).isEqualByComparingTo("300000");

        Path pdf = enregistrer(bulletinPdf, "bulletin");
        assertThat(pdf.getFileName().toString()).isEqualTo("bulletin.pdf");
        assertThat(nomsProposes.getLast()).isEqualTo("PAIE-202611-MAT-DOC-001.pdf");
        assertThat(typesProposes.getLast()).isEqualTo(TypeDocument.BULLETIN_PDF);
        verifierContenuPdf(pdf);

        destination = documents.resolve("etat-sans-extension.pdf");
        Optional<Path> excel = atelier.telecharger(etat, session);
        assertThat(excel).isPresent();
        assertThat(excel.get().getFileName().toString()).isEqualTo("etat-sans-extension.xlsx");
        assertThat(nomsProposes.getLast()).isEqualTo("etat-paies-2026-11.xlsx");
        assertThat(typesProposes.getLast()).isEqualTo(TypeDocument.ETAT_PAIE_EXCEL);
        verifierContenuExcel(excel.get());

        try (Stream<Path> fichiers = Files.list(documents)) {
            assertThat(fichiers.map(fichier -> fichier.getFileName().toString()).toList())
                    .noneMatch(nom -> nom.endsWith(".part"));
        }
    }

    @Test
    void nettoieLePartielEtNeCreeRienQuandLaSessionExpire() throws IOException {
        DocumentLigne document = atelier.lister(periode(), session).get(1);
        destination = documents.resolve("bulletin-expire");
        Utilisateur utilisateur = new JdbcUtilisateurRepository(config.database())
                .findByLogin("admin")
                .orElseThrow();
        Instant maintenant = Instant.now();
        Session expiree = new Session(
                utilisateur, maintenant.minus(Duration.ofHours(8)).minusSeconds(1), maintenant.minusSeconds(1));

        assertThatThrownBy(() -> atelier.telecharger(document, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");

        assertThat(documents.resolve("bulletin-expire.pdf")).doesNotExist();
        try (Stream<Path> fichiers = Files.list(documents)) {
            assertThat(fichiers).isEmpty();
        }
    }

    private void preparerEmployeEtPaie() {
        config.employeService().creer(nouvelEmploye(), session);
        YearMonth mois = YearMonth.of(ANNEE, MOIS);
        PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                .save(new PeriodePaie(null, ANNEE, MOIS, mois.atDay(1), mois.atEndOfMonth(), StatutPeriode.BROUILLON));
        periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode manquant.");
        config.paieService().calculerPeriode(periodeId, session);
        bulletin = config.paieService().bulletinsPeriode(periodeId, session).getFirst();
    }

    private PeriodePaieDto periode() {
        PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                .findById(periodeId)
                .orElseThrow();
        return PeriodePaieDto.depuis(periode);
    }

    private Path enregistrer(DocumentLigne document, String nomSansExtension) {
        destination = documents.resolve(nomSansExtension);
        Optional<Path> resultat = atelier.telecharger(document, session);
        assertThat(resultat).isPresent();
        return resultat.get();
    }

    private void verifierContenuPdf(Path fichier) throws IOException {
        byte[] octets = Files.readAllBytes(fichier);
        assertThat(new String(octets, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        String texte;
        try (PDDocument pdf = Loader.loadPDF(fichier.toFile())) {
            texte = new PDFTextStripper().getText(pdf);
        }
        assertThat(texte)
                .contains(
                        "BULLETIN DE PAIE",
                        "PAIE 237 SARL",
                        "Période : " + LIBELLE_PERIODE,
                        "SALARIÉ",
                        "NGONO Marie",
                        "Matricule : " + MATRICULE,
                        "Désignation",
                        "NET À PAYER",
                        "COÛT EMPLOYEUR")
                .doesNotContain("null", "NaN");
        assertThat(texte).contains("Salaire de base", "CNPS - pension", "IRPP", "CAC");
        assertThat(texte)
                .contains(
                        montant(bulletin.brut()),
                        montant(bulletin.cotisationsSalarie()),
                        montant(bulletin.irpp()),
                        montant(bulletin.cac()),
                        montant(bulletin.net()),
                        montant(bulletin.coutEmployeur()));
    }

    private void verifierContenuExcel(Path fichier) throws IOException {
        try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
            Sheet feuille = classeur.getSheet("État des paies");
            assertThat(feuille).isNotNull();
            assertThat(feuille.getRow(0).getCell(0).getStringCellValue()).isEqualTo("ÉTAT DES PAIES");
            assertThat(feuille.getRow(1).getCell(0).getStringCellValue()).isEqualTo("PAIE 237 SARL");
            assertThat(feuille.getRow(2).getCell(0).getStringCellValue())
                    .contains("Période : " + LIBELLE_PERIODE, "Montants en FCFA");

            Row entetes = Objects.requireNonNull(feuille.getRow(4), "Ligne des entetes");
            assertThat(entetes.getCell(1).getStringCellValue()).isEqualTo("Employé");
            assertThat(entetes.getCell(9).getStringCellValue()).isEqualTo("Net à payer");
            assertThat(entetes.getCell(11).getStringCellValue()).isEqualTo("Coût employeur");

            Row ligne = Objects.requireNonNull(feuille.getRow(5), "Ligne de paie");
            assertThat(ligne.getCell(0).getStringCellValue()).isEqualTo(MATRICULE);
            assertThat(ligne.getCell(1).getStringCellValue()).isEqualTo("NGONO Marie");
            assertMontant(ligne.getCell(2), bulletin.brut());
            assertMontant(ligne.getCell(9), bulletin.net());
            assertMontant(ligne.getCell(11), bulletin.coutEmployeur());

            Row totaux = Objects.requireNonNull(feuille.getRow(6), "Ligne des totaux");
            assertThat(totaux.getCell(0).getStringCellValue()).isEqualTo("TOTAL");
            assertThat(totaux.getCell(1).getStringCellValue()).isEqualTo("Effectif : 1");
            assertMontant(totaux.getCell(9), bulletin.net());
            assertMontant(totaux.getCell(11), bulletin.coutEmployeur());
            assertThat(ligne.getCell(9).getNumericCellValue())
                    .isEqualTo(totaux.getCell(9).getNumericCellValue());
        }
    }

    private static void assertMontant(Cell cellule, BigDecimal attendu) {
        assertThat(BigDecimal.valueOf(cellule.getNumericCellValue())).isEqualByComparingTo(attendu);
        assertThat(new DataFormatter(Locale.FRANCE).formatCellValue(cellule)).contains("FCFA");
    }

    private static void verifierNomSimple(String nom) {
        assertThat(nom).doesNotContain("/", "\\", "..");
        assertThat(Path.of(nom).getFileName().toString()).isEqualTo(nom);
    }

    private static String montant(BigDecimal valeur) {
        return valeur.setScale(0, RoundingMode.HALF_UP)
                .toBigInteger()
                .toString()
                .replaceAll("(\\d)(?=(\\d{3})+$)", "$1 ");
    }

    private static NouvelEmployeDto nouvelEmploye() {
        return new NouvelEmployeDto(
                MATRICULE,
                "NGONO",
                "Marie",
                LocalDate.of(1992, 4, 12),
                Sexe.F,
                null,
                0,
                "Bonapriso, Douala",
                "699 11 22 33",
                "marie.ngono@paie237.cm",
                "CNPS-DOC-000",
                "MDOC000000000",
                "Afriland First Bank",
                "00123456789",
                LocalDate.of(2024, 1, 15),
                TypeContrat.CDI,
                null,
                SALAIRE_BASE,
                "Comptable",
                "Comptabilite");
    }
}
