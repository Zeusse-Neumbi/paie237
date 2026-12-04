package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.model.Contrat;
import cm.paie237.domain.model.Employe;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.security.Session;
import cm.paie237.infrastructure.persistence.jdbc.JdbcContratRepository;
import cm.paie237.infrastructure.persistence.jdbc.JdbcEmployeRepository;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test d'integration de la chaine service + SQLite + moteur. */
class PaieServiceTest {

    @TempDir
    Path dossier;

    @Test
    void calculeEtRecalculeLesTroisBulletinsDeDemonstration() {
        AppConfig config = AppConfig.creer(dossier.resolve("paie.db"), true, "Admin@237!2026", "Comptable@237!2026");
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237!2026");
            PeriodePaie periode = config.periodePaieService().courante();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");

            ResultatCalculDto premier = config.paieService().calculerPeriode(periodeId, session);
            assertThat(premier.bulletins()).hasSize(3);
            assertThat(premier.etat().totalNet()).isPositive();
            assertThat(premier.etat().totalCoutEmployeur()).isPositive();

            ResultatCalculDto second = config.paieService().calculerPeriode(periodeId, session);
            assertThat(second.bulletins()).hasSize(3);
            assertThat(config.paieService().bulletinsPeriode(periodeId)).hasSize(3);
            assertThat(config.paieService().etatPeriode(periodeId).nombreBulletins())
                    .isEqualTo(3);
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
            PeriodePaie periode = config.periodePaieService().courante();
            long periodeId = Objects.requireNonNull(periode.id(), "Identifiant periode");

            JdbcEmployeRepository employes = new JdbcEmployeRepository(config.database());
            JdbcContratRepository contrats = new JdbcContratRepository(config.database());
            Employe employe = employes.findByMatricule("MAT-001").orElseThrow();
            long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe");
            Contrat actif = contrats.findActif(employeId).orElseThrow();
            contrats.cloturer(Objects.requireNonNull(actif.id(), "Identifiant contrat"), periode.dateFin());

            assertThat(contrats.findActif(employeId)).isEmpty();
            assertThat(contrats.findEnVigueurPour(employeId, periode.dateFin())).isPresent();

            ResultatCalculDto resultat = config.paieService().calculerPeriode(periodeId, session);
            assertThat(resultat.bulletins()).hasSize(3);
            assertThat(resultat.bulletins())
                    .extracting(BulletinDto::matricule)
                    .containsExactlyInAnyOrder("MAT-001", "MAT-002", "MAT-003");
        } finally {
            config.fermer();
        }
    }
}
