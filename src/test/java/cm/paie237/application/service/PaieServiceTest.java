package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.calculation.MoteurPaie;
import cm.paie237.domain.calculation.MoteurPaieStandard;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.model.Utilisateur;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.DemoDataSeeder;
import cm.paie237.infrastructure.persistence.jdbc.JdbcBulletinRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcElementPaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcPeriodePaieRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcReferentielRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcUtilisateurRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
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
    void uneRevocationPendantLeCalculAnnuleLesBulletinsEtLeStatut() {
        AppConfig config =
                AppConfig.creer(dossier.resolve("paie-revocation.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = new JdbcPeriodePaieRepository(config.database())
                    .findByAnneeMois(2026, 11)
                    .orElseThrow();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");
            JdbcUtilisateurRepository utilisateurs = new JdbcUtilisateurRepository(config.database());
            Utilisateur admin = utilisateurs.findByLogin("admin").orElseThrow();
            long adminId = Objects.requireNonNull(admin.id(), "Identifiant admin");
            List<Long> bulletinsAvant = config.paieService().bulletinsPeriode(periodeId, session).stream()
                    .map(BulletinDto::id)
                    .toList();
            StatutPeriode statutAvant =
                    config.periodePaieService().trouver(periodeId, session).statut();

            AtomicBoolean revoque = new AtomicBoolean();
            MoteurPaie moteurQuiRevoque = contexte -> {
                if (revoque.compareAndSet(false, true)) {
                    utilisateurs.changerActivation(adminId, false);
                }
                return new MoteurPaieStandard().calculer(contexte);
            };
            PaieService paieService = new PaieService(
                    new JdbcPeriodePaieRepository(config.database()),
                    config.periodePaieService(),
                    new JdbcEmployeRepository(config.database()),
                    new JdbcContratRepository(config.database()),
                    new JdbcElementPaieRepository(config.database()),
                    new JdbcBulletinRepository(config.database()),
                    new JdbcReferentielRepository(config.database()),
                    moteurQuiRevoque,
                    config.database());

            assertThatThrownBy(() -> paieService.calculerPeriode(periodeId, session))
                    .isInstanceOf(AccesRefuseException.class)
                    .hasMessageContaining("desactive");

            assertThat(paieService.bulletinsPeriode(periodeId, session).stream()
                            .map(BulletinDto::id)
                            .toList())
                    .containsExactlyElementsOf(bulletinsAvant);
            assertThat(config.periodePaieService().trouver(periodeId, session).statut())
                    .isEqualTo(statutAvant);
            assertThat(utilisateurs.findById(adminId).orElseThrow().actif()).isTrue();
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
