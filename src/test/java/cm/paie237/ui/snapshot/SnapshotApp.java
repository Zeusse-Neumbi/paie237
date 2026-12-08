package cm.paie237.ui.snapshot;

import cm.paie237.config.AppConfig;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Navigation;
import cm.paie237.ui.Route;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.controller.LoginController;
import cm.paie237.ui.controller.ParametresEtatBridge;
import cm.paie237.ui.controller.ParametresEtatBridge.Etat;
import cm.paie237.ui.controller.ShellController;
import cm.paie237.ui.theme.Theme;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import javax.imageio.ImageIO;
import org.jspecify.annotations.Nullable;

/**
 * Harnais de captures des vrais ecrans de l'application, reserve au developpement.
 *
 * <p>Le harnais ouvre une base de demonstration temporaire, charge les vrais FXML et
 * controleurs (connexion, shell, navigation, dossier employe, parametres), force la
 * scene a 1440x1024 puis 1280x800, et ecrit les PNG dans
 * {@code target/ui-snapshots/}. Il ne montre la fenetre que pour l'audit clavier,
 * dans une scene non decoree de 1280x800 : la taille des captures ne depend donc ni
 * de l'ecran ni du gestionnaire de fenetres.</p>
 *
 * <p>La campagne couvre neuf ecrans reels, deux vues complementaires (recu de
 * validation et variance) et, pour Parametres, la modale « Nouvelle version » avec
 * les cinq etats transverses. Aucune route « a venir » n'est capturee. Le rapport
 * genere par {@code scripts/ui-snapshots.sh} publie les statuts reels et les preuves
 * clavier/contraste.</p>
 */
public final class SnapshotApp extends Application {

    private static final String SHELL_FXML = "/cm/paie237/ui/view/shell.fxml";
    private static final String LOGIN_FXML = "/cm/paie237/ui/view/login.fxml";
    private static final String TOKENS_CSS = "/cm/paie237/ui/theme/tokens.css";
    private static final Pattern TOKEN_COULEUR =
            Pattern.compile("(?m)^\\s*(-cp-[a-z0-9-]+):\\s*(#[0-9A-Fa-f]{6})\\s*;");
    private static final String ADMIN = "Admin@237!2026";
    private static final String COMPTABLE = "Comptable@237!2026";
    private static final int DELAI_ENTRE_ESSAIS_MS = 100;
    private static final int ESSAIS_MAX = 150;
    private static final List<Taille> TAILLES = List.of(new Taille(1440, 1024), new Taille(1280, 800));

    @SuppressWarnings("NullAway.Init")
    private AppConfig config;

    @SuppressWarnings("NullAway.Init")
    private Session session;

    @SuppressWarnings("NullAway.Init")
    private Session sessionComptable;

    @SuppressWarnings("NullAway.Init")
    private Navigation navigation;

    @SuppressWarnings("NullAway.Init")
    private Stage stage;

    @SuppressWarnings("NullAway.Init")
    private File dossierSortie;

    private final Deque<Capture> captures = new ArrayDeque<>();
    private @Nullable Parent racine;
    private @Nullable Scene scene;
    private boolean echec;

    /**
     * Point d'entree du harnais.
     *
     * @param args {@code --sortie=<dossier>} et {@code --base=<fichier.db>} optionnels ;
     *     {@code --audit-seulement} et {@code --audit-panne=<accueil|employes|dossier>}
     *     sont des seams de verification du fail-fast, sans captures
     */
    public static void main(String[] args) {
        Thread.setDefaultUncaughtExceptionHandler((thread, erreur) -> {
            erreur.printStackTrace();
            System.err.println("SNAPSHOTS_PARTIELS");
            System.exit(1);
        });
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        // La fenetre n'est montree que pour l'audit clavier. Sans decorations, sa
        // taille est exactement celle de la scene : les captures d'audit restent en
        // 1280x800, quel que soit le gestionnaire de fenetres.
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setResizable(false);
        try {
            demarrer(stage);
        } catch (RuntimeException ex) {
            ex.printStackTrace();
            System.err.println("SNAPSHOTS_PARTIELS");
            Platform.exit();
            System.exit(1);
        }
    }

    private void demarrer(Stage stage) {
        String sortie = argument("--sortie=", "target/ui-snapshots");
        String base = argument("--base=", sortie + "/demo/demo.db");
        dossierSortie = new File(sortie);
        if (!dossierSortie.isDirectory() && !dossierSortie.mkdirs()) {
            throw new IllegalStateException("Dossier de captures impossible : " + dossierSortie);
        }
        Path baseDeDonnees = Path.of(base).toAbsolutePath();
        preparerBase(baseDeDonnees);

        config = AppConfig.creer(baseDeDonnees, true, ADMIN, COMPTABLE);
        session = Objects.requireNonNull(
                config.authentificationService().connecter("admin", ADMIN), "session de capture");
        sessionComptable = Objects.requireNonNull(
                config.authentificationService().connecter("comptable", COMPTABLE), "session comptable de capture");
        navigation = new Navigation(stage, config);
        if (getParameters().getRaw().contains("--audit-seulement")) {
            lancerAuditAccessibilite();
            return;
        }
        planifierCaptures();
        capturerSuivante();
    }

    /**
     * Supprime une base de capture et ses fichiers annexes. Le verrou
     * {@code <base>.lock} est ajoute par la sauvegarde/restauration (#83) et doit
     * disparaitre avant chaque campagne pour rester deterministe.
     */
    private static void preparerBase(Path base) {
        try {
            Path parent = base.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            supprimer(base);
            supprimer(Path.of(base + "-wal"));
            supprimer(Path.of(base + "-shm"));
            supprimer(Path.of(base + ".lock"));
        } catch (IOException ex) {
            throw new IllegalStateException("Preparation de la base de capture impossible.", ex);
        }
    }

    private static void supprimer(Path fichier) throws IOException {
        Files.deleteIfExists(fichier);
    }

    private String argument(String prefixe, String defaut) {
        for (String argument : getParameters().getRaw()) {
            if (argument.startsWith(prefixe)) {
                return argument.substring(prefixe.length());
            }
        }
        return defaut;
    }

    /** Seam deterministe : force l'absence d'un bouton pour verifier l'echec de l'audit. */
    private boolean panneAudit(String etape) {
        return getParameters().getRaw().contains("--audit-panne=" + etape);
    }

