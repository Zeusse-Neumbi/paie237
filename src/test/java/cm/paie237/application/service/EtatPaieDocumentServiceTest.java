package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.document.GenerateurEtatPaieExcel;
import cm.paie237.domain.document.LigneEtatPaie;
import cm.paie237.domain.exception.AccesRefuseException;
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
import java.util.function.Function;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests du cas d'usage d'export Excel et de son cablage complet. */
class EtatPaieDocumentServiceTest {

    @TempDir
    Path dossier;

    private final PeriodePaieRepository periodes = mock(PeriodePaieRepository.class);
    private final BulletinRepository bulletins = mock(BulletinRepository.class);
    private final EmployeRepository employes = mock(EmployeRepository.class);
    private final EntrepriseRepository entreprises = mock(EntrepriseRepository.class);
    private final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
    private final AuditEnMemoire audit = new AuditEnMemoire();
    private final AuditService auditService = new AuditService(audit);
    private final SessionService sessionService = new SessionService(utilisateurs, auditService);
    private final GenerateurEspion generateur = new GenerateurEspion(false);
    private final EtatPaieDocumentService service = new EtatPaieDocumentService(
            periodes, bulletins, employes, entreprises, generateur, auditService, sessionService);

    @BeforeEach
    void preparerLaSession() {
        when(utilisateurs.findById(1L)).thenReturn(Optional.of(utilisateurSession()));
    }

    @Test
    void exporteEtJournaliseLOperation() {
        preparerDonneesCompletes();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        service.exporterExcel(2L, session(), sortie);

        assertThat(sortie.size()).isPositive();
        assertThat(generateur.appels()).isEqualTo(1);
        assertThat(generateur.lignes()).singleElement().satisfies(ligne -> {
            assertThat(ligne.bulletin()).isEqualTo(bulletin());
            assertThat(ligne.employe()).isEqualTo(employe());
        });
        assertThat(audit.entrees()).singleElement().satisfies(entree -> {
            assertThat(entree.action()).isEqualTo(EtatPaieDocumentService.ACTION_AUDIT);
            assertThat(entree.entite()).isEqualTo("PERIODE_PAIE");
            assertThat(entree.entiteId()).isEqualTo(2L);
            assertThat(entree.description()).contains("novembre 2026", "1 bulletin", "267269");
        });
    }

    @Test
    void refuseUneSessionAbsente() {
        assertThatThrownBy(() -> service.exporterExcel(2L, null, new ByteArrayOutputStream()))
                .isInstanceOf(AccesRefuseException.class)
                .hasMessageContaining("connecte");
        assertThat(generateur.appels()).isZero();
        assertThat(audit.entrees()).singleElement().satisfies(entree -> {
            assertThat(entree.action()).isEqualTo(SessionService.ACTION_SESSION_REFUSEE);
            assertThat(entree.description()).contains("Session absente");
        });
    }

