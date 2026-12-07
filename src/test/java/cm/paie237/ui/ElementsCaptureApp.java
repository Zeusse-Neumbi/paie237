package cm.paie237.ui;

import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.SaisieElementPaieDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.controller.ShellController;
import cm.paie237.ui.theme.Theme;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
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

/**
 * Capture de revue de l'ecran Elements de paie, hors tests automatises.
 *
 * <p>Ouvre le vrai shell sur une base de demonstration temporaire. La fixture ne contient
 * aucune periode en brouillon : le mois courant est cree explicitement par
 * {@code PeriodePaieService.courante}, puis quelques elements y sont saisis par le
 * service pour la revue visuelle. Aucune capture n'est versionnee.</p>
 */
public final class ElementsCaptureApp extends Application {

    private static final String SHELL_FXML = "/cm/paie237/ui/view/shell.fxml";
    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";

    @SuppressWarnings("NullAway.Init")
    private AppConfig config;

    @SuppressWarnings("NullAway.Init")
    private Session session;

    @SuppressWarnings("NullAway.Init")
    private Navigation navigation;

    @SuppressWarnings("NullAway.Init")
    private File dossierSortie;

    @SuppressWarnings("NullAway.Init")
    private Stage stage;

    private int indexCapture;
    private long periodeBrouillon;
    private String matriculeHorsGrille = "";
    private List<Capture> captures = List.of();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Path base = Path.of(System.getProperty("java.io.tmpdir"), "paie237-capture", "elements.db");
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
        preparerSaisie();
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
                new Capture(1440, 1024, "elements-1440x1024.png", Action.SAISIE),
                new Capture(1280, 800, "elements-1280x800.png", Action.SAISIE),
                new Capture(1440, 1024, "elements-recherche-1440x1024.png", Action.RECHERCHE),
                new Capture(1440, 1024, "elements-modifiee-1440x1024.png", Action.MODIFIEE),
                new Capture(1280, 800, "elements-modifiee-1280x800.png", Action.MODIFIEE),
                new Capture(1440, 1024, "elements-invalide-1440x1024.png", Action.INVALIDE),
                new Capture(1440, 1024, "elements-hors-grille-1440x1024.png", Action.HORS_GRILLE),
                new Capture(1440, 1024, "elements-enregistree-1440x1024.png", Action.ENREGISTREMENT),
                new Capture(1440, 1024, "elements-details-1440x1024.png", Action.DETAILS),
                new Capture(1440, 1024, "elements-garde-1440x1024.png", Action.GARDE),
                new Capture(1440, 1024, "elements-figee-1440x1024.png", Action.FIGEE),
                new Capture(1280, 800, "elements-figee-1280x800.png", Action.FIGEE));
        capturerSuivante();
    }

    private void preparerSaisie() {
        PeriodePaieDto brouillon =
                PeriodePaieDto.depuis(config.periodePaieService().courante(session));
        periodeBrouillon = brouillon.id();
        List<EmployeDto> employes = config.employeService().lister(session);
        if (employes.size() < 6) {
            throw new IllegalStateException("La fixture de demonstration doit contenir au moins six employes.");
        }
        saisir(employes.get(0), "PRIME", "50000");
        saisir(employes.get(0), "AVANCE", "30000");
        saisir(employes.get(1), "HEURE_SUP", "14400");
        saisir(employes.get(2), "ABSENCE", "2");
        saisir(employes.get(3), "PRIME", "25000");
        saisir(employes.get(3), "HEURE_SUP", "10000");
        saisir(employes.get(4), "AVANCE", "75000");
        saisir(employes.get(5), "PRIME", "40000");
        saisir(employes.get(6), "INDEMNITE", "15000");
        matriculeHorsGrille = employes.get(6).matricule();
    }

    private void saisir(EmployeDto employe, String code, String valeur) {
        Long employeId = Objects.requireNonNull(employe.id(), "Employe de capture sans identifiant.");
        SaisieElementPaieDto saisie = "ABSENCE".equals(code)
                ? SaisieElementPaieDto.quantite(null, employeId, periodeBrouillon, code, new BigDecimal(valeur))
                : SaisieElementPaieDto.montant(null, employeId, periodeBrouillon, code, new BigDecimal(valeur));
        config.elementPaieService().creer(saisie, session);
    }

    private void capturerSuivante() {
        if (indexCapture >= captures.size()) {
            stage.close();
            config.fermer();
            Platform.exit();
            return;
        }
        Capture capture = captures.get(indexCapture);
        if (capture.action() == Action.FIGEE && indexCapture == captures.size() - 2) {
            config.periodePaieService().changerStatut(periodeBrouillon, StatutPeriode.CALCULEE, session);
        }
        Parent racine = chargerShell();
        Scene scene = new Scene(racine, capture.largeur(), capture.hauteur());
        Theme.appliquer(scene);
        racine.applyCss();
        racine.layout();

        Platform.runLater(() -> {
            activerNavigation(racine);
            PauseTransition chargement = new PauseTransition(Duration.millis(1600));
            chargement.setOnFinished(evenement -> {
                racine.applyCss();
                racine.layout();
                switch (capture.action()) {
                    case MODIFIEE -> modifierCellule(racine);
                    case RECHERCHE -> rechercher(racine, "MAT-0031");
                    case INVALIDE -> modifierCelluleInvalide(racine);
                    case HORS_GRILLE -> rechercher(racine, matriculeHorsGrille);
                    case ENREGISTREMENT -> enregistrerSaisie(racine);
                    case GARDE -> quitterAvecGarde(racine);
                    case DETAILS -> ouvrirDetails(racine);
                    case SAISIE, FIGEE -> {
                        // L'ecran est deja charge.
                    }
                }
                PauseTransition avantCapture = new PauseTransition(Duration.millis(
                        capture.action() == Action.DETAILS
                                ? 1200
                                : capture.action() == Action.ENREGISTREMENT
                                        ? 2200
                                        : capture.action() == Action.GARDE ? 1000 : 500));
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
        trouverBouton(racine, bouton -> "Éléments de paie".equals(bouton.getAccessibleText()))
                .ifPresent(bouton -> {
                    bouton.fire();
                    bouton.requestFocus();
                });
    }

    private static void modifierCellule(Parent racine) {
        if (saisirDansPremiereCellule(racine, "Heures") || saisirDansPremiereCellule(racine, "Primes")) {
            return;
        }
        saisirDansPremiereCellule(racine, "");
    }

    private static boolean saisirDansPremiereCellule(Parent racine, String prefixe) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof TextField champ
                    && champ.getStyleClass().contains("cell-field")
                    && champ.isEditable()
                    && champ.getText().isEmpty()
                    && champ.getAccessibleText() != null
                    && champ.getAccessibleText().startsWith(prefixe)) {
                champ.setText("50000");
                champ.requestFocus();
                return true;
            }
        }
        return false;
    }

    private static void rechercher(Parent racine, String terme) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof TextField champ) {
                String prompt = champ.getPromptText();
                if (prompt != null && prompt.startsWith("Rechercher")) {
                    champ.setText(terme);
                    champ.requestFocus();
                    return;
                }
            }
        }
    }

    private static void modifierCelluleInvalide(Parent racine) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof TextField champ
                    && champ.getStyleClass().contains("cell-field")
                    && champ.isEditable()
                    && !champ.getText().isEmpty()
                    && champ.getAccessibleText() != null
                    && champ.getAccessibleText().startsWith("Primes")) {
                champ.setText("1.2.3");
                champ.requestFocus();
                return;
            }
        }
    }

    private static void quitterAvecGarde(Parent racine) {
        modifierCellule(racine);
        PauseTransition attente = new PauseTransition(Duration.millis(300));
        attente.setOnFinished(evenement -> trouverBouton(
                        racine, bouton -> "Employés".equals(bouton.getAccessibleText()))
                .ifPresent(Button::fire));
        attente.play();
    }

    private static void enregistrerSaisie(Parent racine) {
        modifierCellule(racine);
        PauseTransition attente = new PauseTransition(Duration.millis(300));
        attente.setOnFinished(evenement -> trouverBouton(
                        racine, bouton -> "Enregistrer la saisie".equals(bouton.getText()) && !bouton.isDisabled())
                .ifPresent(Button::fire));
        attente.play();
    }

    private static void ouvrirDetails(Parent racine) {
        trouverBouton(racine, bouton -> "Détails".equals(bouton.getText()) && !bouton.isDisabled())
                .ifPresent(Button::fire);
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
        SAISIE,
        RECHERCHE,
        MODIFIEE,
        INVALIDE,
        HORS_GRILLE,
        ENREGISTREMENT,
        DETAILS,
        GARDE,
        FIGEE
    }
}
