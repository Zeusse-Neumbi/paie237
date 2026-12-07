package cm.paie237.ui.controller;

import cm.paie237.application.dto.EntrepriseDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.config.AppConfig;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.Role;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Navigation;
import cm.paie237.ui.Route;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.NavItem;
import cm.paie237.ui.component.PeriodSelector;
import cm.paie237.ui.component.TopBar;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Controleur du shell : navigation laterale, barre haute, session et periode globales. */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class ShellController {

    private static final Logger LOG = LoggerFactory.getLogger(ShellController.class);
    private static final String DASHBOARD_FXML = "/cm/paie237/ui/view/dashboard.fxml";
    private static final String EMPLOYES_FXML = "/cm/paie237/ui/view/employes.fxml";
    private static final String CALCUL_FXML = "/cm/paie237/ui/view/calcul.fxml";
    private static final String ETAT_FXML = "/cm/paie237/ui/view/etat.fxml";
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE);

    private final Navigation navigation;
    private final Session session;
    private final AppConfig config;
    private final Map<Route, NavItem> navigationItems = new EnumMap<>(Route.class);

    @FXML
    private BorderPane racine;

    @FXML
    private VBox navBox;

    @FXML
    private VBox companyCard;

    @FXML
    private Label companyName;

    @FXML
    private Label companyPlace;

    @FXML
    private VBox topbarSlot;

    @FXML
    private StackPane contenuHote;

    @FXML
    private StackPane overlayHost;

    @FXML
    private ScrollPane defilement;

    @FXML
    private Button deconnexionButton;

    @FXML
    private Label majLabel;

    @FXML
    private Label deviseLabel;

    private TopBar topbar;
    private PeriodSelector periodSelector;
    private Button boutonNotifications;
    private Label badgeNotifications;
    private List<PeriodePaieDto> periodes = List.of();
    private @Nullable PeriodePaieDto periodeCourante;
    private Route routeCourante = Route.TABLEAU_DE_BORD;

    public ShellController(Navigation navigation, Session session, AppConfig config) {
        this.navigation = navigation;
        this.session = session;
        this.config = config;
    }

    @FXML
    private void initialize() {
        periodes = chargerPeriodes();
        periodeCourante = periodes.isEmpty() ? null : periodes.getFirst();
        configurerEntreprise();
        configurerNavigation();
        configurerTopbar();
        deviseLabel.setText(
                config.parametreApplicationService().modeDemonstration()
                        ? "Données de démonstration · FCFA (XAF)"
                        : "FCFA (XAF)");
        racine.addEventFilter(KeyEvent.KEY_PRESSED, this::gererTouche);
        mettreAJourSelecteur();
        ouvrirRoute(Route.TABLEAU_DE_BORD);
    }

    /**
     * Charge les periodes et ouvre la periode courante sur une installation neuve.
     * Le jeu de demonstration garde son comportement : la liste n'est pas vide et la
     * periode la plus recente reste selectionnee.
     */
    private List<PeriodePaieDto> chargerPeriodes() {
        List<PeriodePaieDto> disponibles =
                new ArrayList<>(config.periodePaieService().lister(session));
        if (disponibles.isEmpty()) {
            disponibles.add(PeriodePaieDto.depuis(config.periodePaieService().courante(session)));
        }
        return disponibles;
    }

    private void configurerEntreprise() {
        config.entrepriseService().charger().ifPresentOrElse(this::afficherEntreprise, () -> {
            companyCard.setVisible(false);
            companyCard.setManaged(false);
        });
    }

    private void afficherEntreprise(EntrepriseDto entreprise) {
        companyName.setText(entreprise.nom().toUpperCase(Locale.FRANCE));
        @Nullable String ville = entreprise.ville();
        companyPlace.setText(ville == null || ville.isBlank() ? "Cameroun" : ville + ", Cameroun");
    }

    private void configurerNavigation() {
        deconnexionButton.setGraphic(new Icon(IconName.DECONNEXION, 16));
        deconnexionButton.setOnAction(evenement -> seDeconnecter());
        for (Route route : Route.values()) {
            NavItem item = new NavItem(route.icone(), route.libelle());
            item.setOnAction(evenement -> ouvrirRoute(route));
            navigationItems.put(route, item);
            navBox.getChildren().add(item);
        }
    }

    private void configurerTopbar() {
        topbar = new TopBar(Route.TABLEAU_DE_BORD.libelle());
        periodSelector = new PeriodSelector("Aucune période", PeriodSelector.Etat.BROUILLON);
        periodSelector.setOnAction(evenement -> afficherMenuPeriodes());

        boutonNotifications = new Button();
        boutonNotifications.setGraphic(new Icon(IconName.CLOCHE, 18));
        boutonNotifications.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        boutonNotifications.setAccessibleText("Notifications : aucune alerte");
        boutonNotifications.setOnAction(evenement -> ouvrirRoute(Route.EMPLOYES));

        badgeNotifications = new Label("0");
        badgeNotifications.getStyleClass().add("notification-badge");
        badgeNotifications.setMouseTransparent(true);
        badgeNotifications.setVisible(false);
        badgeNotifications.setManaged(false);
        StackPane notifications = new StackPane(boutonNotifications, badgeNotifications);
        notifications.setMinSize(40, 40);
        notifications.setPrefSize(40, 40);
        notifications.setMaxSize(40, 40);
        StackPane.setAlignment(badgeNotifications, Pos.TOP_RIGHT);
        badgeNotifications.setTranslateX(4);
        badgeNotifications.setTranslateY(-4);

        Region separateur = new Region();
        separateur.getStyleClass().add("topbar-separator");

        topbar.actions().getChildren().addAll(periodSelector, notifications, separateur, blocUtilisateur());
        topbarSlot.getChildren().add(topbar);
    }

    private HBox blocUtilisateur() {
        Label avatar = new Label(initiales(session.nomComplet()));
        avatar.getStyleClass().add("avatar");
        Label nom = new Label(session.nomComplet());
        nom.getStyleClass().add("user-name");
        Label role = new Label(libelleRole(session.role()));
        role.getStyleClass().add("user-role");
        VBox textes = new VBox(1, nom, role);
        textes.setAlignment(Pos.CENTER_LEFT);
        textes.setMaxHeight(Region.USE_PREF_SIZE);
        HBox bloc = new HBox(10, avatar, textes);
        bloc.getStyleClass().add("user-block");
        bloc.setAlignment(Pos.CENTER_LEFT);
        return bloc;
    }

    private void mettreAJourSelecteur() {
        PeriodePaieDto courante = periodeCourante;
        if (courante == null) {
            periodSelector.setPeriode("Aucune période");
            periodSelector.setEtat(PeriodSelector.Etat.BROUILLON);
            periodSelector.setDisable(true);
            return;
        }
        periodSelector.setDisable(false);
        periodSelector.setPeriode(courante.libelle());
        periodSelector.setEtat(etatPeriode(courante.statut()));
    }

    private void afficherMenuPeriodes() {
        if (periodes.isEmpty()) {
            return;
        }
        PeriodePaieDto courante = periodeCourante;
        ContextMenu menu = new ContextMenu();
        ToggleGroup groupe = new ToggleGroup();
        for (PeriodePaieDto periode : periodes) {
            RadioMenuItem item = new RadioMenuItem(periode.libelle() + " · " + libelleStatut(periode.statut()));
            item.setToggleGroup(groupe);
            item.setSelected(courante != null && Objects.equals(periode.id(), courante.id()));
            item.setOnAction(evenement -> selectionnerPeriode(periode));
            menu.getItems().add(item);
        }
        menu.show(periodSelector, Side.BOTTOM, 0, 6);
    }

    private void selectionnerPeriode(PeriodePaieDto periode) {
        periodeCourante = periode;
        mettreAJourSelecteur();
        ouvrirRoute(routeCourante);
    }

    private void ouvrirRoute(Route route) {
        routeCourante = route;
        topbar.setTitre(route.libelle());
        navigationItems.forEach((cle, item) -> item.setActif(cle == route));
        overlayHost.getChildren().clear();
        try {
            Node vue;
            PeriodePaieDto courante = periodeCourante;
            if (courante == null) {
                vue = route == Route.TABLEAU_DE_BORD || route == Route.CALCUL || route == Route.ETAT
                        ? construireSansPeriode()
                        : construireEcranAVenir(route);
            } else {
                vue = switch (route) {
                    case TABLEAU_DE_BORD -> chargerTableauDeBord(courante);
                    case EMPLOYES -> chargerEmployes(courante);
                    case CALCUL -> chargerCalcul(courante);
                    case ETAT -> chargerEtat(courante);
                    case ELEMENTS, FICHES, PARAMETRES -> construireEcranAVenir(route);
                };
            }
            contenuHote.getChildren().setAll(vue);
            defilement.setVvalue(0);
            mettreAJourDate();
        } catch (RuntimeException ex) {
            LOG.error("Chargement de l'ecran {} impossible", route, ex);
            contenuHote.getChildren().setAll(construireErreur(ex));
        }
    }

    private Node chargerEmployes(@Nullable PeriodePaieDto periode) {
        EmployesController controleur = new EmployesController(
                session,
                periode,
                config.employeService(),
                config.contratService(),
                config.paieService(),
                overlayHost,
                this::retourConnexion);
        return navigation.chargerVue(EMPLOYES_FXML, controleur);
    }

    private Node chargerTableauDeBord(PeriodePaieDto periode) {
        DashboardController controleur = new DashboardController(
                session,
                periode,
                config.tableauBordService(),
                config.paieService(),
                this::ouvrirRoute,
                this::mettreAJourAlertes,
                this::mettreAJourDate,
                this::retourConnexion);
        return navigation.chargerVue(DASHBOARD_FXML, controleur);
    }

    private Node chargerCalcul(PeriodePaieDto periode) {
        CalculController controleur = new CalculController(
                session,
                periode,
                config.controlePaieService(),
                config.paieService(),
                config.etatPaieService(),
                this::ouvrirRoute,
                this::mettreAJourPeriode,
                this::retourConnexion);
        return navigation.chargerVue(CALCUL_FXML, controleur);
    }

    private Node chargerEtat(PeriodePaieDto periode) {
        EtatPaiesController controleur = new EtatPaiesController(
                session,
                periode,
                config.etatPaieService(),
                overlayHost,
                this::ouvrirRoute,
                this::mettreAJourPeriode,
                this::retourConnexion);
        return navigation.chargerVue(ETAT_FXML, controleur);
    }

    private void mettreAJourPeriode(PeriodePaieDto periode) {
        periodeCourante = periode;
        List<PeriodePaieDto> nouvelles;
        try {
            nouvelles = new ArrayList<>(config.periodePaieService().lister(session));
        } catch (AccesRefuseException ex) {
            retourConnexion();
            return;
        }
        boolean presente = nouvelles.stream().anyMatch(candidate -> Objects.equals(candidate.id(), periode.id()));
        if (!presente) {
            nouvelles.add(periode);
        }
        periodes = nouvelles;
        mettreAJourSelecteur();
        mettreAJourDate();
    }

    private Node construireSansPeriode() {
        VBox page = new VBox(24);
        page.getStyleClass().add("page");
        Label eyebrow = new Label("VOTRE ESPACE DE TRAVAIL");
        eyebrow.getStyleClass().add("eyebrow");
        Label titre = new Label("Aucune période de paie");
        titre.getStyleClass().add("page-title");
        Label sousTitre = new Label("Les périodes apparaîtront après l'ouverture du premier cycle de paie.");
        sousTitre.getStyleClass().add("page-subtitle");
        EmptyState etat = new EmptyState(
                IconName.CALENDRIER,
                "Le tableau de bord attend une période",
                "Aucune période n'est encore enregistrée. Activez le jeu de démonstration ou ouvrez "
                        + "un cycle de paie pour afficher les indicateurs.");
        etat.ajouterAction("Actualiser", this::rafraichir);
        page.getChildren().addAll(new VBox(4, eyebrow, titre, sousTitre), etat);
        return page;
    }

    private Node construireEcranAVenir(Route route) {
        VBox page = new VBox(24);
        page.getStyleClass().add("page");
        Label eyebrow = new Label("LIVRAISON À VENIR");
        eyebrow.getStyleClass().add("eyebrow");
        Label titre = new Label(route.libelle());
        titre.getStyleClass().add("page-title");
        Label sousTitre = new Label("Cet écran n'est pas encore disponible dans cette version.");
        sousTitre.getStyleClass().add("page-subtitle");
        EmptyState etat = new EmptyState(
                route.icone(),
                "Écran à venir",
                "Cet écran sera livré dans une prochaine version. Aucune donnée simulée, aucun export "
                        + "et aucune action factice ne sont affichés.");
        etat.ajouterAction("Retour au tableau de bord", () -> ouvrirRoute(Route.TABLEAU_DE_BORD));
        page.getChildren().addAll(new VBox(4, eyebrow, titre, sousTitre), etat);
        return page;
    }

    private Node construireErreur(RuntimeException erreur) {
        VBox page = new VBox(24);
        page.getStyleClass().add("page");
        Label titre = new Label("Écran indisponible");
        titre.getStyleClass().add("page-title");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Le chargement a échoué",
                "Une erreur est survenue pendant l'ouverture de l'écran. "
                        + Objects.requireNonNullElse(erreur.getMessage(), "Réessayez."));
        etat.ajouterAction("Réessayer", () -> ouvrirRoute(routeCourante));
        page.getChildren().addAll(titre, etat);
        return page;
    }

    private void rafraichir() {
        try {
            List<PeriodePaieDto> nouvelles = chargerPeriodes();
            Long selection = periodeCourante == null ? null : periodeCourante.id();
            periodes = nouvelles;
            boolean selectionConservee = selection != null
                    && nouvelles.stream().anyMatch(periode -> Objects.equals(periode.id(), selection));
            periodeCourante = selectionConservee ? periodeCourante : nouvelles.getFirst();
            mettreAJourSelecteur();
            ouvrirRoute(routeCourante);
        } catch (AccesRefuseException ex) {
            LOG.warn("Session invalide pendant l'actualisation : retour a la connexion.");
            retourConnexion();
        }
    }

    private void gererTouche(KeyEvent evenement) {
        if (evenement.getCode() == KeyCode.F5) {
            rafraichir();
            evenement.consume();
        }
    }

    private void mettreAJourAlertes(int nombre) {
        boolean visible = nombre > 0;
        badgeNotifications.setText(String.valueOf(nombre));
        badgeNotifications.setVisible(visible);
        badgeNotifications.setManaged(visible);
        boutonNotifications.setAccessibleText(
                nombre == 0 ? "Notifications : aucune alerte" : "Notifications : " + nombre + " alertes");
    }

    private void mettreAJourDate() {
        majLabel.setText("Dernière mise à jour : aujourd'hui à "
                + LocalTime.now(ZoneId.systemDefault()).format(HEURE));
    }

    private void seDeconnecter() {
        config.authentificationService().deconnecter(session);
        navigation.afficherConnexion();
    }

    private void retourConnexion() {
        navigation.afficherConnexion();
    }

    private static String initiales(String nomComplet) {
        StringBuilder initiales = new StringBuilder();
        boolean debutMot = true;
        for (int index = 0; index < nomComplet.length() && initiales.length() < 2; index++) {
            char caractere = nomComplet.charAt(index);
            if (Character.isWhitespace(caractere)) {
                debutMot = true;
            } else if (debutMot) {
                initiales.append(caractere);
                debutMot = false;
            }
        }
        return initiales.isEmpty() ? "?" : initiales.toString().toUpperCase(Locale.FRANCE);
    }

    private static String libelleRole(Role role) {
        return switch (role) {
            case ADMIN -> "Administrateur";
            case COMPTABLE -> "Comptable";
        };
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "Brouillon";
            case CALCULEE -> "Calculé";
            case VALIDEE -> "Validé";
            case CLOTUREE -> "Clôturé";
        };
    }

    private static PeriodSelector.Etat etatPeriode(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> PeriodSelector.Etat.BROUILLON;
            case CALCULEE -> PeriodSelector.Etat.CALCULE;
            case VALIDEE -> PeriodSelector.Etat.VALIDE;
            case CLOTUREE -> PeriodSelector.Etat.CLOTURE;
        };
    }
}