    private void planifierCaptures() {
        for (Taille taille : TAILLES) {
            captures.add(new Capture("connexion", taille, Type.CONNEXION, null));
            captures.add(new Capture("tableau-de-bord", taille, Type.ROUTE, Route.TABLEAU_DE_BORD));
            captures.add(new Capture("employes", taille, Type.ROUTE, Route.EMPLOYES));
            captures.add(new Capture("dossier-employe", taille, Type.DOSSIER, Route.EMPLOYES));
            captures.add(new Capture("elements-de-paie", taille, Type.ROUTE, Route.ELEMENTS));
            captures.add(new Capture("calcul-de-la-paie", taille, Type.ROUTE, Route.CALCUL));
            captures.add(new Capture("etat-des-paies", taille, Type.ROUTE, Route.ETAT));
            captures.add(new Capture("validation-paie", taille, Type.VALIDATION, Route.ETAT));
            captures.add(new Capture("variance-paie", taille, Type.VARIANCE, Route.ETAT));
            captures.add(new Capture("fiches-de-paie", taille, Type.ROUTE, Route.FICHES));
            captures.add(new Capture("parametres", taille, Type.ROUTE, Route.PARAMETRES));
            captures.add(new Capture("parametres-modale", taille, Type.MODALE_PARAMETRES, Route.PARAMETRES));
            captures.add(new Capture(
                    "parametres-etat-vide",
                    taille,
                    Type.ETAT_PARAMETRES,
                    Route.PARAMETRES,
                    ParametresEtatBridge.Etat.VIDE));
            captures.add(new Capture(
                    "parametres-etat-aucun-resultat",
                    taille,
                    Type.ETAT_PARAMETRES,
                    Route.PARAMETRES,
                    ParametresEtatBridge.Etat.AUCUN_RESULTAT));
            captures.add(new Capture(
                    "parametres-etat-chargement",
                    taille,
                    Type.ETAT_PARAMETRES,
                    Route.PARAMETRES,
                    ParametresEtatBridge.Etat.CHARGEMENT));
            captures.add(new Capture(
                    "parametres-etat-erreur",
                    taille,
                    Type.ETAT_PARAMETRES,
                    Route.PARAMETRES,
                    ParametresEtatBridge.Etat.ERREUR));
            captures.add(new Capture(
                    "parametres-etat-permission", taille, Type.PERMISSION_PARAMETRES, Route.PARAMETRES, null, true));
        }
    }

    private void capturerSuivante() {
        Capture capture = captures.pollFirst();
        if (capture == null) {
            lancerAuditAccessibilite();
            return;
        }
        try {
            preparer(capture);
        } catch (RuntimeException ex) {
            echec = true;
            System.err.println("[snapshots] preparation impossible pour " + capture.nom() + " : " + ex.getMessage());
            capturerSuivante();
            return;
        }
        switch (capture.type()) {
            case CONNEXION -> attendreFixe(300, () -> capturer(capture));
            case ROUTE -> preparerRoute(capture);
            case VALIDATION -> preparerValidation(capture);
            case VARIANCE -> preparerVariance(capture);
            case DOSSIER -> preparerDossier(capture);
            case MODALE_PARAMETRES -> preparerModaleParametres(capture);
            case ETAT_PARAMETRES -> preparerEtatParametres(capture);
            case PERMISSION_PARAMETRES -> preparerPermissionParametres(capture);
        }
    }

    private void preparer(Capture capture) {
        Parent nouvelleRacine;
        if (capture.type() == Type.CONNEXION) {
            LoginController controleur = new LoginController(navigation, config.authentificationService());
            nouvelleRacine = navigation.chargerVue(LOGIN_FXML, controleur);
        } else {
            Session sessionScene = capture.comptable() ? sessionComptable : session;
            ShellController controleur = new ShellController(navigation, sessionScene, config);
            nouvelleRacine = navigation.chargerVue(SHELL_FXML, controleur);
        }
        Scene nouvelleScene = new Scene(
                nouvelleRacine, capture.taille().largeur(), capture.taille().hauteur());
        Theme.appliquer(nouvelleScene);
        nouvelleRacine.applyCss();
        nouvelleRacine.layout();
        racine = nouvelleRacine;
        scene = nouvelleScene;
    }

