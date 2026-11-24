package cm.paie237.ui;

import cm.paie237.config.AppConfig;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.controller.DashboardController;
import cm.paie237.ui.controller.LoginController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

/** Navigation entre les ecrans et chargement des ressources FXML/CSS. */
public final class Navigation {

    private static final String CSS = "/cm/paie237/ui/view/paie237.css";

    private final Stage stage;
    private final AppConfig config;

    public Navigation(Stage stage, AppConfig config) {
        this.stage = stage;
        this.config = config;
        stage.setTitle("PAIE 237 - Gestion de la paie");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
    }

    public void afficherConnexion() {
        LoginController controleur = new LoginController(this, config.authentificationService());
        Parent racine = charger("/cm/paie237/ui/view/login.fxml", controleur);
        afficher(racine, 1280, 800);
    }

    public void afficherTableauDeBord(Session session) {
        DashboardController controleur = new DashboardController(
                this,
                session,
                config.authentificationService(),
                config.employeService(),
                config.paieService(),
                config.periodePaieService()
        );
        Parent racine = charger("/cm/paie237/ui/view/dashboard.fxml", controleur);
        afficher(racine, 1280, 800);
    }

    public void afficherInfo(String titre, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle("PAIE 237");
        alert.setHeaderText(titre);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public void afficherErreur(String titre, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle("PAIE 237");
        alert.setHeaderText(titre);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public Stage stage() {
        return stage;
    }

    private Parent charger(String chemin, Object controleur) {
        URL ressource = Objects.requireNonNull(getClass().getResource(chemin),
                "Ressource FXML introuvable : " + chemin);
        FXMLLoader loader = new FXMLLoader(ressource);
        loader.setControllerFactory(type -> controleur);
        try {
            return loader.load();
        } catch (IOException ex) {
            throw new IllegalStateException("Chargement FXML impossible : " + chemin, ex);
        }
    }

    private void afficher(Parent racine, double largeur, double hauteur) {
        Scene scene = new Scene(racine, largeur, hauteur);
        URL css = Objects.requireNonNull(getClass().getResource(CSS),
                "Feuille de style introuvable : " + CSS);
        scene.getStylesheets().add(css.toExternalForm());
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }
}