    @Test
    void refuseUnePeriodeAbsente() {
        when(periodes.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exporterExcel(2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Periode de paie introuvable");
    }

    @Test
    void refuseUnePeriodeSansBulletin() {
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(bulletins.findByPeriode(2L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.exporterExcel(2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Aucun bulletin calcule", "novembre 2026");
        assertThat(generateur.appels()).isZero();
    }

    @Test
    void refuseUnEmployeAbsent() {
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(bulletins.findByPeriode(2L)).thenReturn(List.of(bulletin()));
        when(employes.findAll()).thenReturn(List.of());

        assertThatThrownBy(() -> service.exporterExcel(2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Employe introuvable", "PAIE-202611-MAT-001");
        assertThat(generateur.appels()).isZero();
    }

    @Test
    void refuseUneEntrepriseAbsente() {
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(bulletins.findByPeriode(2L)).thenReturn(List.of(bulletin()));
        when(employes.findAll()).thenReturn(List.of(employe()));
        when(entreprises.charger()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.exporterExcel(2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(DonneesInvalidesException.class)
                .hasMessageContaining("Entreprise de paie introuvable");
        assertThat(generateur.appels()).isZero();
    }

    @Test
    void traduitUneErreurDeGeneration() {
        preparerDonneesCompletes();
        GenerateurEspion enEchec = new GenerateurEspion(true);
        EtatPaieDocumentService serviceEnEchec = new EtatPaieDocumentService(
                periodes, bulletins, employes, entreprises, enEchec, auditService, sessionService);

        assertThatThrownBy(() -> serviceEnEchec.exporterExcel(2L, session(), new ByteArrayOutputStream()))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Impossible de generer l'export Excel")
                .hasCauseInstanceOf(IOException.class);
        assertThat(audit.entrees()).isEmpty();
    }

    @Test
    void exporteUnEtatReelDepuisLaBaseDeDemonstration() throws IOException {
        AppConfig config =
                AppConfig.creer(dossier.resolve("etat-des-paies.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            config.paieService().calculerPeriode(periodeId, session);
            List<BulletinDto> resultats = config.paieService().bulletinsPeriode(periodeId, session);

            Path fichier = dossier.resolve("etat-des-paies-demo.xlsx");
            try (OutputStream sortie = Files.newOutputStream(fichier)) {
                config.etatPaieDocumentService().exporterExcel(periodeId, session, sortie);
            }

            try (Workbook classeur = WorkbookFactory.create(fichier.toFile())) {
                Sheet feuille = classeur.getSheet("État des paies");
                assertThat(feuille).isNotNull();
                Row totaux = Objects.requireNonNull(feuille.getRow(5 + resultats.size()), "Ligne des totaux");
                assertThat(totaux.getCell(1).getStringCellValue()).isEqualTo("Effectif : " + resultats.size());
                assertThat(BigDecimal.valueOf(totaux.getCell(2).getNumericCellValue()))
                        .isEqualByComparingTo(somme(resultats, BulletinDto::brut));
                assertThat(BigDecimal.valueOf(totaux.getCell(9).getNumericCellValue()))
                        .isEqualByComparingTo(somme(resultats, BulletinDto::net));
                assertThat(BigDecimal.valueOf(totaux.getCell(11).getNumericCellValue()))
                        .isEqualByComparingTo(somme(resultats, BulletinDto::coutEmployeur));
            }

            assertThat(config.consultationAuditService().consulter(FiltreJournalAudit.tous(), session))
                    .anyMatch(entree -> EtatPaieDocumentService.ACTION_AUDIT.equals(entree.action()));
        } finally {
            config.fermer();
        }
    }

    private void preparerDonneesCompletes() {
        when(periodes.findById(2L)).thenReturn(Optional.of(periode()));
        when(bulletins.findByPeriode(2L)).thenReturn(List.of(bulletin()));
        when(employes.findAll()).thenReturn(List.of(employe()));
        when(entreprises.charger()).thenReturn(Optional.of(entreprise()));
    }

    private static BigDecimal somme(List<BulletinDto> bulletins, Function<BulletinDto, BigDecimal> champ) {
        return bulletins.stream().map(champ).reduce(BigDecimal.ZERO, BigDecimal::add);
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

    private static final class GenerateurEspion implements GenerateurEtatPaieExcel {

        private final boolean echouer;
        private int appels;
        private List<LigneEtatPaie> lignes = List.of();

        private GenerateurEspion(boolean echouer) {
            this.echouer = echouer;
        }

        @Override
        public void generer(PeriodePaie periode, Entreprise entreprise, List<LigneEtatPaie> lignes, OutputStream sortie)
                throws IOException {
            if (echouer) {
                throw new IOException("Disque plein.");
            }
            appels++;
            this.lignes = List.copyOf(lignes);
            sortie.write("XLSX".getBytes(StandardCharsets.UTF_8));
        }

        private int appels() {
            return appels;
        }

        private List<LigneEtatPaie> lignes() {
            return lignes;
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