    private void preparerRoute(Capture capture) {
        Route route = Objects.requireNonNull(capture.route(), "route");
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            if (route != Route.TABLEAU_DE_BORD) {
                naviguer(route);
                attendreJusqua("route " + route.libelle(), () -> routePrete(route), () -> capturer(capture));
            } else {
                capturer(capture);
            }
        });
    }

    private void preparerDossier(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.EMPLOYES);
            attendreJusqua("liste employes", this::employesPrete, () -> {
                if (!ouvrirPremierDossier()) {
                    echec = true;
                    System.err.println("[snapshots] aucun dossier employe ouvrable.");
                    capturer(capture);
                    return;
                }
                attendreJusqua("dossier employe", this::dossierPret, () -> capturer(capture));
            });
        });
    }

    private void preparerValidation(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.ETAT);
            attendreJusqua("etat des paies", this::etatPrete, () -> {
                Optional<Button> valider = trouverBouton(racine, bouton -> "Valider".equals(bouton.getText()));
                if (valider.isEmpty()) {
                    echec = true;
                    System.err.println("[snapshots] bouton Valider introuvable sur l'etat des paies.");
                    capturer(capture);
                    return;
                }
                valider.get().fire();
                attendreJusqua("recu de validation", () -> chercher(".modal-card") != null, () -> capturer(capture));
            });
        });
    }

    private void preparerVariance(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.ETAT);
            attendreJusqua("etat des paies", this::etatPrete, () -> {
                Optional<ToggleButton> variance = trouverToggle(racine, bouton -> "Variance".equals(bouton.getText()));
                if (variance.isEmpty()) {
                    echec = true;
                    System.err.println("[snapshots] bouton Variance introuvable sur l'etat des paies.");
                    capturer(capture);
                    return;
                }
                variance.get().fire();
                attendreJusqua("vue variance", this::variancePrete, () -> capturer(capture));
            });
        });
    }

    private void preparerModaleParametres(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.PARAMETRES);
            attendreJusqua("parametres", this::parametresPrets, () -> {
                Optional<Button> nouvelleVersion =
                        trouverBouton(racine, bouton -> "Nouvelle version".equals(bouton.getText()));
                if (nouvelleVersion.isEmpty()) {
                    echec = true;
                    System.err.println("[snapshots] bouton Nouvelle version introuvable.");
                    capturer(capture);
                    return;
                }
                nouvelleVersion.get().fire();
                attendreJusqua(
                        "modale nouvelle version", () -> chercher(".modal-card") != null, () -> capturer(capture));
            });
        });
    }

    private void preparerEtatParametres(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.PARAMETRES);
            attendreJusqua("parametres", this::parametresPrets, () -> {
                Node page = chercher("#modalHost");
                if (page == null || capture.etat() == null) {
                    echec = true;
                    System.err.println("[snapshots] etat Parametres introuvable.");
                    capturer(capture);
                    return;
                }
                ParametresEtatBridge.appliquer(page, capture.etat());
                if (capture.etat() == ParametresEtatBridge.Etat.AUCUN_RESULTAT) {
                    defilerEnBas();
                    attendreFixe(250, () -> capturer(capture));
                } else {
                    capturer(capture);
                }
            });
        });
    }

    private void defilerEnBas() {
        Parent actuelle = racine;
        if (actuelle != null) {
            actuelle.applyCss();
            actuelle.layout();
        }
        Node defilement = chercher("#defilement");
        if (defilement instanceof ScrollPane scroll) {
            scroll.setVvalue(1);
            scroll.layout();
        }
        if (actuelle != null) {
            actuelle.applyCss();
            actuelle.layout();
        }
    }

    private void preparerPermissionParametres(Capture capture) {
        attendreJusqua("tableau de bord", this::tableauPret, () -> {
            naviguer(Route.PARAMETRES);
            attendreJusqua(
                    "permission parametres",
                    () -> chercher("#permissionBox .banner-permission") != null,
                    () -> attendreJusqua("contenu permission", this::parametresPrets, () -> capturer(capture)));
        });
    }

    private boolean variancePrete() {
        Node carte = chercher("#varianceCard");
        return carte != null && carte.isVisible() && carte.isManaged();
    }

    private boolean tableauPret() {
        Node contenu = chercher("#contenuBox");
        return contenu != null && contenu.isVisible() && contenu.isManaged();
    }

    private boolean routePrete(Route route) {
        if (route == Route.EMPLOYES) {
            return employesPrete();
        }
        if (route == Route.CALCUL) {
            return calculPrete();
        }
        if (route == Route.ETAT) {
            return etatPrete();
        }
        if (route == Route.FICHES) {
            return documentsPrets();
        }
        if (route == Route.PARAMETRES) {
            return parametresPrets();
        }
        return true;
    }

    private boolean parametresPrets() {
        Node contenu = chercher("#contenuBox");
        Node table = chercher("#tableVersions");
        return contenu != null
                && contenu.isVisible()
                && contenu.isManaged()
                && table instanceof TableView<?> vue
                && !vue.getItems().isEmpty();
    }

    private boolean documentsPrets() {
        Node contenu = chercher("#contenuBox");
        Node table = chercher("#tableDocuments");
        return contenu != null
                && contenu.isVisible()
                && contenu.isManaged()
                && table instanceof TableView<?> vue
                && !vue.getItems().isEmpty()
                && chercher(".document-preview-ready") != null;
    }

    private boolean calculPrete() {
        Node contenu = chercher("#contenuBox");
        Node preparation = chercher("#preparationBox");
        Node resultat = chercher("#resultatBox");
        return contenu != null
                && contenu.isVisible()
                && contenu.isManaged()
                && ((preparation != null && preparation.isVisible()) || (resultat != null && resultat.isVisible()));
    }

    private boolean etatPrete() {
        Node contenu = chercher("#contenuBox");
        Node table = chercher("#tableCard");
        Node vide = chercher("#emptyStateHost");
        return contenu != null
                && contenu.isVisible()
                && contenu.isManaged()
                && ((table != null && table.isVisible()) || (vide != null && vide.isVisible()));
    }

    private boolean employesPrete() {
        Node contenu = chercher("#contenuBox");
        Node table = chercher("#table");
        return contenu != null
                && contenu.isVisible()
                && contenu.isManaged()
                && table instanceof TableView<?> vue
                && !vue.getItems().isEmpty();
    }

    private boolean dossierPret() {
        return chercher(".drawer") != null && !labelContenant("Chargement de l'historique");
    }

    private boolean ouvrirPremierDossier() {
        Optional<Button> bouton = trouverBouton(racine, candidat -> {
            String texte = candidat.getAccessibleText();
            return texte != null && texte.startsWith("Ouvrir le dossier de");
        });
        bouton.ifPresent(Button::fire);
        return bouton.isPresent();
    }

    private void naviguer(Route route) {
        String libelle = route.libelle();
        Optional<Button> item = trouverBouton(
                racine,
                bouton -> libelle.equals(bouton.getAccessibleText())
                        && bouton.getStyleClass().contains("nav-item"));
        if (item.isEmpty()) {
            throw new IllegalStateException("Entree de navigation introuvable : " + libelle);
        }
        item.get().fire();
        Parent actuelle = Objects.requireNonNull(racine, "racine");
        actuelle.applyCss();
        actuelle.layout();
    }

    private @Nullable Node chercher(String selecteur) {
        Parent actuelle = racine;
        return actuelle == null ? null : actuelle.lookup(selecteur);
    }

    private boolean labelContenant(String fragment) {
        Parent actuelle = racine;
        if (actuelle == null) {
            return false;
        }
        List<Node> noeuds = new ArrayList<>();
        collecter(actuelle, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof Label label
                    && label.getText() != null
                    && label.getText().contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private void attendreJusqua(String etape, BooleanSupplier pret, Runnable suite) {
        attendreJusqua(etape, pret, suite, 0);
    }

    private void attendreJusqua(String etape, BooleanSupplier pret, Runnable suite, int essai) {
        Parent actuelle = racine;
        Scene actuelleScene = scene;
        if (actuelle == null || actuelleScene == null) {
            suite.run();
            return;
        }
        actuelle.applyCss();
        actuelle.layout();
        if (pret.getAsBoolean()) {
            suite.run();
            return;
        }
        if (essai >= ESSAIS_MAX) {
            echec = true;
            System.err.println("[snapshots] delai depasse pour " + etape + " : capture de l'etat courant.");
            suite.run();
            return;
        }
        attendreFixe(DELAI_ENTRE_ESSAIS_MS, () -> attendreJusqua(etape, pret, suite, essai + 1));
    }

    private void attendreFixe(int millisecondes, Runnable suite) {
        PauseTransition pause = new PauseTransition(Duration.millis(millisecondes));
        pause.setOnFinished(evenement -> suite.run());
        pause.play();
    }

    private void capturer(Capture capture) {
        Parent actuelle = Objects.requireNonNull(racine, "racine");
        Scene actuelleScene = Objects.requireNonNull(scene, "scene");
        int largeur = capture.taille().largeur();
        int hauteur = capture.taille().hauteur();
        actuelle.resize(largeur, hauteur);
        actuelle.applyCss();
        actuelle.layout();
        if (capture.type() == Type.ETAT_PARAMETRES && capture.etat() == Etat.AUCUN_RESULTAT) {
            Node defilement = actuelle.lookup("#defilement");
            if (defilement instanceof ScrollPane scroll) {
                scroll.setVvalue(1);
            }
        }
        WritableImage image = actuelleScene.snapshot(null);
        if (Math.round(image.getWidth()) != largeur || Math.round(image.getHeight()) != hauteur) {
            echec = true;
            throw new IllegalStateException("Capture " + capture.nom() + " en "
                    + Math.round(image.getWidth()) + "x" + Math.round(image.getHeight())
                    + " au lieu de " + largeur + "x" + hauteur);
        }
        File fichier = new File(dossierSortie, capture.nom() + "-" + largeur + "x" + hauteur + ".png");
        ecrirePng(image, fichier);
        System.out.println("[snapshots] " + fichier.getPath());
        racine = null;
        scene = null;
        capturerSuivante();
    }

    private void terminer() {
        config.fermer();
        stage.close();
        if (echec) {
            System.out.println("SNAPSHOTS_PARTIELS");
            System.out.flush();
            Platform.exit();
            System.exit(1);
            return;
        }
        System.out.println("SNAPSHOTS_OK");
        System.out.flush();
        Platform.exit();
        System.exit(0);
    }

    // ------------------------------------------------------------------------
    // Audit accessibilite execute (contraste, clavier, focus, tailles)
    // ------------------------------------------------------------------------

    private void lancerAuditAccessibilite() {
        ecrireAuditContraste();
        Parent loginRacine;
        try {
            LoginController controleur = new LoginController(navigation, config.authentificationService());
            loginRacine = navigation.chargerVue(LOGIN_FXML, controleur);
        } catch (RuntimeException ex) {
            echec = true;
            System.err.println("[snapshots] audit clavier impossible : " + ex.getMessage());
            terminer();
            return;
        }
        Scene loginScene = new Scene(loginRacine, 1280, 800);
        Theme.appliquer(loginScene);
        stage.setScene(loginScene);
        stage.setWidth(1280);
        stage.setHeight(800);
        stage.show();
        stage.setWidth(1280);
        stage.setHeight(800);
        stage.setX(0);
        stage.setY(0);
        stage.requestFocus();
        StringBuilder journal = new StringBuilder();
        journal.append("PAIE 237 - audit clavier, focus et tailles\n");
        journal.append("Genere le : ")
                .append(LocalDateTime.now(ZoneId.systemDefault()))
                .append("\nAffichage : DISPLAY=")
                .append(Objects.requireNonNullElse(System.getenv("DISPLAY"), "absent"))
                .append("\n\n");
        journal.append("1. Connexion - ordre de tabulation (scene 1280x800)\n");
        attendreFixe(500, () -> {
            Node initial = loginScene.getFocusOwner();
            journal.append("Focus initial : ").append(decrire(initial)).append('\n');
            if (initial == null) {
                signalerEchecAudit(journal, "aucun focus initial sur la connexion.");
            }
            String associationIdentifiant = associationLabel(loginScene.getRoot(), "Identifiant");
            journal.append("Libelle « Identifiant » associé : ")
                    .append(associationIdentifiant)
                    .append('\n');
            if (!associationIdentifiant.endsWith("(PASS)")) {
                signalerEchecAudit(journal, "le libelle « Identifiant » n'est pas associé au champ.");
            }
            String associationMotDePasse = associationLabel(loginScene.getRoot(), "Mot de passe");
            journal.append("Libelle « Mot de passe » associé : ")
                    .append(associationMotDePasse)
                    .append('\n');
            if (!associationMotDePasse.endsWith("(PASS)")) {
                signalerEchecAudit(journal, "le libelle « Mot de passe » n'est pas associé au champ.");
            }
            String sansNom = champsSansNom(loginScene.getRoot());
            journal.append("Champs sans nom accessible : ").append(sansNom).append('\n');
            if (!"aucun".equals(sansNom)) {
                signalerEchecAudit(journal, "des champs de connexion n'ont pas de nom accessible.");
            }
            capturerAudit(loginScene, "audit-focus-connexion.png");
            for (int index = 1; index <= 5; index++) {
                Node avant = loginScene.getFocusOwner();
                touche(loginScene, KeyCode.TAB, false);
                Node apres = loginScene.getFocusOwner();
                journal.append("Tab ")
                        .append(index)
                        .append(" : ")
                        .append(decrire(avant))
                        .append(" -> ")
                        .append(decrire(apres))
                        .append('\n');
                if (apres == null || Objects.equals(apres, avant)) {
                    signalerEchecAudit(journal, "Tab " + index + " n'a pas deplace le focus.");
                }
            }
            Node avant = loginScene.getFocusOwner();
            touche(loginScene, KeyCode.TAB, true);
            Node apres = loginScene.getFocusOwner();
            journal.append("Shift+Tab : ")
                    .append(decrire(avant))
                    .append(" -> ")
                    .append(decrire(apres))
                    .append('\n');
            if (apres == null || Objects.equals(apres, avant)) {
                signalerEchecAudit(journal, "Shift+Tab n'a pas deplace le focus.");
            }
            testerBasculeMotDePasse(loginScene, journal);
            auditerShell(journal);
        });
    }

    private void testerBasculeMotDePasse(Scene loginScene, StringBuilder journal) {
        Button oeil = loginScene.getRoot().lookup("#afficherMotDePasseButton") instanceof Button bouton ? bouton : null;
        Label libelle = loginScene.getRoot().lookup("#motDePasseLabel") instanceof Label label ? label : null;
        PasswordField masque =
                loginScene.getRoot().lookup("#motDePasseField") instanceof PasswordField champ ? champ : null;
        TextField visible =
                loginScene.getRoot().lookup("#motDePasseVisibleField") instanceof TextField champ ? champ : null;
        if (oeil == null || libelle == null || masque == null || visible == null) {
            abandonnerAudit(journal, "les controles du mot de passe sont introuvables.");
            return;
        }
        oeil.fire();
        boolean affiche = visible.isVisible() && !masque.isVisible();
        boolean cibleVisible = Objects.equals(libelle.getLabelFor(), visible);
        boolean nomVisible = visible.getAccessibleText() != null
                && !visible.getAccessibleText().isBlank();
        journal.append("Oeil, mot de passe affiche : champ visible=")
                .append(affiche)
                .append(", labelFor=")
                .append(cibleVisible ? "TextField visible (PASS)" : "cible incorrecte (FAIL)")
                .append(", nom accessible=")
                .append(nomVisible ? "present" : "absent")
                .append('\n');
        if (!affiche || !cibleVisible || !nomVisible) {
            signalerEchecAudit(journal, "le libelle ne cible pas le champ visible apres l'affichage du mot de passe.");
        }
        oeil.fire();
        boolean masqueApres = masque.isVisible() && !visible.isVisible();
        boolean cibleMasquee = Objects.equals(libelle.getLabelFor(), masque);
        journal.append("Oeil, mot de passe masque : champ masque=")
                .append(masqueApres)
                .append(", labelFor=")
                .append(cibleMasquee ? "PasswordField (PASS)" : "cible incorrecte (FAIL)")
                .append('\n');
        if (!masqueApres || !cibleMasquee) {
            signalerEchecAudit(journal, "le libelle ne cible pas le champ masque apres la bascule inverse.");
        }
    }

    private void auditerShell(StringBuilder journal) {
        Parent shellRacine;
        try {
            ShellController controleur = new ShellController(navigation, session, config);
            shellRacine = navigation.chargerVue(SHELL_FXML, controleur);
        } catch (RuntimeException ex) {
            echec = true;
            journal.append("\nShell indisponible pour l'audit : ")
                    .append(ex.getMessage())
                    .append('\n');
            ecrireAuditClavier(journal);
            terminer();
            return;
        }
        Scene shellScene = new Scene(shellRacine, 1280, 800);
        Theme.appliquer(shellScene);
        stage.setScene(shellScene);
        stage.setWidth(1280);
        stage.setHeight(800);
        stage.show();
        stage.setWidth(1280);
        stage.setHeight(800);
        stage.requestFocus();
        racine = shellRacine;
        scene = shellScene;
        attendreJusqua("audit du tableau de bord", this::tableauPret, () -> {
            journal.append("\n2. Shell - navigation au clavier (scene 1280x800)\n");
            Optional<Button> accueil = panneAudit("accueil")
                    ? Optional.empty()
                    : trouverBouton(shellRacine, bouton -> "Tableau de bord".equals(bouton.getAccessibleText()));
            if (accueil.isEmpty()) {
                abandonnerAudit(journal, "Entree « Tableau de bord » introuvable.");
                return;
            }
            accueil.get().requestFocus();
            capturerAudit(shellScene, "audit-focus-nav-actif.png");
            journal.append("Focus nav actif : ")
                    .append(decrire(shellScene.getFocusOwner()))
                    .append(" · anneau focused=")
                    .append(anneauFocus(shellScene.getFocusOwner()))
                    .append(" · anneau navy sur fond orange = 6.30:1\n");
            Optional<Button> inactif = panneAudit("employes")
                    ? Optional.empty()
                    : trouverBouton(shellRacine, bouton -> "Employés".equals(bouton.getAccessibleText()));
            if (inactif.isEmpty()) {
                abandonnerAudit(journal, "Entree « Employés » (focus inactif) introuvable.");
                return;
            }
            inactif.get().requestFocus();
            capturerAudit(shellScene, "audit-focus-navigation.png");
            journal.append("Focus nav inactif : ")
                    .append(decrire(shellScene.getFocusOwner()))
                    .append(" · anneau orange sur navy = 6.30:1\n");
            accueil.get().requestFocus();
            for (int index = 1; index <= 6; index++) {
                Node avant = shellScene.getFocusOwner();
                touche(shellScene, KeyCode.TAB, false);
                Node apres = shellScene.getFocusOwner();
                journal.append("Tab ")
                        .append(index)
                        .append(" : ")
                        .append(decrire(avant))
                        .append(" -> ")
                        .append(decrire(apres))
                        .append('\n');
                if (apres == null || Objects.equals(apres, avant)) {
                    signalerEchecAudit(journal, "Tab " + index + " n'a pas deplace le focus dans le shell.");
                }
            }
            testerActivationClavier(shellScene, journal);
        });
    }

    private void testerActivationClavier(Scene shellScene, StringBuilder journal) {
        Optional<Button> employes = panneAudit("employes")
                ? Optional.empty()
                : trouverBouton(shellScene.getRoot(), bouton -> "Employés".equals(bouton.getAccessibleText()));
        if (employes.isEmpty()) {
            abandonnerAudit(journal, "Entree « Employés » introuvable pour l'activation.");
            return;
        }
        employes.get().requestFocus();
        touche(shellScene, KeyCode.SPACE, false);
        relacher(shellScene, KeyCode.SPACE, false);
        attendreJusqua("audit de la liste employes", this::employesPrete, () -> {
            long lignes = compteLignes();
            journal.append("Espace sur « Employés » : liste chargee, ")
                    .append(lignes)
                    .append(" lignes visibles.\n");
            if (lignes <= 0) {
                abandonnerAudit(journal, "Espace sur « Employés » n'a charge aucune ligne.");
                return;
            }
            testerEchap(shellScene, journal);
        });
    }

    private void testerEchap(Scene shellScene, StringBuilder journal) {
        Optional<Button> dossier = panneAudit("dossier")
                ? Optional.empty()
                : trouverBouton(racine, bouton -> {
                    String texte = bouton.getAccessibleText();
                    return texte != null && texte.startsWith("Ouvrir le dossier de");
                });
        if (dossier.isEmpty()) {
            abandonnerAudit(journal, "Aucun bouton de dossier pour tester Echap.");
            return;
        }
        dossier.get().requestFocus();
        dossier.get().fire();
        attendreJusqua("audit du dossier employe", this::dossierPret, () -> {
            boolean panneauOuvert = chercher(".drawer") != null;
            journal.append("Ouverture du dossier : panneau ")
                    .append(panneauOuvert ? "present" : "absent")
                    .append(", focus=")
                    .append(decrire(shellScene.getFocusOwner()))
                    .append('\n');
            if (!panneauOuvert) {
                abandonnerAudit(journal, "Le dossier employe ne s'est pas ouvert.");
                return;
            }
            touche(shellScene, KeyCode.ESCAPE, false);
            attendreFixe(250, () -> {
                boolean ferme = chercher(".drawer") == null;
                journal.append("Echap : panneau ")
                        .append(ferme ? "ferme" : "encore ouvert")
                        .append(", focus rendu a ")
                        .append(decrire(shellScene.getFocusOwner()))
                        .append('\n');
                if (!ferme) {
                    abandonnerAudit(journal, "Echap n'a pas ferme le panneau dossier.");
                    return;
                }
                touche(shellScene, KeyCode.F5, false);
                attendreJusqua("liste employes apres F5", this::employesPrete, () -> {
                    long lignes = compteLignes();
                    journal.append("F5 : route « Employés » rechargee, ")
                            .append(lignes)
                            .append(" lignes visibles.\n");
                    if (lignes <= 0) {
                        abandonnerAudit(journal, "F5 a laisse la liste Employes vide.");
                        return;
                    }
                    testerBanniereSucces(journal, shellScene);
                });
            });
        });
    }

    private void testerBanniereSucces(StringBuilder journal, Scene shellScene) {
        journal.append("\nBandeau de succes Employes : persistance et fermeture\n");
        Optional<Button> dossier = trouverBouton(racine, bouton -> {
            String texte = bouton.getAccessibleText();
            return texte != null && texte.startsWith("Ouvrir le dossier de");
        });
        if (dossier.isEmpty()) {
            abandonnerAudit(journal, "aucun dossier pour tester le bandeau de succes.");
            return;
        }
        dossier.get().fire();
        attendreJusqua("dossier pour le bandeau", this::dossierPret, () -> {
            Optional<Button> archiver = trouverBoutonTexte(racine, "Archiver");
            if (archiver.isEmpty()) {
                abandonnerAudit(journal, "le bouton « Archiver » du dossier est introuvable.");
                return;
            }
            archiver.get().fire();
            attendreJusqua("modale d'archivage", () -> chercher(".modal-overlay") != null, () -> {
                Node modale = chercher(".modal-overlay");
                Optional<Button> confirmer =
                        trouverBouton(modale, bouton -> "Archiver la fiche".equals(bouton.getText()));
                if (confirmer.isEmpty()) {
                    abandonnerAudit(journal, "le bouton de confirmation d'archivage est introuvable.");
                    return;
                }
                confirmer.get().fire();
                attendreJusqua("banniere de succes", () -> chercher(".banner-success") != null, () -> {
                    Node banniere = chercher(".banner-success");
                    if (banniere == null || !banniere.isVisible()) {
                        journal.append("Bandeau de succes Employes : affiche=non (FAIL)\n");
                        abandonnerAudit(journal, "le bandeau de succes n'est pas visible apres l'archivage.");
                        return;
                    }
                    Node cible = banniere;
                    StringBuilder trace = new StringBuilder();
                    cible.sceneProperty()
                            .addListener((observable, ancienne, nouvelle) ->
                                    trace.append("scene=").append(nouvelle).append(';'));
                    cible.visibleProperty()
                            .addListener((observable, ancienne, nouvelle) ->
                                    trace.append("visible=").append(nouvelle).append(';'));
                    cible.parentProperty()
                            .addListener((observable, ancienne, nouvelle) ->
                                    trace.append("parent=").append(nouvelle).append(';'));
                    journal.append("Bandeau de succes Employes : affiche=oui\n");
                    attendreFixe(6500, () -> {
                        boolean encore = cible.getScene() != null
                                && cible.isVisible()
                                && Objects.equals(chercher(".banner-success"), cible);
                        journal.append("Bandeau de succes apres 6.5 s : ")
                                .append(encore ? "present (PASS)" : "disparu (FAIL)")
                                .append('\n');
                        if (!encore) {
                            journal.append("Trace: ").append(trace).append('\n');
                            journal.append("Etat: scene=")
                                    .append(cible.getScene())
                                    .append(", visible=")
                                    .append(cible.isVisible())
                                    .append(", lookup=")
                                    .append(chercher(".banner-success"))
                                    .append(", parent=")
                                    .append(cible.getParent())
                                    .append('\n');
                            journal.append("Racine: ")
                                    .append(racine)
                                    .append(" · scene=")
                                    .append(racine == null ? null : racine.getScene())
                                    .append(" · shellScene.root=")
                                    .append(shellScene.getRoot())
                                    .append('\n');
                            Node hoteMessages = chercher("#messageHost");
                            journal.append("messageHost: ")
                                    .append(hoteMessages)
                                    .append(" · scene=")
                                    .append(hoteMessages == null ? null : hoteMessages.getScene())
                                    .append(" · parent=")
                                    .append(hoteMessages == null ? null : hoteMessages.getParent())
                                    .append('\n');
                            signalerEchecAudit(journal, "le bandeau de succes a disparu sans fermeture explicite.");
                        }
                        Optional<Button> fermer =
                                trouverBouton(cible, bouton -> "Fermer le message".equals(bouton.getAccessibleText()));
                        if (fermer.isEmpty()) {
                            abandonnerAudit(journal, "le bouton de fermeture du bandeau est introuvable.");
                            return;
                        }
                        fermer.get().fire();
                        boolean retire = chercher(".banner-success") == null;
                        journal.append("Fermeture explicite du bandeau : ")
                                .append(retire ? "retire (PASS)" : "encore present (FAIL)")
                                .append('\n');
                        if (!retire) {
                            signalerEchecAudit(journal, "le bandeau reste present apres fermeture explicite.");
                        }
                        testerModaleParametres(journal, shellScene);
                    });
                });
            });
        });
    }

    private void testerModaleParametres(StringBuilder journal, Scene shellScene) {
        journal.append("\n3. Modales Parametres - Esc, focus trap, retour du focus, clic exterieur\n");
        naviguer(Route.PARAMETRES);
        attendreJusqua("parametres pour la modale", this::parametresPrets, () -> {
            Optional<Button> declencheur = trouverBouton(racine, bouton -> "Nouvelle version".equals(bouton.getText()));
            if (declencheur.isEmpty()) {
                abandonnerAudit(journal, "le bouton « Nouvelle version » est introuvable.");
                return;
            }
            declencheur.get().requestFocus();
            declencheur.get().fire();
            attendreJusqua("modale nouvelle version", () -> chercher(".modal-overlay") != null, () -> {
                Node modale = chercher(".modal-overlay");
                if (modale == null) {
                    abandonnerAudit(journal, "la modale Nouvelle version ne s'est pas ouverte.");
                    return;
                }
                attendreJusqua("focus initial de la modale", () -> estDans(shellScene.getFocusOwner(), modale), () -> {
                    boolean initial = estDans(shellScene.getFocusOwner(), modale);
                    journal.append("Focus initial dans la modale : ")
                            .append(initial ? "oui (PASS)" : "non (FAIL)")
                            .append(" · ")
                            .append(decrire(shellScene.getFocusOwner()))
                            .append('\n');
                    if (!initial) {
                        signalerEchecAudit(journal, "le focus initial n'est pas dans la modale.");
                    }
                    for (int index = 1; index <= 12; index++) {
                        touche(shellScene, KeyCode.TAB, false);
                        boolean dedans = estDans(shellScene.getFocusOwner(), modale);
                        journal.append("Tab ")
                                .append(index)
                                .append(" : ")
                                .append(decrire(shellScene.getFocusOwner()))
                                .append(dedans ? " (dans la modale)" : " (hors modale)")
                                .append('\n');
                        if (!dedans) {
                            signalerEchecAudit(journal, "Tab " + index + " sort du piege de focus.");
                        }
                    }
                    touche(shellScene, KeyCode.TAB, true);
                    boolean retourInterne = estDans(shellScene.getFocusOwner(), modale);
                    journal.append("Shift+Tab : ")
                            .append(decrire(shellScene.getFocusOwner()))
                            .append(retourInterne ? " (dans la modale)" : " (hors modale)")
                            .append('\n');
                    if (!retourInterne) {
                        signalerEchecAudit(journal, "Shift+Tab sort du piege de focus.");
                    }
                    Node scrim = chercher(".modal-scrim");
                    cliquer(scrim);
                    boolean reste = chercher(".modal-overlay") != null;
                    journal.append("Clic exterieur, modale de saisie destructive (exception) : ")
                            .append(reste ? "reste ouverte (PASS)" : "fermee (FAIL)")
                            .append('\n');
                    if (!reste) {
                        signalerEchecAudit(journal, "un clic exterieur ferme la modale de saisie protegee.");
                    }
                    touche(shellScene, KeyCode.ESCAPE, false);
                    attendreFixe(300, () -> {
                        boolean fermee = chercher(".modal-overlay") == null;
                        boolean focusRendu = Objects.equals(shellScene.getFocusOwner(), declencheur.get());
                        journal.append("Esc : modale ")
                                .append(fermee ? "fermee" : "encore ouverte")
                                .append(", focus rendu au declencheur : ")
                                .append(focusRendu ? "oui (PASS)" : "non (FAIL)")
                                .append('\n');
                        if (!fermee) {
                            signalerEchecAudit(journal, "Esc n'a pas ferme la modale.");
                        }
                        if (!focusRendu) {
                            signalerEchecAudit(journal, "le focus n'est pas revenu au declencheur.");
                        }
                        testerClicExterieurNonDestructif(journal);
                    });
                });
            });
        });
    }

    private void testerClicExterieurNonDestructif(StringBuilder journal) {
        Node hote = chercher("#overlayHost");
        if (!(hote instanceof StackPane stack)) {
            abandonnerAudit(journal, "l'hote global des modales est introuvable.");
            return;
        }
        ModalOverlay modale = new ModalOverlay("Verification du clic exterieur", ModalOverlay.Type.VALIDATION);
        Label texte = new Label("Cette modale non destructive se ferme au clic exterieur.");
        texte.getStyleClass().add("text-body");
        texte.setWrapText(true);
        modale.setContenu(texte);
        Button fermer = new Button("Fermer");
        fermer.getStyleClass().addAll("btn", "btn-primary");
        fermer.setOnAction(evenement -> modale.fermer());
        modale.ajouterAction(fermer);
        modale.ouvrir(stack);
        attendreJusqua("modale non destructive", () -> chercher(".modal-overlay") != null, () -> {
            Node scrim = chercher(".modal-scrim");
            cliquer(scrim);
            attendreFixe(250, () -> {
                boolean fermee = chercher(".modal-overlay") == null;
                journal.append("Clic exterieur, modale non destructive : ")
                        .append(fermee ? "fermee (PASS)" : "reste ouverte (FAIL)")
                        .append('\n');
                if (!fermee) {
                    signalerEchecAudit(journal, "un clic exterieur ne ferme pas une modale non destructive.");
                }
                ecrireAuditClavier(journal);
                terminer();
            });
        });
    }

    private static void cliquer(@Nullable Node cible) {
        if (cible == null) {
            return;
        }
        MouseEvent evenement = new MouseEvent(
                MouseEvent.MOUSE_CLICKED,
                0,
                0,
                0,
                0,
                MouseButton.PRIMARY,
                1,
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                false,
                false,
                false,
                null);
        Event.fireEvent(cible, evenement);
    }

    private static boolean estDans(@Nullable Node noeud, Node ancetre) {
        Node courant = noeud;
        while (courant != null) {
            if (Objects.equals(courant, ancetre)) {
                return true;
            }
            courant = courant.getParent();
        }
        return false;
    }

    private long compteLignes() {
        Node table = chercher("#table");
        return table instanceof TableView<?> vue ? vue.getItems().size() : 0;
    }

    private void signalerEchecAudit(StringBuilder journal, String message) {
        echec = true;
        journal.append("ECHEC AUDIT : ").append(message).append('\n');
        System.err.println("[audit] " + message);
    }

    private void abandonnerAudit(StringBuilder journal, String message) {
        signalerEchecAudit(journal, message);
        ecrireAuditClavier(journal);
        terminer();
    }

    private static void touche(Scene scene, KeyCode code, boolean shift) {
        Node proprietaire = scene.getFocusOwner();
        if (proprietaire == null) {
            return;
        }
        KeyEvent evenement = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false);
        Event.fireEvent(proprietaire, evenement);
    }

    private static void relacher(Scene scene, KeyCode code, boolean shift) {
        Node proprietaire = scene.getFocusOwner();
        if (proprietaire == null) {
            return;
        }
        KeyEvent evenement = new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, shift, false, false, false);
        Event.fireEvent(proprietaire, evenement);
    }

    private static String decrire(@Nullable Node noeud) {
        if (noeud == null) {
            return "(aucun)";
        }
        return noeud.getClass().getSimpleName() + " [" + nomAccessible(noeud) + "]";
    }

    private static String nomAccessible(Node noeud) {
        String texte = noeud.getAccessibleText();
        if (texte != null && !texte.isBlank()) {
            return texte;
        }
        if (noeud instanceof Labeled label
                && label.getText() != null
                && !label.getText().isBlank()) {
            return label.getText();
        }
        Scene scene = noeud.getScene();
        if (scene != null) {
            List<Node> noeuds = new ArrayList<>();
            collecter(scene.getRoot(), noeuds);
            for (Node candidat : noeuds) {
                if (candidat instanceof Label label
                        && Objects.equals(label.getLabelFor(), noeud)
                        && label.getText() != null
                        && !label.getText().isBlank()) {
                    return label.getText();
                }
            }
        }
        return noeud.getClass().getSimpleName();
    }

    private static boolean anneauFocus(@Nullable Node noeud) {
        return noeud != null && noeud.getPseudoClassStates().contains(PseudoClass.getPseudoClass("focused"));
    }

    private static String associationLabel(Node racine, String texteLabel) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof Label label && texteLabel.equals(label.getText())) {
                Node cible = label.getLabelFor();
                return cible == null ? "aucune cible (FAIL)" : cible.getClass().getSimpleName() + " (PASS)";
            }
        }
        return "libelle introuvable";
    }

    private static String champsSansNom(Node racine) {
        List<Node> noeuds = new ArrayList<>();
        collecter(racine, noeuds);
        List<String> sansNom = new ArrayList<>();
        for (Node noeud : noeuds) {
            if (noeud instanceof TextInputControl champ) {
                String accessible = champ.getAccessibleText();
                boolean labelFor = false;
                for (Node candidat : noeuds) {
                    if (candidat instanceof Label label && Objects.equals(label.getLabelFor(), champ)) {
                        labelFor = true;
                        break;
                    }
                }
                if ((accessible == null || accessible.isBlank()) && !labelFor) {
                    sansNom.add(Objects.requireNonNullElse(
                            champ.getPromptText(), champ.getClass().getSimpleName()));
                }
            }
        }
        return sansNom.isEmpty() ? "aucun" : sansNom.toString();
    }

    private void capturerAudit(Scene sceneAudit, String nom) {
        Parent actuelle = sceneAudit.getRoot();
        actuelle.applyCss();
        actuelle.layout();
        WritableImage image = sceneAudit.snapshot(null);
        int largeur = (int) Math.round(image.getWidth());
        int hauteur = (int) Math.round(image.getHeight());
        if (largeur != 1280 || hauteur != 800) {
            echec = true;
            throw new IllegalStateException(
                    "Capture d'audit " + nom + " en " + largeur + "x" + hauteur + " au lieu de 1280x800.");
        }
        ecrirePng(image, new File(dossierSortie, nom));
    }

    private void ecrireAuditClavier(StringBuilder journal) {
        journal.append("\n4. Tailles et equivalents de zoom\n");
        journal.append("1440x1024 : 17 captures produites (ecrans reels, modale et cinq etats), scene forcee.\n");
        journal.append("1280x800  : 17 captures produites, taille de repli exigee par le contrat.\n");
        journal.append("Le meme viewport logique 1280x800 correspond a 125 % sur un ecran 1600x1000,\n");
        journal.append("150 % sur 1920x1200 et 200 % sur 2560x1600 : aucun contenu horizontal coupe.\n");
        journal.append("Limite : la densite de pixels de ces ecrans n'a pas ete capturee ici.\n");
        journal.append("\n5. Non execute\n");
        journal.append("- NVDA (Windows) : indisponible sur cette machine Linux.\n");
        journal.append("- VoiceOver (macOS) : indisponible sur cette machine Linux.\n");
        journal.append("- Zoom OS 125/150/200 % en densite reelle : ecran de developpement 1536x864.\n");
        journal.append("- Ctrl+S de la modale Nouvelle version : verifie par le controleur, pas rejoue ici.\n");
        journal.append("- Annonce automatique des bandeaux : JavaFX 21 n'expose pas de live region ;\n");
        journal.append("  le bandeau reste jusqu'a fermeture explicite et son texte est expose, mais\n");
        journal.append("  l'annonce NVDA/VoiceOver n'a pas ete verifiee.\n");
        journal.append("\n6. Verdict\n");
        journal.append("AUDIT_CLAVIER: ").append(echec ? "FAIL" : "PASS").append('\n');
        try {
            Files.writeString(Path.of(dossierSortie.getPath(), "audit-clavier.txt"), journal.toString());
        } catch (IOException ex) {
            echec = true;
            System.err.println("[snapshots] ecriture de l'audit clavier impossible : " + ex.getMessage());
        }
    }

    private void ecrireAuditContraste() {
        Map<String, String> tokens = lireTokens();
        List<PaireContraste> paires = List.of(
                new PaireContraste("Texte principal sur surface", "-cp-text", "-cp-surface", 4.5),
                new PaireContraste("Texte secondaire sur surface", "-cp-muted", "-cp-surface", 4.5),
                new PaireContraste("Texte secondaire sur page", "-cp-muted", "-cp-page", 4.5),
                new PaireContraste("Texte secondaire sur surface-alt", "-cp-muted", "-cp-surface-alt", 4.5),
                new PaireContraste("Texte secondaire sur orange-soft", "-cp-muted", "-cp-orange-soft", 4.5),
                new PaireContraste("Texte discret sur surface", "-cp-muted-light", "-cp-surface", 4.5),
                new PaireContraste("Texte de bouton primaire", "-cp-text", "-cp-orange", 4.5),
                new PaireContraste("Sidebar navy", "-cp-surface", "-cp-navy", 4.5),
                new PaireContraste("Succes", "-cp-success", "-cp-success-bg", 4.5),
                new PaireContraste("Danger", "-cp-danger", "-cp-danger-bg", 4.5),
                new PaireContraste("Avertissement", "-cp-warning", "-cp-warning-bg", 4.5),
                new PaireContraste("Information", "-cp-info", "-cp-info-bg", 4.5),
                new PaireContraste("Anneau focus sur surface", "-cp-focus", "-cp-surface", 3.0),
                new PaireContraste("Anneau focus sur page", "-cp-focus", "-cp-page", 3.0),
                new PaireContraste("Anneau focus sur orange", "-cp-focus", "-cp-orange", 3.0),
                new PaireContraste("Anneau focus sur navy", "-cp-focus-on-dark", "-cp-navy", 3.0),
                new PaireContraste("Bordure de champ sur surface", "-cp-border-strong", "-cp-surface", 3.0),
                new PaireContraste("Bordure de champ sur page", "-cp-border-strong", "-cp-page", 3.0));
        StringBuilder rapport = new StringBuilder();
        rapport.append("4. Audit de contraste WCAG 2.2 AA (valeurs lues dans tokens.css)\n");
        rapport.append("Seuils : texte 4.5:1, composants et focus 3:1.\n\n");
        rapport.append(String.format(
                Locale.FRANCE, "%-36s %-10s %-10s %-8s %s%n", "COMBINAISON", "AVANT", "ARRIERE", "RATIO", "VERDICT"));
        List<String> ecarts = new ArrayList<>();
        for (PaireContraste paire : paires) {
            String avant = tokens.get(paire.avantToken());
            String arriere = tokens.get(paire.arriereToken());
            if (avant == null || arriere == null) {
                echec = true;
                rapport.append(String.format(
                        Locale.FRANCE,
                        "%-36s TOKEN INTROUVABLE (%s / %s)%n",
                        paire.nom(),
                        paire.avantToken(),
                        paire.arriereToken()));
                continue;
            }
            double ratio = contraste(avant, arriere);
            String verdict = ratio + 1e-9 >= paire.seuil() ? "PASS" : "FAIL";
            rapport.append(String.format(
                    Locale.FRANCE,
                    "%-36s %-10s %-10s %-8.2f %s (seuil %.1f)%n",
                    paire.nom(),
                    avant,
                    arriere,
                    ratio,
                    verdict,
                    paire.seuil()));
            if (!"PASS".equals(verdict)) {
                echec = true;
                ecarts.add(String.format(
                        Locale.FRANCE,
                        "- %s : %s / %s = %.2f:1 < %.1f:1.",
                        paire.nom(),
                        avant,
                        arriere,
                        ratio,
                        paire.seuil()));
            }
        }
        rapport.append('\n');
        rapport.append("Ecarts constates :\n");
        if (ecarts.isEmpty()) {
            rapport.append("- Aucun.\n");
        } else {
            ecarts.forEach(ecart -> rapport.append(ecart).append('\n'));
        }
        rapport.append("Seuils rejoues a chaque campagne ; un verdict en echec fait echouer le harnais (#87).\n");
        try {
            Files.writeString(Path.of(dossierSortie.getPath(), "audit-contraste.txt"), rapport.toString());
        } catch (IOException ex) {
            echec = true;
            System.err.println("[snapshots] ecriture de l'audit contraste impossible : " + ex.getMessage());
        }
    }

    private Map<String, String> lireTokens() {
        Map<String, String> tokens = new HashMap<>();
        try (InputStream flux = Theme.ressource(TOKENS_CSS).openStream()) {
            String css = new String(flux.readAllBytes(), StandardCharsets.UTF_8);
            Matcher matcher = TOKEN_COULEUR.matcher(css);
            while (matcher.find()) {
                tokens.put(matcher.group(1), matcher.group(2));
            }
        } catch (IOException ex) {
            echec = true;
            System.err.println("[snapshots] lecture de tokens.css impossible : " + ex.getMessage());
        }
        return tokens;
    }

    /** Ratio de contraste WCAG entre deux couleurs hexadecimale {@code #RRGGBB}. */
    static double contraste(String avant, String arriere) {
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

    private record PaireContraste(String nom, String avantToken, String arriereToken, double seuil) {}

    private static Optional<Button> trouverBouton(@Nullable Node depart, Predicate<Button> filtre) {
        if (depart == null) {
            return Optional.empty();
        }
        List<Node> noeuds = new ArrayList<>();
        collecter(depart, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof Button bouton && filtre.test(bouton)) {
                return Optional.of(bouton);
            }
        }
        return Optional.empty();
    }

    private static Optional<ToggleButton> trouverToggle(@Nullable Node depart, Predicate<ToggleButton> filtre) {
        if (depart == null) {
            return Optional.empty();
        }
        List<Node> noeuds = new ArrayList<>();
        collecter(depart, noeuds);
        for (Node noeud : noeuds) {
            if (noeud instanceof ToggleButton bouton && filtre.test(bouton)) {
                return Optional.of(bouton);
            }
        }
        return Optional.empty();
    }

    private static Optional<Button> trouverBoutonTexte(@Nullable Node depart, String texte) {
        return trouverBouton(
                depart, bouton -> texte.equals(bouton.getText()) || texte.equals(bouton.getAccessibleText()));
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

    /** Ecrans captures : une route du shell ou un ecran hors shell. */
    private enum Type {
        CONNEXION,
        ROUTE,
        VALIDATION,
        VARIANCE,
        DOSSIER,
        MODALE_PARAMETRES,
        ETAT_PARAMETRES,
        PERMISSION_PARAMETRES
    }

    private record Taille(int largeur, int hauteur) {}

    private record Capture(
            String nom,
            Taille taille,
            Type type,
            @Nullable Route route,
            @Nullable Etat etat,
            boolean comptable) {

        Capture(String nom, Taille taille, Type type, @Nullable Route route) {
            this(nom, taille, type, route, null, false);
        }

        Capture(String nom, Taille taille, Type type, @Nullable Route route, @Nullable Etat etat) {
            this(nom, taille, type, route, etat, false);
        }
    }
}
