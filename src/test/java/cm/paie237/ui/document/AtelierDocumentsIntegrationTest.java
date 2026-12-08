package cm.paie237.ui.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.service.ApercuDocumentService;
import cm.paie237.application.service.AuditService;
import cm.paie237.application.service.BulletinDocumentService;
import cm.paie237.application.service.EtatPaieDocumentService;
import cm.paie237.application.service.SessionService;
import cm.paie237.domain.document.GenerateurEtatPaieExcel;
import cm.paie237.domain.exception.AccesRefuseException;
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
import cm.paie237.infrastructure.document.GenerateurBulletinPdfBox;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verification du parcours UI complet : generation, audit et session expiree. */
class AtelierDocumentsIntegrationTest {

    private static final long EMPLOYE_ID = 10L;
    private static final long PERIODE_ID = 2L;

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
    private final GenerateurBulletinPdfBox generateurPdf = new GenerateurBulletinPdfBox();
    private final GenerateurEtatPaieExcel generateurExcel = (periode, entreprise, lignes, sortie) -> {};
    private @Nullable Path destination;
    private AtelierDocuments atelier;

    @BeforeEach
    void preparerAtelier() {
        when(utilisateurs.findById(1L)).thenReturn(Optional.of(utilisateur()));
        when(bulletins.findByEmployeEtPeriode(EMPLOYE_ID, PERIODE_ID)).thenReturn(Optional.of(bulletin()));
        when(employes.findById(EMPLOYE_ID)).thenReturn(Optional.of(employe()));
        when(periodes.findById(PERIODE_ID)).thenReturn(Optional.of(periode()));
        when(entreprises.charger()).thenReturn(Optional.of(entreprise()));

        BulletinDocumentService bulletinService = new BulletinDocumentService(
                bulletins, employes, periodes, entreprises, generateurPdf, auditService, sessionService);
        EtatPaieDocumentService etatService = new EtatPaieDocumentService(
                periodes, bulletins, employes, entreprises, generateurExcel, auditService, sessionService);
        ApercuDocumentService apercuService = mock(ApercuDocumentService.class);
        atelier = new AtelierDocuments(
                (periodeId, session) -> List.of(BulletinDto.depuis(bulletin(), employe(), periode())),
                new GenerateurDocumentsServices(bulletinService, etatService),
                apercuService,
                (titre, nomPropose, type) -> destination,
                fichier -> {},
                dossier);
    }

    @Test
    void genereLePdfEtJournaliseLaGeneration() throws IOException {
        destination = dossier.resolve("bulletin");
        DocumentLigne document = DocumentLigne.bulletin(
                BulletinDto.depuis(bulletin(), employe(), periode()), PeriodePaieDto.depuis(periode()));

        Optional<Path> resultat = atelier.telecharger(document, session());

        assertThat(resultat).isPresent();
        Path fichier = resultat.get();
        assertThat(fichier).hasFileName("bulletin.pdf");
        byte[] octets = Files.readAllBytes(fichier);
        assertThat(new String(octets, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(octets).hasSizeGreaterThan(3000);
        try (PDDocument pdf = Loader.loadPDF(fichier.toFile())) {
            assertThat(pdf.getNumberOfPages()).isGreaterThanOrEqualTo(1);
            String texte = new PDFTextStripper().getText(pdf);
            assertThat(texte).contains("BULLETIN DE PAIE", "PAIE-202611-MAT-001");
        }
        assertThat(audit.entrees()).singleElement().satisfies(entree -> {
            assertThat(entree.action()).isEqualTo(BulletinDocumentService.ACTION_AUDIT);
            assertThat(entree.entite()).isEqualTo("BULLETIN");
        });
    }

    @Test
    void refuseUneSessionExpireeSansCreerDeFichier() {
        destination = dossier.resolve("expire");
        DocumentLigne document = DocumentLigne.bulletin(
                BulletinDto.depuis(bulletin(), employe(), periode()), PeriodePaieDto.depuis(periode()));
        Instant maintenant = Instant.now();
        Session expiree = new Session(
                utilisateur(), maintenant.minus(Duration.ofHours(8)).minusSeconds(1), maintenant.minusSeconds(1));

        assertThatThrownBy(() -> atelier.telecharger(document, expiree))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("expire");
        assertThat(dossier.resolve("expire.pdf")).doesNotExist();
        assertThat(dossier).isEmptyDirectory();
        assertThat(audit.entrees())
                .anySatisfy(entree -> assertThat(entree.action()).isEqualTo(SessionService.ACTION_SESSION_EXPIREE));
    }

    private static Session session() {
        return new Session(utilisateur(), Instant.now());
    }

    private static Utilisateur utilisateur() {
        return new Utilisateur(1L, "comptable", "hash", "Comptable", Role.COMPTABLE, true, 0, null, null);
    }

    private static Bulletin bulletin() {
        return new Bulletin(
                5L,
                EMPLOYE_ID,
                PERIODE_ID,
                "PAIE-202611-MAT-001",
                new BigDecimal("300000"),
                new BigDecimal("15600"),
                new BigDecimal("1558"),
                new BigDecimal("15573"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("267269"),
                new BigDecimal("46350"),
                new BigDecimal("346350"),
                StatutBulletin.CALCULE,
                List.of());
    }

    private static Employe employe() {
        return new Employe(
                EMPLOYE_ID,
                "MAT-001",
                "Ngo Bell",
                "Élodie",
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
                LocalDate.of(2024, 1, 1),
                StatutEmploye.ACTIF,
                false);
    }

    private static PeriodePaie periode() {
        return new PeriodePaie(
                PERIODE_ID, 2026, 11, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), StatutPeriode.CALCULEE);
    }

    private static Entreprise entreprise() {
        return new Entreprise(1L, "PAIE 237 SARL", null, null, null, null, null, null);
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
