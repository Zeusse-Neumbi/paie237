package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.security.Session;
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
        AppConfig config = AppConfig.creer(dossier.resolve("paie.db"), true);
        try {
            Session session = config.authentificationService().connecter("admin", "Admin@237");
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
}
