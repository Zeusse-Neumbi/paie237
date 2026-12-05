package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.config.AppConfig;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie que le bandeau de demonstration vient du marqueur persiste en base. */
class ParametreApplicationServiceTest {

    @TempDir
    Path dossier;

    @Test
    void detecteLaFixtureDeDemonstrationPersistee() {
        AppConfig config = AppConfig.creer(dossier.resolve("demo.db"), true);
        try {
            assertThat(config.parametreApplicationService().modeDemonstration()).isTrue();
        } finally {
            config.fermer();
        }
    }

    @Test
    void aucuneFixtureSansDemo() {
        AppConfig config = AppConfig.creer(dossier.resolve("production.db"), false);
        try {
            assertThat(config.parametreApplicationService().modeDemonstration()).isFalse();
        } finally {
            config.fermer();
        }
    }

    @Test
    void leMarqueurResteDetecteQuandLaBaseDemoEstReouverteSansVariable() {
        Path base = dossier.resolve("demo-reouverte.db");
        AppConfig demo = AppConfig.creer(base, true);
        demo.fermer();
        AppConfig reouverte = AppConfig.creer(base, false);
        try {
            assertThat(reouverte.parametreApplicationService().modeDemonstration())
                    .isTrue();
        } finally {
            reouverte.fermer();
        }
    }
}
