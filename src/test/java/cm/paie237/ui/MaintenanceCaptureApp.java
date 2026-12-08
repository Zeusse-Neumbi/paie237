package cm.paie237.ui;

import cm.paie237.config.AppConfig;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.controller.ShellController;
import cm.paie237.ui.theme.Theme;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;

/**
 * Capture de revue de l'ecran Maintenance, hors tests automatises.
 *
 * <p>Ouvre le vrai shell sur une base de demonstration temporaire, navigue vers la
 * route Maintenance et capture les tailles 1440x1024 et 1280x800, puis l'etat refuse
 * d'un compte comptable. Aucune capture n'est versionnee.</p>
 */
public final class MaintenanceCaptureApp extends Application {

    private static final String SHELL_FXML = "/cm/paie237/ui/view/shell.fxml";
    private static final String ADMIN_PASSWORD = motDePasse("Cap");
    private static final String COMPTABLE_PASSWORD = motDePasse("Cpt");

    @SuppressWarnings("NullAway.Init")
    private AppConfig config;

    @SuppressWarnings("NullAway.Init")
    private Navigation navigation;

    @SuppressWarnings("NullAway.Init")
    private File dossierSortie;

    @SuppressWarnings("NullAway.Init")
    private Stage stage;

    private int indexCapture;
    private List<Capture> captures = List.of();
    private List<Session> sessions = List.of();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Path base = Path.of(System.getProperty("java.io.tmpdir"), "paie237-capture", "maintenance.db");
        try {
            Path parent = Objects.requireNonNull(base.getParent(), "dossier de capture");
            Files.createDirectories(parent);
            Files.deleteIfExists(base);
            Files.deleteIfExists(Path.of(base + "-wal"));
            Files.deleteIfExists(Path.of(base + "-shm"));
            Files.deleteIfExists(Path.of(base + ".lock"));
        } catch (IOException ex) {
            throw new IllegalStateException("Preparation de la base de capture impossible.", ex);
        }

        config = AppConfig.creer(base, true, ADMIN_PASSWORD, COMPTABLE_PASSWORD);
        Session admin = Objects.requireNonNull(
                config.authentificationService().connecter("admin", ADMIN_PASSWORD),
                "session administrateur de capture");
        Session comptable = Objects.requireNonNull(
                config.authentificationService().connecter("comptable", COMPTABLE_PASSWORD),
                "session comptable de capture");
        sessions = List.of(admin, admin, comptable);
        navigation = new Navigation(stage, config);

        String sortie = "target/ui-snapshots";
        for (String argument : getParameters().getRaw()) {
            if (argument.startsWith("--sortie=")) {
                sortie = argument.substring("--sortie=".length());
            }
        }
        dossierSortie = new File(sortie);
        if (!dossierSortie.isDirectory() && !dossierSortie.mkdirs()) {
            throw new IllegalStateException("Dossier de captures impossible : " + dossierSortie);
        }

        captures = List.of(
                new Capture(1440, 1024, "maintenance-1440x1024.png", 0),
                new Capture(1280, 800, "maintenance-1280x800.png", 1),
                new Capture(1440, 1024, "maintenance-comptable-1440x1024.png", 2));
        capturerSuivante();
    }

    private void capturerSuivante() {
        if (indexCapture >= captures.size()) {
            stage.close();
            config.fermer();
            System.out.println("MAINTENANCE_SNAPSHOTS_OK");
            Platform.exit();
            return;
        }
        Capture capture = captures.get(indexCapture);
        Session session = sessions.get(capture.indexSession());
        Parent racine = chargerShell(session);
        Scene scene = new Scene(racine, capture.largeur(), capture.hauteur());
        Theme.appliquer(scene);
        racine.applyCss();
        racine.layout();

        Platform.runLater(() -> {
            Optional<Button> maintenance = trouverBouton(racine, bouton -> "Maintenance".equals(bouton.getText()));
            if (maintenance.isEmpty()) {
                throw new IllegalStateException("Entree de navigation Maintenance introuvable.");
            }
            maintenance.get().fire();
            PauseTransition chargement = new PauseTransition(Duration.millis(1800));
            chargement.setOnFinished(evenement -> {
                racine.applyCss();
                racine.layout();
                WritableImage image = scene.snapshot(null);
                ecrirePng(image, new File(dossierSortie, capture.nom()));
                indexCapture++;
                capturerSuivante();
            });
            chargement.play();
        });
    }

    private Parent chargerShell(Session session) {
        ShellController controleur = new ShellController(navigation, session, config);
        return navigation.chargerVue(SHELL_FXML, controleur);
    }

    private static String motDePasse(String prefixe) {
        return prefixe + "-" + UUID.randomUUID() + "!A9a";
    }

    private static Optional<Button> trouverBouton(Parent racine, Predicate<Button> predicat) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        return noeuds.stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(predicat)
                .findFirst();
    }

    private static void collecter(Node noeud, List<Node> resultat) {
        resultat.add(noeud);
        if (noeud instanceof Parent parent) {
            for (Node enfant : parent.getChildrenUnmodifiable()) {
                collecter(enfant, resultat);
            }
        }
    }

    private static void ecrirePng(WritableImage image, File fichier) {
        int largeur = (int) image.getWidth();
        int hauteur = (int) image.getHeight();
        BufferedImage tampon = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
        PixelReader lecteur = image.getPixelReader();
        for (int y = 0; y < hauteur; y++) {
            for (int x = 0; x < largeur; x++) {
                tampon.setRGB(x, y, lecteur.getArgb(x, y));
            }
        }
        try {
            ImageIO.write(tampon, "png", fichier);
        } catch (IOException ex) {
            throw new IllegalStateException("Ecriture de la capture impossible : " + fichier, ex);
        }
    }

    private record Capture(int largeur, int hauteur, String nom, int indexSession) {}
}
