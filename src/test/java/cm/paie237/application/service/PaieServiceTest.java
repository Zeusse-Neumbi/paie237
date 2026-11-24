package cm.paie237.application.service;

import cm.paie237.application.dto.ResultatCalculDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.model.PeriodePaie;
import cm.paie237.domain.security.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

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

            ResultatCalculDto premier = config.paieService().calculerPeriode(periode.id(), session);
            assertThat(premier.bulletins()).hasSize(3);
            assertThat(premier.etat().totalNet()).isPositive();
            assertThat(premier.etat().totalCoutEmployeur()).isPositive();

            ResultatCalculDto second = config.paieService().calculerPeriode(periode.id(), session);
            assertThat(second.bulletins()).hasSize(3);
            assertThat(config.paieService().bulletinsPeriode(periode.id())).hasSize(3);
            assertThat(config.paieService().etatPeriode(periode.id()).nombreBulletins())
                    .isEqualTo(3);
        } finally {
            config.fermer();
        }
    }
}
