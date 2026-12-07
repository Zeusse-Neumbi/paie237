package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ProgressionCalculDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.Bulletin;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.JournalAudit;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.repository.GestionnaireTransaction;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.Database;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcJournalAuditRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test d'integration de la chaine service + SQLite + moteur sur la fixture de demonstration. */
class PaieServiceTest {

    @TempDir
    Path dossier;

    @Test
    void calculeEtRecalculeLesBulletinsDeNovembre2026() {
        AppConfig config = AppConfig.creer(dossier.resolve("paie.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");

            ResultatCalculDto premier = config.paieService().calculerPeriode(periodeId, session);
            assertThat(premier.bulletins()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(premier.etat().totalBrut()).isPositive();
            assertThat(premier.etat().totalRetenues()).isPositive();
            assertThat(premier.etat().totalNet()).isPositive();
            assertThat(premier.etat().totalCoutEmployeur())
                    .isGreaterThan(premier.etat().totalNet());

            ResultatCalculDto second = config.paieService().calculerPeriode(periodeId, session);
            assertThat(second.bulletins()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(second.etat()).isEqualTo(premier.etat());
            assertThat(config.paieService().bulletinsPeriode(periodeId, session))
                    .hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(config.paieService().etatPeriode(periodeId, session).nombreBulletins())
                    .isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
        } finally {
            config.fermer();
        }
    }

    @Test
    void calculeAvecUnContratClotureMaisEnVigueurALaDateDeLaPeriode() {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-historique.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");

            JdbcEmployeRepository employes = new JdbcEmployeRepository(config.database());
            JdbcContratRepository contrats = new JdbcContratRepository(config.database());
            Employe employe = employes.findByMatricule("MAT-0001").orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe");
            Contrat actif = contrats.findActif(employeId).orElseThrow();
            contrats.cloturer(Objects.requireNonNull(actif.id(), "Identifiant contrat"), periode.dateFin());

            assertThat(contrats.findActif(employeId)).isEmpty();
            assertThat(contrats.findEnVigueurPour(employeId, periode.dateFin())).isPresent();

            ResultatCalculDto resultat = config.paieService().calculerPeriode(periodeId, session);
            assertThat(resultat.bulletins()).hasSize(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(resultat.bulletins()).extracting(BulletinDto::matricule).contains("MAT-0001");
        } finally {
            config.fermer();
        }
    }

    @Test
    void uneRevocationExternePendantLeCalculAnnuleLesBulletinsEtLeStatut() throws Exception {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-revocation.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(config.database());
            Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
            long adminId = Objects.requireNonNull(admin.id(), "Identifiant admin");
            Session session = new Session(admin, Instant.now());
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            JdbcBulletinRepository bulletins = new JdbcBulletinRepository(config.database());
            List<Long> bulletinsAvant = bulletins.findByPeriode(periodeId).stream()
                    .map(Bulletin::id)
                    .toList();
            StatutPeriode statutAvant = new JdbcPeriodePaieRepository(config.database())
                    .findById(periodeId)
                    .orElseThrow()
                    .statut();

            CountDownLatch avantTransaction = new CountDownLatch(1);
            CountDownLatch revocationTerminee = new CountDownLatch(1);
            GestionnaireTransaction transactions = new GestionnaireTransaction() {
                @Override
                public <T> T executer(Supplier<T> action) {
                    avantTransaction.countDown();
                    attendre(revocationTerminee);
                    return config.database().executer(action);
                }
            };
            PaieService paieService = new PaieService(
                    new JdbcPeriodePaieRepository(config.database()),
                    config.periodePaieService(),
                    new JdbcEmployeRepository(config.database()),
                    new JdbcContratRepository(config.database()),
                    new JdbcElementPaieRepository(config.database()),
                    bulletins,
                    new JdbcReferentielRepository(config.database()),
                    new MoteurPaieStandard(),
                    transactions);

            ExecutorService executeur = Executors.newSingleThreadExecutor();
            try (executeur) {
                Future<?> revocation = executeur.submit(() -> {
                    try {
                        attendre(avantTransaction);
                        new JdbcUtilisateurRepository(
                                        new Database(config.database().fichier()))
                                .changerActivation(adminId, false);
                    } finally {
                        revocationTerminee.countDown();
                    }
                });

                assertThatThrownBy(() -> paieService.calculerPeriode(periodeId, session))
                        .isInstanceOf(AccesRefuseException.class)
                        .hasMessageContaining("desactive");
                revocation.get(10, TimeUnit.SECONDS);
            }

            assertThat(bulletins.findByPeriode(periodeId).stream()
                            .map(Bulletin::id)
                            .toList())
                    .containsExactlyElementsOf(bulletinsAvant);
            assertThat(new JdbcPeriodePaieRepository(config.database())
                            .findById(periodeId)
                            .orElseThrow()
                            .statut())
                    .isEqualTo(statutAvant);
            assertThat(utilisateurs.findById(adminId).orElseThrow().actif()).isFalse();
            assertThat(new JdbcJournalAuditRepository(config.database())
                            .rechercher(FiltreJournalAudit.tous()).stream()
                                    .map(JournalAudit::action)
                                    .filter(action -> action.equals(SessionService.ACTION_SESSION_REFUSEE))
                                    .toList())
                    .hasSize(1);
        } finally {
            config.fermer();
        }
    }

    private static void attendre(CountDownLatch verrou) {
        try {
            if (!verrou.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Delai d'attente depasse.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Attente interrompue.", ex);
        }
    }

    @Test
    void signaleLaProgressionEtRefuseUnEmployeActifSansContrat() {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-progression.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            List<ProgressionCalculDto> progressions = new ArrayList<>();

            config.paieService().calculerPeriode(periodeId, session, progressions::add, null);

            assertThat(progressions).isNotEmpty();
            assertThat(progressions.getFirst().etape()).isEqualTo("Vérification de la période");
            assertThat(progressions.getLast().etape()).isEqualTo("Finalisation de la paie");
            assertThat(progressions.getLast().traites()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);
            assertThat(progressions.getLast().total()).isEqualTo(DemoDataSeeder.NOMBRE_EMPLOYES_ACTIFS);

            Employe employe = new JdbcEmployeRepository(config.database())
                    .findByMatricule("MAT-0042")
                    .orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe");
            config.contratService().cloturer(employeId, LocalDate.of(2026, 10, 31), session);

            assertThatThrownBy(() -> config.paieService().calculerPeriode(periodeId, session))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("MAT-0042");
        } finally {
            config.fermer();
        }
    }

    @Test
    void uneAnnulationCooperativeNeRemplaceNiBulletinNiStatut() {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-annulation.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            JdbcBulletinRepository bulletins = new JdbcBulletinRepository(config.database());
            List<Long> avant = bulletins.findByPeriode(periodeId).stream()
                    .map(Bulletin::id)
                    .toList();
            AtomicInteger appels = new AtomicInteger();

            assertThatThrownBy(() -> config.paieService()
                            .calculerPeriode(periodeId, session, progression -> {}, () -> appels.incrementAndGet() > 3))
                    .isInstanceOf(CancellationException.class)
                    .hasMessageContaining("annule");

            assertThat(bulletins.findByPeriode(periodeId).stream()
                            .map(Bulletin::id)
                            .toList())
                    .containsExactlyElementsOf(avant);
            assertThat(new JdbcPeriodePaieRepository(config.database())
                            .findById(periodeId)
                            .orElseThrow()
                            .statut())
                    .isEqualTo(StatutPeriode.CALCULEE);
        } finally {
            config.fermer();
        }
    }

    @Test
    void sansDemoLaBaseNeContientAucunEmploye() {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-sans-demo.db"), false, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            assertThat(config.employeService().listerActifs(session)).isEmpty();
            assertThat(new JdbcPeriodePaieRepository(config.database()).findAll())
                    .isEmpty();
        } finally {
            config.fermer();
        }
    }
}
