package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.document.GenerateurBulletinPdf;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.Entreprise;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.StatutBulletin;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.BulletinRepository;
import cm.paie237.domain.repository.EmployeRepository;
import cm.paie237.domain.repository.EntrepriseRepository;
import cm.paie237.domain.repository.JournalAuditRepository;
import cm.paie237.domain.repository.PeriodePaieRepository;
import cm.paie237.domain.repository.UtilisateurRepository;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests du cas d'usage documentaire et de son cablage complet. */
class BulletinDocumentServiceTest {

    @TempDir
    Path dossier;

    private final BulletinRepository bulletins = mock(BulletinRepository.class);
    private final EmployeRepository employes = mock(EmployeRepository.class);
    private final PeriodePaieRepository periodes = mock(PeriodePaieRepository.class);
    private final EntrepriseRepository entreprises = mock(EntrepriseRepository.class);
    private final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
    private final AuditEnMemoire audit = new AuditEnMemoire();
    private final AuditService auditService = new AuditService(audit);
    private final SessionService sessionService = new SessionService(utilisateurs, auditService);
    private final GenerateurEspion generateur = new GenerateurEspion(false);
    private final BulletinDocumentService service = new BulletinDocumentService(
            bulletins, employes, periodes, entreprises, generateur, auditService, sessionService);

    @BeforeEach
    void preparerLaSession() {
        when(utilisateurs.findById(1L)).thenReturn(Optional.of(utilisateurSession()));
    }

    @Test
    void genereLePdfEtJournaliseLOperation() {
        preparerDonneesCompletes();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        service.genererPdf(1L, 2L, session(), sortie);

        assertThat(sortie.toString(StandardCharsets.US_ASCII)).startsWith("%PDF-");
        assertThat(generateur.appels()).isEqualTo(1);
        assertThat(audit.entrees()).singleElement().satisfies(entree -> {
            assertThat(entree.action()).isEqualTo(BulletinDocumentService.ACTION_AUDIT);
            assertThat(entree.entite()).isEqualTo("BULLETIN");
            assertThat(entree.description()).contains("PAIE-202611-MAT-001", "MAT-001");
        });
    }

    @Test
    void refuseUnBulletinAbsent() {
        when(bulletins.findByEmployeEtPeriode(1L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.genererPdf(1L, 2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Aucun bulletin");
    }

    @Test
    void refuseUnEmployeAbsent() {
        when(bulletins.findByEmployeEtPeriode(1L, 2L)).thenReturn(Optional.of(bulletin()));
        when(employes.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.genererPdf(1L, 2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Employe introuvable");
    }

    @Test
    void refuseUnePeriodeAbsente() {
        when(bulletins.findByEmployeEtPeriode(1L, 2L)).thenReturn(Optional.of(bulletin()));
        when(employes.findById(1L)).thenReturn(Optional.of(employe()));
        when(periodes.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.genererPdf(1L, 2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Periode de paie introuvable");
    }

    @Test
    void refuseUneEntrepriseAbsente() {
        when(bulletins.findByEmployeEtPeriode(1L, 2L)).thenReturn(Optional.of(bulletin()));
        when(employes.findById(1L)).thenReturn(Optional.of(employe()));
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(entreprises.charger()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.genererPdf(1L, 2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Entreprise de paie introuvable");
    }

    @Test
    void traduitUneErreurDeGeneration() {
        preparerDonneesCompletes();
        GenerateurEspion enEchec = new GenerateurEspion(true);
        BulletinDocumentService serviceEnEchec = new BulletinDocumentService(
                bulletins, employes, periodes, entreprises, enEchec, auditService, sessionService);

        assertThatThrownBy(() -> serviceEnEchec.genererPdf(1L, 2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Impossible de generer le PDF")
                .hasCauseInstanceOf(IOException.class);
    }

    @Test
    void genereUnPdfDepuisLaBaseDeDemonstration() throws IOException {
        AppConfig config =
                AppConfig.creer(dossier.resolve("documents.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            ResultatCalculDto resultat = config.paieService().calculerPeriode(periodeId, session);
            BulletinDto bulletin = resultat.bulletins().getFirst();

            Path fichier = dossier.resolve("bulletin-demo.pdf");
            try (OutputStream sortie = Files.newOutputStream(fichier)) {
                config.bulletinDocumentService()
                        .genererPdf(bulletin.employeId(), bulletin.periodeId(), session, sortie);
            }

            byte[] octets = Files.readAllBytes(fichier);
            assertThat(new String(octets, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
            try (PDDocument document = Loader.loadPDF(fichier.toFile())) {
                String texte = new PDFTextStripper().getText(document);
                assertThat(texte)
                        .contains(bulletin.nomComplet(), bulletin.matricule(), bulletin.numero(), "PAIE 237 SARL")
                        .contains("NET À PAYER");
            }
        } finally {
            config.fermer();
        }
    }

    private void preparerDonneesCompletes() {
        when(bulletins.findByEmployeEtPeriode(1L, 2L)).thenReturn(Optional.of(bulletin()));
        when(employes.findById(1L)).thenReturn(Optional.of(employe()));
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(entreprises.charger()).thenReturn(Optional.of(entreprise()));
    }

    private static Bulletin bulletin() {
        return new Bulletin(
                10L,
                1L,
                2L,
                "PAIE-202611-MAT-001",
                new BigDecimal("300000"),
                new BigDecimal("15600"),
                new BigDecimal("3000"),
                new BigDecimal("15573"),
                new BigDecimal("1558"),
                BigDecimal.ZERO,
                new BigDecimal("267269"),
                new BigDecimal("46350"),
                new BigDecimal("346350"),
                StatutBulletin.CALCULE,
                List.of());
    }

    private static Employe employe() {
        return new Employe(
                1L,
                "MAT-001",
                "NGONO",
                "Marie",
                null,
                null,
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

    private static PeriodePaie periode() {
        return new PeriodePaie(
                2L, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.CALCULEE);
    }

    private static Entreprise entreprise() {
        return new Entreprise(1L, "PAIE 237 SARL", "Douala", null, null, null, null, null);
    }

    private static Session session() {
        return new Session(utilisateurSession(), Instant.now());
    }

    private static Utilisateur utilisateurSession() {
        return new Utilisateur(1L, "admin", "hash", "Administrateur", Role.ADMIN, true, 0, null, null);
    }

    private static final class GenerateurEspion implements GenerateurBulletinPdf {

        private final boolean echouer;
        private int appels;

        private GenerateurEspion(boolean echouer) {
            this.echouer = echouer;
        }

        @Override
        public void generer(
                Bulletin bulletin, Employe employe, PeriodePaie periode, Entreprise entreprise, OutputStream sortie)
                throws IOException {
            if (echouer) {
                throw new IOException("Disque plein.");
            }
            appels++;
            sortie.write("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII));
        }

        private int appels() {
            return appels;
        }
    }

    private static final class AuditEnMemoire implements JournalAuditRepository {

        private final List<JournalAudit> entrees = new ArrayList<>();

        @Override
        public void enregistrer(JournalAudit entree) {
            entrees.add(entree);
        }

        @Override
        public List<JournalAudit> rechercher(FiltreJournalAudit filtre) {
            return List.copyOf(entrees);
        }

        private List<JournalAudit> entrees() {
            return List.copyOf(entrees);
        }
    }
}
