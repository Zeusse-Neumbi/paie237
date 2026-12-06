package cm.paie237.ui;

import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.controller.ShellController;
import cm.paie237.ui.theme.Theme;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;
import javax.imageio.ImageIO;
import org.jspecify.annotations.Nullable;

/**
 * Capture de revue de l'ecran Employes, en dehors des tests automatises.
 *
 * <p>Ouvre le vrai shell sur une base de demonstration temporaire, navigue vers
 * Employes, puis ecrit les captures 1440x1024 et 1280x800, le dossier et la modale.
 * Ne jamais lancer en production : la base est creee sous le dossier temporaire.</p>
 */
public final class EmployesCaptureApp extends Application {

    private static final String SHELL_FXML = "/cm/paie237/ui/view/shell.fxml";
    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";

    @SuppressWarnings("NullAway.Init")
    private AppConfig config;

    @SuppressWarnings("NullAway.Init")
    private Session session;

    @SuppressWarnings("NullAway.Init")
    private Stage stage;

    @SuppressWarnings("NullAway.Init")
    private Navigation navigation;

    @SuppressWarnings("NullAway.Init")
    private File dossierSortie;

    private int indexCapture;
    private List<Capture> captures = List.of();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Path base = Path.of(System.getProperty("java.io.tmpdir"), "paie237-capture", "employes.db");
        try {
            Path parent = Objects.requireNonNull(base.getParent(), "dossier de capture");
            Files.createDirectories(parent);
            Files.deleteIfExists(base);
            Files.deleteIfExists(Path.of(base + "-wal"));
            Files.deleteIfExists(Path.of(base + "-shm"));
        } catch (IOException ex) {
            throw new IllegalStateException("Preparation de la base de capture impossible.", ex);
        }

