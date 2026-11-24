package cm.paie237;

import cm.paie237.config.AppConfig;
import cm.paie237.ui.Navigation;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Application desktop PAIE 237. */
public final class Paie237Application extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(Paie237Application.class);

    private AppConfig config;

    @Override
    public void start(Stage stage) {
        try {
            config = AppConfig.creer();
            Navigation navigation = new Navigation(stage, config);
            navigation.afficherConnexion();
        } catch (RuntimeException ex) {
            LOG.error("Demarrage impossible", ex);
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("PAIE 237");
            alert.setHeaderText("Demarrage impossible");
            alert.setContentText("La base de donnees ou l'interface n'a pas pu etre initialisee.\n"
                    + ex.getMessage());
            alert.showAndWait();
            Platform.exit();
        }
    }

    @Override
    public void stop() {
        if (config != null) {
            config.fermer();
        }
    }
}
