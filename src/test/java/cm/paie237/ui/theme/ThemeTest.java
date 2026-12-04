package cm.paie237.ui.theme;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;

/**
 * Verifie que les ressources du design system sont presentes et chargeables.
 *
 * <p>Ces tests ne demarrent pas de toolkit JavaFX : {@code Font.loadFont} lit
 * les fichiers TTF directement et les feuilles sont lues comme du texte.</p>
 */
class ThemeTest {

    @Test
    void laFeuilleApplicationImporteLesTroisFeuillesDuTheme() throws IOException {
        String css = lire(Theme.FEUILLE_APPLICATION);

        assertThat(css)
                .contains("@import \"../theme/tokens.css\";")
                .contains("@import \"../theme/base.css\";")
                .contains("@import \"../theme/components.css\";");
    }

    @Test
    void lesFeuillesDuThemeSontEmballees() {
        assertThat(Theme.FEUILLES_THEME).hasSize(3);
        for (String feuille : Theme.FEUILLES_THEME) {
            assertThat(Theme.class.getResource(feuille)).as(feuille).isNotNull();
        }
    }

    @Test
    void lesTokensSontDefinisUneSeuleFois() throws IOException {
        String tokens = lire("/cm/paie237/ui/theme/tokens.css");
        String base = lire("/cm/paie237/ui/theme/base.css");
        String composants = lire("/cm/paie237/ui/theme/components.css");

        assertThat(tokens)
                .contains("-cp-navy: #0B2447;")
                .contains("-cp-orange: #F28C28;")
                .contains("-cp-orange-hover: #E07B1A;")
                .contains("-cp-page: #F5F7FB;")
                .contains("-cp-danger: #B91C1C;")
                .contains("-cp-focus: #F28C28;");
        assertThat(compter(tokens, "-cp-navy:")).isEqualTo(1);
        assertThat(base).doesNotContainPattern("#[0-9A-Fa-f]{6}");
        assertThat(composants).doesNotContainPattern("#[0-9A-Fa-f]{6}");
    }

    @Test
    void lesComposantsOntLeursClassesCss() throws IOException {
        String composants = lire("/cm/paie237/ui/theme/components.css");

        assertThat(composants)
                .contains(".btn-primary")
                .contains(".btn-secondary")
                .contains(".btn-ghost")
                .contains(".btn-danger")
                .contains(".field")
                .contains(".badge-success")
                .contains(".kpi-card")
                .contains(".nav-item")
                .contains(".app-topbar")
                .contains(".period-selector")
                .contains(".stepper")
                .contains(".modal-card")
                .contains(".form-field")
                .contains(".empty-state")
                .contains(".banner-success")
                .contains(".mini-chart")
                .contains(".money-cell")
                .contains(".badge-cell");
    }

    @Test
    void laPoliceInterSeChargeDepuisLesRessources() {
        Theme.chargerPolice();

        assertThat(Font.getFamilies()).contains(Theme.FAMILLE_POLICE);
        for (String fichier :
                new String[] {"Inter-Regular.ttf", "Inter-Medium.ttf", "Inter-SemiBold.ttf", "Inter-Bold.ttf"}) {
            URL ressource = Theme.ressource("/cm/paie237/ui/fonts/" + fichier);
            try (InputStream flux = ressource.openStream()) {
                assertThat(Font.loadFont(flux, 14)).as(fichier).isNotNull();
            } catch (IOException ex) {
                throw new IllegalStateException("Lecture impossible : " + ressource, ex);
            }
        }
    }

    private static String lire(String chemin) throws IOException {
        URL ressource = Theme.ressource(chemin);
        try (InputStream flux = ressource.openStream()) {
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int compter(String texte, String motif) {
        int total = 0;
        int position = texte.indexOf(motif);
        while (position >= 0) {
            total++;
            position = texte.indexOf(motif, position + motif.length());
        }
        return total;
    }
}
