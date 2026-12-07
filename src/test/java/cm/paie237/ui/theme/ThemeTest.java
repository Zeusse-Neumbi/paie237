package cm.paie237.ui.theme;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
                .contains("-cp-border-strong: #7A8CA3;")
                .contains("-cp-muted: #5B6B80;")
                .contains("-cp-muted-light: #64748B;")
                .contains("-cp-danger: #B91C1C;")
                .contains("-cp-focus: #0B2447;")
                .contains("-cp-focus-on-dark: #F28C28;");
        assertThat(compter(tokens, "-cp-navy:")).isEqualTo(1);
        assertThat(base).doesNotContainPattern("#[0-9A-Fa-f]{6}");
        assertThat(composants).doesNotContainPattern("#[0-9A-Fa-f]{6}");
    }

    @Test
    void lesCouleursDeTexteEtDeComposantRespectentLesSeuilsDeContraste() throws IOException {
        Map<String, String> tokens = tokensCouleur();

        verifierContraste(tokens, "-cp-text", "-cp-surface", 4.5);
        verifierContraste(tokens, "-cp-muted", "-cp-surface", 4.5);
        verifierContraste(tokens, "-cp-muted", "-cp-page", 4.5);
        verifierContraste(tokens, "-cp-muted", "-cp-surface-alt", 4.5);
        verifierContraste(tokens, "-cp-muted-light", "-cp-surface", 4.5);
        verifierContraste(tokens, "-cp-text", "-cp-orange", 4.5);
        verifierContraste(tokens, "-cp-surface", "-cp-navy", 4.5);
        verifierContraste(tokens, "-cp-focus", "-cp-surface", 3.0);
        verifierContraste(tokens, "-cp-focus", "-cp-page", 3.0);
        verifierContraste(tokens, "-cp-focus", "-cp-orange", 3.0);
        verifierContraste(tokens, "-cp-focus-on-dark", "-cp-navy", 3.0);
        verifierContraste(tokens, "-cp-border-strong", "-cp-surface", 3.0);
        verifierContraste(tokens, "-cp-border-strong", "-cp-page", 3.0);
    }

    @Test
    void leFocusDeLaNavigationActiveEstVisibleSurOrange() throws IOException {
        String composants = lire("/cm/paie237/ui/theme/components.css").replaceAll("\\s+", " ");

        assertThat(composants)
                .contains(".nav-item:focused { -fx-border-color: -cp-focus-on-dark;")
                .contains(".nav-item-actif:focused { -fx-border-color: -cp-navy;");
        assertThat(composants.indexOf(".nav-item-actif:focused"))
                .as("la regle active doit suivre la regle generique pour gagner la cascade")
                .isGreaterThan(composants.indexOf(".nav-item:focused"));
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

    private static Map<String, String> tokensCouleur() throws IOException {
        String tokens = lire("/cm/paie237/ui/theme/tokens.css");
        Matcher matcher = Pattern.compile("(-cp-[a-z0-9-]+)\\s*:\\s*(#[0-9A-Fa-f]{6})\\s*;")
                .matcher(tokens);
        Map<String, String> couleurs = new LinkedHashMap<>();
        while (matcher.find()) {
            couleurs.put(matcher.group(1), matcher.group(2));
        }
        return couleurs;
    }

    private static void verifierContraste(
            Map<String, String> tokens, String avantToken, String arriereToken, double seuil) {
        String avant = Objects.requireNonNull(tokens.get(avantToken), avantToken);
        String arriere = Objects.requireNonNull(tokens.get(arriereToken), arriereToken);
        double ratio = contraste(avant, arriere);
        assertThat(ratio)
                .as("%s (%s) sur %s (%s)", avantToken, avant, arriereToken, arriere)
                .isGreaterThanOrEqualTo(seuil);
    }

    private static double contraste(String avant, String arriere) {
        double clair = Math.max(luminance(avant), luminance(arriere));
        double sombre = Math.min(luminance(avant), luminance(arriere));
        return (clair + 0.05) / (sombre + 0.05);
    }

    private static double luminance(String hex) {
        String valeur = hex.startsWith("#") ? hex.substring(1) : hex;
        double rouge = composante(valeur.substring(0, 2));
        double vert = composante(valeur.substring(2, 4));
        double bleu = composante(valeur.substring(4, 6));
        return 0.2126 * rouge + 0.7152 * vert + 0.0722 * bleu;
    }

    private static double composante(String hex) {
        double canal = Integer.parseInt(hex, 16) / 255.0;
        return canal <= 0.03928 ? canal / 12.92 : Math.pow((canal + 0.055) / 1.055, 2.4);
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
