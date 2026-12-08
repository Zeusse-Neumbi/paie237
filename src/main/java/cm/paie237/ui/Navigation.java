package cm.paie237.ui;

import cm.paie237.config.AppConfig;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.controller.LoginController;
import cm.paie237.ui.controller.ShellController;
import cm.paie237.ui.theme.Theme;
import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.jspecify.annotations.Nullable;

/**
 * Navigation entre la connexion et le shell, et chargement des ressources FXML.
 *
 * <p>Les controleurs sont injectes avec {@link FXMLLoader#setController(Object)}.
 * Aucun {@code setControllerFactory} n'est utilise : il renverrait le controleur
 * racine pour chaque {@code <fx:include>} et casserait les vues imbriquees. Le shell
 * charge son contenu programmee par programme avec {@link #chargerVue(String, Object)}.</p>
 */
public final class Navigation {

    private static final String LOGIN_FXML = "/cm/paie237/ui/view/login.fxml";
    private static final String SHELL_FXML = "/cm/paie237/ui/view/shell.fxml";
    private static final double LARGEUR_REFERENCE = 1440;
    private static final double HAUTEUR_REFERENCE = 1024;

    private final Stage stage;
    private final AppConfig config;

    public Navigation(Stage stage, AppConfig config) {
        this.stage = stage;
        this.config = config;
        Theme.chargerPolice();
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        stage.setTitle("PAIE 237 - Gestion de la paie");
        stage.setMinWidth(Math.min(1180, ecran.getWidth()));
        stage.setMinHeight(Math.min(720, ecran.getHeight()));
    }

    /** Affiche la connexion. */
    public void afficherConnexion() {
        afficherConnexion(null);
    }

    /**
     * Affiche la connexion avec un message initial, par exemple apres une session
     * expiree ou une restauration de la base.
     *
     * @param message message affiche dans le bandeau de connexion, ou {@code null}
     */
    public void afficherConnexion(@Nullable String message) {
        LoginController controleur = new LoginController(this, config.authentificationService(), message);
        stage.setOnCloseRequest(null);
        afficher(chargerVue(LOGIN_FXML, controleur));
    }

    /** Affiche le shell applicatif pour la session ouverte. */
    public void afficherShell(Session session) {
        ShellController controleur = new ShellController(this, session, config);
        afficher(chargerVue(SHELL_FXML, controleur));
    }

    /**
     * Charge une vue FXML en injectant son controleur avant le chargement.
     *
     * @param chemin chemin classpath de la vue
     * @param controleur controleur de la vue
     * @return racine JavaFX chargee
     */
    public Parent chargerVue(String chemin, Object controleur) {
        URL ressource =
                Objects.requireNonNull(getClass().getResource(chemin), "Ressource FXML introuvable : " + chemin);
        FXMLLoader loader = new FXMLLoader(ressource);
        loader.setController(controleur);
        try {
            return loader.load();
        } catch (IOException ex) {
            throw new IllegalStateException("Chargement FXML impossible : " + chemin, ex);
        }
    }

    public Stage stage() {
        return stage;
    }

    private void afficher(Parent racine) {
        Rectangle2D ecran = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(
                racine, Math.min(LARGEUR_REFERENCE, ecran.getWidth()), Math.min(HAUTEUR_REFERENCE, ecran.getHeight()));
        Theme.appliquer(scene);
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }
}
