package cm.paie237.ui.theme;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.List;
import java.util.Objects;
import javafx.scene.Scene;
import javafx.scene.text.Font;

/**
 * Point d'entree unique du design system JavaFX.
 *
 * <p>La police Inter est chargee depuis les ressources embarquees, puis les
 * feuilles de style du theme sont attachees a la scene. Aucun ecran ne doit
 * charger une police ou une couleur par lui-meme.</p>
 */
public final class Theme {

    /** Famille exposee par les fichiers Inter embarques. */
    public static final String FAMILLE_POLICE = "Inter";

    /** Feuille de style de l'application ; elle importe les trois feuilles du theme. */
    public static final String FEUILLE_APPLICATION = "/cm/paie237/ui/view/paie237.css";

    /** Feuilles du design system, dans l'ordre de cascade. */
    public static final List<String> FEUILLES_THEME = List.of(
            "/cm/paie237/ui/theme/tokens.css", "/cm/paie237/ui/theme/base.css", "/cm/paie237/ui/theme/components.css");

    private static final List<String> POLICES =
            List.of("Inter-Regular.ttf", "Inter-Medium.ttf", "Inter-SemiBold.ttf", "Inter-Bold.ttf");

    private static boolean policeChargee;

    private Theme() {}

    /**
     * Charge les quatre graisses Inter utilisees par le design system.
     *
     * <p>L'operation est idempotente et doit preceder la creation de la premiere
     * {@link Scene}. JavaFX ne leve pas d'erreur si une police manque : une
     * ressource absente est donc traitee comme une erreur de packaging.</p>
     */
    public static synchronized void chargerPolice() {
        if (policeChargee) {
            return;
        }
        for (String nom : POLICES) {
            URL ressource = ressource("/cm/paie237/ui/fonts/" + nom);
            try (InputStream flux = ressource.openStream()) {
                Font police = Font.loadFont(flux, 14);
                if (police == null) {
                    throw new IllegalStateException("Police illisible : " + ressource);
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Lecture de la police impossible : " + ressource, ex);
            }
        }
        policeChargee = true;
    }

    /**
     * Branche une scene d'application sur le theme.
     *
     * <p>La feuille {@code paie237.css} importe les trois fichiers du theme ;
     * les ecrans existants n'ont donc pas besoin d'etre modifies.</p>
     *
     * @param scene scene a styler
     */
    public static void appliquer(Scene scene) {
        chargerPolice();
        ajouter(scene, FEUILLE_APPLICATION);
    }

    /**
     * Branche une scene isolee (galerie, apercu) directement sur les trois
     * feuilles du theme.
     *
     * @param scene scene a styler
     */
    public static void appliquerTheme(Scene scene) {
        chargerPolice();
        for (String feuille : FEUILLES_THEME) {
            ajouter(scene, feuille);
        }
    }

    /**
     * Resout une ressource embarquee et echoue clairement si elle manque.
     *
     * @param chemin chemin absolu dans le classpath
     * @return URL non nulle
     */
    public static URL ressource(String chemin) {
        return Objects.requireNonNull(Theme.class.getResource(chemin), "Ressource introuvable : " + chemin);
    }

    private static void ajouter(Scene scene, String feuille) {
        String url = ressource(feuille).toExternalForm();
        if (!scene.getStylesheets().contains(url)) {
            scene.getStylesheets().add(url);
        }
    }
}