        config = AppConfig.creer(base, true, ADMIN, COMPTABLE);
        session = Objects.requireNonNull(
                config.authentificationService().connecter("admin", ADMIN), "session de capture");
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
                new Capture(1440, 1024, "employes-1440x1024.png", Action.LISTE),
                new Capture(1280, 800, "employes-1280x800.png", Action.LISTE),
                new Capture(1440, 1024, "employes-dossier-1440x1024.png", Action.DOSSIER),
                new Capture(1440, 1024, "employes-contrats-1440x1024.png", Action.CONTRATS),
                new Capture(1280, 800, "employes-contrats-1280x800.png", Action.CONTRATS),
                new Capture(1440, 1024, "employes-contrat-modale-1440x1024.png", Action.CONTRAT_MODALE),
                new Capture(1280, 800, "employes-contrat-modale-1280x800.png", Action.CONTRAT_MODALE),
                new Capture(1440, 1024, "employes-contrat-cloture-1440x1024.png", Action.CONTRAT_CLOTURE),
                new Capture(1440, 1024, "employes-contrat-enregistre-1440x1024.png", Action.CONTRAT_ENREGISTRE),
                new Capture(1440, 1024, "employes-contrat-cloture-faite-1440x1024.png", Action.CONTRAT_CLOTURE_FAITE),
                new Capture(1440, 1024, "employes-contrat-creation-1440x1024.png", Action.CONTRAT_CREATION),
                new Capture(1440, 1024, "employes-modale-1440x1024.png", Action.MODALE),
                new Capture(1440, 1024, "employes-archivage-1440x1024.png", Action.ARCHIVAGE));
        capturerSuivante();
    }

    private void capturerSuivante() {
        if (indexCapture >= captures.size()) {
            stage.close();
            config.fermer();
            Platform.exit();
            return;
        }
        Capture capture = captures.get(indexCapture);
        Parent racine = chargerShell();
        Scene scene = new Scene(racine, capture.largeur(), capture.hauteur());
        Theme.appliquer(scene);
        racine.applyCss();
        racine.layout();

        Platform.runLater(() -> {
            activerNavigation(racine);
            PauseTransition chargement = new PauseTransition(Duration.millis(1400));
            chargement.setOnFinished(evenement -> {
                racine.applyCss();
                racine.layout();
                switch (capture.action()) {
                    case DOSSIER -> ouvrirDossier(racine);
                    case CONTRATS -> ouvrirDossier(racine);
                    case CONTRAT_MODALE -> ouvrirContrat(racine, "Nouveau contrat");
                    case CONTRAT_CLOTURE -> ouvrirContrat(racine, "Clôturer le contrat");
                    case CONTRAT_ENREGISTRE -> enregistrerContrat(racine);
                    case CONTRAT_CLOTURE_FAITE -> cloturerContrat(racine);
                    case CONTRAT_CREATION -> creerContratSansActif(racine);
                    case MODALE -> ouvrirModale(racine);
                    case ARCHIVAGE -> {
                        ouvrirDossier(racine);
                        PauseTransition ouvertureDossier = new PauseTransition(Duration.millis(300));
                        ouvertureDossier.setOnFinished(evenementDossier -> {
                            racine.applyCss();
                            racine.layout();
                            trouverBoutonTexte(racine, "Archiver").ifPresent(Button::fire);
                        });
                        ouvertureDossier.play();
                    }
                    case LISTE -> {
                        // La liste est deja chargee par la tache applicative.
                    }
                }
                PauseTransition avantCapture = new PauseTransition(Duration.millis(
                        switch (capture.action()) {
                            case ARCHIVAGE -> 900;
                            case CONTRATS, CONTRAT_MODALE, CONTRAT_CLOTURE -> 1200;
                            case CONTRAT_ENREGISTRE, CONTRAT_CLOTURE_FAITE -> 1800;
                            case CONTRAT_CREATION -> 3000;
                            default -> 450;
                        }));
                avantCapture.setOnFinished(evenement2 -> {
                    racine.applyCss();
                    racine.layout();
                    WritableImage image = scene.snapshot(null);
                    ecrirePng(image, new File(dossierSortie, capture.nom()));
                    indexCapture++;
                    capturerSuivante();
                });
                avantCapture.play();
            });
            chargement.play();
        });
    }

    private Parent chargerShell() {
        ShellController controleur = new ShellController(navigation, session, config);
        return navigation.chargerVue(SHELL_FXML, controleur);
    }

    private static void activerNavigation(Parent racine) {
        trouverBouton(racine, bouton -> "Employés".equals(bouton.getAccessibleText()))
                .ifPresent(bouton -> {
                    bouton.fire();
                    bouton.requestFocus();
                });
    }

    private static void ouvrirDossier(Parent racine) {
        trouverBouton(racine, bouton -> {
                    String texte = bouton.getAccessibleText();
                    return texte != null && texte.startsWith("Ouvrir le dossier de");
                })
                .ifPresent(Button::fire);
    }

    private void preparerEmployeSansContrat() {
        List<EmployeDto> candidats = config.employeService().rechercher("MAT-0008", session);
        if (candidats.isEmpty()) {
            return;
        }
        EmployeDto cible = candidats.getFirst();
        Long employeId = cible.id();
        ContratEmployeDto actif = cible.contrat();
        if (employeId == null || actif == null) {
            return;
        }
        LocalDate fin = LocalDate.now(ZoneId.systemDefault()).minusDays(1);
        if (fin.isBefore(actif.dateDebut())) {
            fin = actif.dateDebut();
        }
        config.contratService().cloturer(employeId, fin, session);
    }

    private static void ouvrirModale(Parent racine) {
        trouverBouton(racine, bouton -> "Ajouter un employé".equals(bouton.getAccessibleText()))
                .ifPresent(Button::fire);
    }

    private static void ouvrirContrat(Parent racine, String libelle) {
        ouvrirDossier(racine);
        PauseTransition attente = new PauseTransition(Duration.millis(700));
        attente.setOnFinished(evenement -> {
            racine.applyCss();
            racine.layout();
            trouverBoutonTexte(racine, libelle).ifPresent(Button::fire);
        });
        attente.play();
    }

    private void creerContratSansActif(Parent racine) {
        preparerEmployeSansContrat();
        rechercher(racine, "MAT-0008");
        PauseTransition apresRecherche = new PauseTransition(Duration.millis(700));
        apresRecherche.setOnFinished(evenement -> {
            ouvrirDossier(racine);
            PauseTransition apresDossier = new PauseTransition(Duration.millis(1000));
            apresDossier.setOnFinished(evenementDossier -> {
                racine.applyCss();
                racine.layout();
                trouverBoutonTexte(racine, "Nouveau contrat").ifPresent(Button::fire);
                PauseTransition apresModale = new PauseTransition(Duration.millis(500));
                apresModale.setOnFinished(evenementModale -> {
                    racine.applyCss();
                    racine.layout();
                    trouverChamp(racine, champ -> "350 000".equals(champ.getPromptText()))
                            .ifPresent(champ -> champ.setText("350 000"));
                    trouverBoutonTexte(racine, "Créer le contrat").ifPresent(Button::fire);
                });
                apresModale.play();
            });
            apresDossier.play();
        });
        apresRecherche.play();
    }

    private static void rechercher(Parent racine, String terme) {
        trouverChamp(racine, champ -> {
                    String prompt = champ.getPromptText();
                    return prompt != null && prompt.startsWith("Rechercher");
                })
                .ifPresent(champ -> champ.setText(terme));
    }

    private static void enregistrerContrat(Parent racine) {
        ouvrirContrat(racine, "Nouveau contrat");
        PauseTransition attente = new PauseTransition(Duration.millis(1200));
        attente.setOnFinished(evenement -> {
            racine.applyCss();
            racine.layout();
            trouverBoutonTexte(racine, "Enregistrer le nouveau contrat").ifPresent(Button::fire);
        });
        attente.play();
    }

    private static void cloturerContrat(Parent racine) {
        ouvrirContrat(racine, "Clôturer le contrat");
        PauseTransition attente = new PauseTransition(Duration.millis(1200));
        attente.setOnFinished(evenement -> {
            racine.applyCss();
            racine.layout();
            trouverDernierBoutonTexte(racine, "Clôturer le contrat").ifPresent(Button::fire);
        });
        attente.play();
    }

    private static Optional<Button> trouverBoutonTexte(Node racine, String texte) {
        return trouverBouton(racine, bouton -> texte.equals(bouton.getText()));
    }

    private static Optional<Button> trouverDernierBoutonTexte(Node racine, String texte) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        @Nullable Button dernier = null;
        for (Node noeud : noeuds) {
            if (noeud instanceof Button bouton && texte.equals(bouton.getText())) {
                dernier = bouton;
            }
        }
        return Optional.ofNullable(dernier);
    }

    private static Optional<Button> trouverBouton(Node racine, Predicate<Button> filtre) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof Button bouton && filtre.test(bouton)) {
                return Optional.of(bouton);
            }
        }
        return Optional.empty();
    }

    private static Optional<TextField> trouverChamp(Node racine, Predicate<TextField> filtre) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof TextField champ && filtre.test(champ)) {
                return Optional.of(champ);
            }
        }
        return Optional.empty();
    }

    private static void collecter(Node racine, List<Node> resultat) {
        resultat.add(racine);
        if (racine instanceof Parent parent) {
            for (Node enfant : parent.getChildrenUnmodifiable()) {
                collecter(enfant, resultat);
            }
        }
    }

    private static void ecrirePng(WritableImage image, File fichier) {
        int largeur = (int) Math.round(image.getWidth());
        int hauteur = (int) Math.round(image.getHeight());
        PixelReader lecteur = Objects.requireNonNull(image.getPixelReader(), "pixelReader");
        BufferedImage tampon = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_ARGB);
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

    private record Capture(int largeur, int hauteur, String nom, Action action) {}

    private enum Action {
        LISTE,
        DOSSIER,
        CONTRATS,
        CONTRAT_MODALE,
        CONTRAT_CLOTURE,
        CONTRAT_ENREGISTRE,
        CONTRAT_CLOTURE_FAITE,
        CONTRAT_CREATION,
        MODALE,
        ARCHIVAGE
    }
}
