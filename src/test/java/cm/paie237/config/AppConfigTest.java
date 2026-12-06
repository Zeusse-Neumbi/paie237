package cm.paie237.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.paie237.infrastructure.persistence.DataAccessException;
import cm.paie237.infrastructure.persistence.VerrouInstance;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifie que le jeu de demonstration reste opt-in et l'unicite de l'instance. */
class AppConfigTest {

    @Test
    void refuseUneBaseDejaVerrouilleeParUnAutreProcessusEtLibereALaFermeture(@TempDir Path dossier) throws Exception {
        Path base = dossier.resolve("instance-unique.db");
        Path fichierVerrou = VerrouInstance.fichier(base);
        try (FileChannel canal = FileChannel.open(fichierVerrou, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            FileLock verrou = Objects.requireNonNull(canal.tryLock(), "Verrou de test indisponible.");
            try {
                assertThatThrownBy(() -> AppConfig.creer(base, false))
                        .isInstanceOf(DataAccessException.class)
                        .hasMessageContaining("instance");
            } finally {
                verrou.release();
            }
        }

        AppConfig seconde = AppConfig.creer(base, false);
        try {
            assertThat(seconde.database().fichier())
                    .isEqualTo(base.toAbsolutePath().normalize());
        } finally {
            seconde.fermer();
        }
    }

    @Test
    void partageLeVerrouAvecLesOperationsInternesDeLaMemeInstance(@TempDir Path dossier) throws Exception {
        Path base = dossier.resolve("instance-partagee.db");
        AppConfig config = AppConfig.creer(base, false);
        try (VerrouInstance partage = VerrouInstance.acquerir(base)) {
            assertThat(partage).isNotNull();
            assertThat(config.sauvegardeService()).isNotNull();
        } finally {
            config.fermer();
        }
    }

    @Test
    void laDemoEstDesactiveeParDefaut() {
        assertThat(AppConfig.demoActivee(null)).isFalse();
        assertThat(AppConfig.demoActivee("")).isFalse();
        assertThat(AppConfig.demoActivee("false")).isFalse();
        assertThat(AppConfig.demoActivee("0")).isFalse();
    }

    @Test
    void laDemoEstActiveeUniquementSurTrue() {
        assertThat(AppConfig.demoActivee("true")).isTrue();
        assertThat(AppConfig.demoActivee("TRUE")).isTrue();
    }
}
