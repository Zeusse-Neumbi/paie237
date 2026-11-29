package cm.paie237.ui.controller;

import cm.paie237.application.service.AuthentificationService;
import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Navigation;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Controleur de l'ecran de connexion. */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class LoginController {

    private static final Logger LOG = LoggerFactory.getLogger(LoginController.class);

    private final Navigation navigation;
    private final AuthentificationService authentificationService;

    @FXML
    private TextField loginField;

    @FXML
    private PasswordField motDePasseField;

    @FXML
    private Label messageLabel;

    @FXML
    private Button connexionButton;

    public LoginController(Navigation navigation, AuthentificationService authentificationService) {
        this.navigation = navigation;
        this.authentificationService = authentificationService;
    }

    @FXML
    private void initialize() {
        messageLabel.setText("");
        Platform.runLater(loginField::requestFocus);
    }

    @FXML
    private void onConnexion() {
        messageLabel.setText("");
        connexionButton.setDisable(true);
        try {
            Session session = authentificationService.connecter(loginField.getText(), motDePasseField.getText());
            navigation.afficherTableauDeBord(session);
        } catch (AuthentificationException ex) {
            messageLabel.setText(ex.getMessage());
            motDePasseField.clear();
            motDePasseField.requestFocus();
        } catch (RuntimeException ex) {
            LOG.error("Connexion ou ouverture du tableau de bord impossible", ex);
            messageLabel.setText("Une erreur est survenue. Consultez le journal de l'application.");
        } finally {
            connexionButton.setDisable(false);
        }
    }

    @FXML
    private void onQuitter() {
        Platform.exit();
    }
}
