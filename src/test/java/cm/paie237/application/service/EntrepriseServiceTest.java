package cm.paie237.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import cm.paie237.application.dto.EntrepriseDto;
import cm.paie237.config.AppConfig;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Test de lecture de l'employeur affiche dans le shell. */
class EntrepriseServiceTest {

    @TempDir
    Path dossier;

    @Test
    void chargeLEntrepriseConfigureeParLeSeeder() {
        AppConfig config = AppConfig.creer(dossier.resolve("entreprise.db"), false);
        try {
            EntrepriseDto entreprise = config.entrepriseService().charger().orElseThrow();

            assertThat(entreprise.nom()).isEqualTo("PAIE 237 SARL");
            assertThat(entreprise.ville()).isEqualTo("Douala");
        } finally {
            config.fermer();
        }
    }
}
