package cm.paie237.ui.controller;

import cm.paie237.application.service.AuthentificationService;
import cm.paie237.domain.exception.AuthentificationException;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Navigation;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import java.util.Objects;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Controleur de l'ecran de connexion. */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class LoginController {

    private static final Logger LOG = LoggerFactory.getLogger(LoginController.class);

    private final Navigation navigation;
    private final AuthentificationService authentificationService;
    private final @Nullable String messageInitial;

    @FXML
    private TextField loginField;

    @FXML
    private Label identifiantLabel;

    @FXML
    private PasswordField motDePasseField;

    @FXML
    private TextField motDePasseVisibleField;

    @FXML
    private Label motDePasseLabel;

    @FXML
    private Button afficherMotDePasseButton;

    @FXML
    private HBox errorBanner;

    @FXML
    private Label messageLabel;

    @FXML
    private Button connexionButton;

    private boolean chargementEnCours;

    public LoginController(Navigation navigation, AuthentificationService authentificationService) {
        this(navigation, authentificationService, null);
    }

    /**
     * Cree le controleur avec un message affiche des l'ouverture, par exemple pour une
     * session expiree ou une restauration de base.
     *
     * @param navigation navigation de l'application
     * @param authentificationService service de connexion
     * @param messageInitial message affiche dans le bandeau, ou {@code null}
     */
    public LoginController(
            Navigation navigation, AuthentificationService authentificationService, @Nullable String messageInitial) {
        this.navigation = navigation;
        this.authentificationService = authentificationService;
        this.messageInitial = messageInitial;
    }

    @FXML
    private void initialize() {
        errorBanner.getChildren().add(0, new Icon(IconName.ALERTE_CERCLE, 18));
        afficherMotDePasseButton.setGraphic(new Icon(IconName.OEIL, 18));
        loginField.setOnAction(evenement -> onConnexion());
        motDePasseField.setOnAction(evenement -> onConnexion());
        motDePasseVisibleField.setOnAction(evenement -> onConnexion());
        loginField.setAccessibleText("Identifiant");
        identifiantLabel.setLabelFor(loginField);
        motDePasseField.setAccessibleText("Mot de passe");
        motDePasseVisibleField.setAccessibleText("Mot de passe");
        motDePasseLabel.setLabelFor(motDePasseField);
        masquerErreur();
        masquerMotDePasse();
        if (messageInitial != null && !messageInitial.isBlank()) {
            afficherMessage(messageInitial, false);
        }
        Platform.runLater(loginField::requestFocus);
    }

    @FXML
    private void onConnexion() {
        if (chargementEnCours) {
            return;
        }
        masquerErreur();
        demarrerChargement(true);
        String login = loginField.getText();
        String motDePasse = motDePasseSaisi();

        Task<Session> tache = new Task<>() {
            @Override
            protected Session call() {
                return authentificationService.connecter(login, motDePasse);
            }
        };
        tache.setOnSucceeded(evenement -> {
            try {
                navigation.afficherShell(tache.getValue());
            } catch (RuntimeException ex) {
                LOG.error("Ouverture du shell impossible", ex);
                demarrerChargement(false);
                afficherErreur("L'espace de travail n'a pas pu etre ouvert. Consultez le journal de l'application.");
                effacerMotDePasse();
            }
        });
        tache.setOnFailed(evenement -> {
            demarrerChargement(false);
            Throwable erreur = tache.getException();
            if (erreur instanceof AuthentificationException authentification) {
                afficherErreur(Objects.requireNonNullElse(authentification.getMessage(), "Identifiants invalides."));
            } else {
                LOG.error("Connexion impossible", erreur);
                afficherErreur("Une erreur est survenue. Consultez le journal de l'application.");
            }
            effacerMotDePasse();
        });
        Thread fil = new Thread(tache, "connexion-paie237");
        fil.setDaemon(true);
        fil.start();
    }

    @FXML
    private void onAfficherMotDePasse() {
        if (motDePasseVisibleField.isVisible()) {
            motDePasseField.setText(motDePasseVisibleField.getText());
            motDePasseVisibleField.setVisible(false);
            motDePasseVisibleField.setManaged(false);
            motDePasseField.setVisible(true);
            motDePasseField.setManaged(true);
            motDePasseLabel.setLabelFor(motDePasseField);
            afficherMotDePasseButton.setGraphic(new Icon(IconName.OEIL, 18));
            afficherMotDePasseButton.setAccessibleText("Afficher le mot de passe");
            motDePasseField.requestFocus();
            motDePasseField.positionCaret(motDePasseField.getText().length());
        } else {
            motDePasseVisibleField.setText(motDePasseField.getText());
            motDePasseField.setVisible(false);
            motDePasseField.setManaged(false);
            motDePasseVisibleField.setVisible(true);
            motDePasseVisibleField.setManaged(true);
            motDePasseLabel.setLabelFor(motDePasseVisibleField);
            afficherMotDePasseButton.setGraphic(new Icon(IconName.OEIL_BARRE, 18));
            afficherMotDePasseButton.setAccessibleText("Masquer le mot de passe");
            motDePasseVisibleField.requestFocus();
            motDePasseVisibleField.positionCaret(
                    motDePasseVisibleField.getText().length());
        }
    }

    private String motDePasseSaisi() {
        return motDePasseVisibleField.isVisible() ? motDePasseVisibleField.getText() : motDePasseField.getText();
    }

    private void effacerMotDePasse() {
        motDePasseField.clear();
        motDePasseVisibleField.clear();
        if (motDePasseVisibleField.isVisible()) {
            motDePasseVisibleField.requestFocus();
        } else {
            motDePasseField.requestFocus();
        }
    }

    private void demarrerChargement(boolean actif) {
        chargementEnCours = actif;
        connexionButton.setDisable(actif);
        loginField.setDisable(actif);
        motDePasseField.setDisable(actif);
        motDePasseVisibleField.setDisable(actif);
        afficherMotDePasseButton.setDisable(actif);
        if (actif) {
            ProgressIndicator indicateur = new ProgressIndicator();
            indicateur.setMinSize(16, 16);
            indicateur.setPrefSize(16, 16);
            indicateur.setMaxSize(16, 16);
            connexionButton.setGraphic(indicateur);
            connexionButton.setText("Connexion en cours...");
        } else {
            connexionButton.setGraphic(null);
            connexionButton.setText("Se connecter");
        }
    }

    private void afficherErreur(String message) {
        afficherMessage(message, true);
    }

    private void afficherMessage(String message, boolean erreur) {
        errorBanner.getChildren().set(0, new Icon(erreur ? IconName.ALERTE_CERCLE : IconName.INFO, 18));
        errorBanner.getStyleClass().setAll("banner", erreur ? "banner-danger" : "banner-info");
        messageLabel.setText(message);
        errorBanner.setVisible(true);
        errorBanner.setManaged(true);
    }

    private void masquerErreur() {
        messageLabel.setText("");
        errorBanner.setVisible(false);
        errorBanner.setManaged(false);
    }

    private void masquerMotDePasse() {
        motDePasseVisibleField.setVisible(false);
        motDePasseVisibleField.setManaged(false);
        motDePasseField.setVisible(true);
        motDePasseField.setManaged(true);
    }
}
