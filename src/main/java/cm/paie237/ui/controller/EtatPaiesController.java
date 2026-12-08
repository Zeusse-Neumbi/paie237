package cm.paie237.ui.controller;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.EtatPaieVueDto;
import cm.paie237.application.dto.LigneBulletinDto;
import cm.paie237.application.dto.LigneEtatPaieDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RecuValidationDto;
import cm.paie237.application.dto.VariancePaieDto;
import cm.paie237.application.service.EtatPaieService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.model.SensLigne;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.Route;
import cm.paie237.ui.component.ApprovalReceipt;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.Drawer;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.component.MoneyCell;
import cm.paie237.ui.component.VarianceTable;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran Etat des paies : bulletins figes, totaux, variance et validation.
 *
 * <p>La validation est reservee aux administrateurs actifs revalides par le service.
 * Le recu affiche brut, net, cout employeur, effectif, date de paiement et cutoff.
 * L'export ouvre l'ecran Fiches de paie, ou les vrais PDF et classeurs Excel sont
 * prepares et telecharges ; aucun fichier n'est simule depuis cet ecran.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class EtatPaiesController {

    private static final Logger LOG = LoggerFactory.getLogger(EtatPaiesController.class);
    private static final String TOUS_SERVICES = "Tous les services";
    private static final String VALEUR_ABSENTE = "—";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final Session session;
    private final EtatPaieService etatPaieService;
    private final StackPane overlayHost;
    private final Consumer<Route> navigateur;
    private final Consumer<PeriodePaieDto> surPeriodeMiseAJour;
    private final Runnable surSessionExpiree;
    private final ObservableList<LigneEtatPaieDto> lignes = FXCollections.observableArrayList();
    private final Set<String> servicesConnus = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final PauseTransition attenteRecherche = new PauseTransition(Duration.millis(250));
    private final ToggleGroup vues = new ToggleGroup();

    private PeriodePaieDto periode;
    private @Nullable DonneesEtat donnees;
    private @Nullable Drawer drawer;
    private @Nullable Button boutonEffacer;
    private VarianceTable varianceTable;
    private boolean initialise;
    private boolean reinitialisation;
    private boolean miseAJourServices;
    private boolean vueVariance;
    private boolean revueEnCours;
    private @Nullable String messageSucces;

    @FXML
    private VBox racine;

    @FXML
    private Label titreLabel;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private Label statutBadge;

    @FXML
    private Button exporterButton;

    @FXML
    private Button validerButton;

    @FXML
    private Label permissionLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private VBox erreurBox;

    @FXML
    private Label periodeLabel;

    @FXML
    private Label periodeDetailLabel;

    @FXML
    private Label lectureSeuleBadge;

    @FXML
    private StackPane rechercheBox;

    @FXML
    private TextField rechercheField;

    @FXML
    private ComboBox<String> filtreService;

    @FXML
    private Button reinitialiserButton;

    @FXML
    private Label compteurLabel;

    @FXML
    private ToggleButton vueBulletinsButton;

    @FXML
    private ToggleButton vueVarianceButton;

    @FXML
    private Label varianceResumeLabel;

    @FXML
    private VBox tableCard;

    @FXML
    private TableView<LigneEtatPaieDto> table;

    @FXML
    private Label piedLabel;

    @FXML
    private VBox varianceCard;

    @FXML
    private VBox varianceHost;

    @FXML
    private Label variancePiedLabel;

    @FXML
    private VBox emptyStateHost;

    @FXML
    private HBox totauxBar;

    @FXML
    private Label effectifTotalLabel;

    @FXML
    private Label brutTotalLabel;

    @FXML
    private Label retenuesTotalLabel;

    @FXML
    private Label netTotalLabel;

    @FXML
    private Label coutTotalLabel;

    @FXML
    private HBox lectureSeuleHost;

    @FXML
    private VBox recuValideHost;

    public EtatPaiesController(
            Session session,
            PeriodePaieDto periode,
            EtatPaieService etatPaieService,
            StackPane overlayHost,
            Consumer<Route> navigateur,
            Consumer<PeriodePaieDto> surPeriodeMiseAJour,
            Runnable surSessionExpiree) {
        this.session = session;
        this.periode = periode;
        this.etatPaieService = etatPaieService;
        this.overlayHost = overlayHost;
        this.navigateur = navigateur;
        this.surPeriodeMiseAJour = surPeriodeMiseAJour;
        this.surSessionExpiree = surSessionExpiree;
    }

    @FXML
    private void initialize() {
        titreLabel.setText("État des paies");
        sousTitreLabel.setText("Contrôlez les bulletins figés, les écarts et la validation.");
        racine.setAccessibleText("État des paies de " + periode.libelle());
        reinitialiserButton.setAccessibleHelp("Réinitialise la recherche et le filtre de service.");
        exporterButton.setGraphic(new Icon(IconName.TELECHARGER, 16));
        validerButton.setGraphic(new Icon(IconName.COCHE, 16));
        configurerRecherche();
        configurerFiltres();
        configurerTable();
        configurerVues();
        construireSquelette();
        initialise = true;
        charger();
    }

    private void configurerRecherche() {
        Icon loupe = new Icon(IconName.RECHERCHE, 16);
        loupe.getStyleClass().add("search-icon");
        StackPane.setAlignment(loupe, Pos.CENTER_LEFT);
        StackPane.setMargin(loupe, new Insets(0, 0, 0, 12));

        boutonEffacer = new Button();
        boutonEffacer.setGraphic(new Icon(IconName.FERMER, 14));
        boutonEffacer.getStyleClass().addAll("btn", "btn-icon", "btn-ghost");
        boutonEffacer.setMinSize(36, 36);
        boutonEffacer.setPrefSize(36, 36);
        boutonEffacer.setMaxSize(36, 36);
        boutonEffacer.setAccessibleText("Effacer la recherche");
        boutonEffacer.setVisible(false);
        boutonEffacer.setManaged(false);
        boutonEffacer.setOnAction(evenement -> {
            rechercheField.clear();
            rechercheField.requestFocus();
        });
        StackPane.setAlignment(boutonEffacer, Pos.CENTER_RIGHT);
        StackPane.setMargin(boutonEffacer, new Insets(0, 2, 0, 0));

        rechercheBox.getChildren().addAll(loupe, boutonEffacer);
        rechercheField.getStyleClass().add("search-field");
        attenteRecherche.setOnFinished(evenement -> appliquerFiltres());
        rechercheField.textProperty().addListener((observable, ancien, nouveau) -> {
            boolean rempli = nouveau != null && !nouveau.isBlank();
            if (boutonEffacer != null) {
                boutonEffacer.setVisible(rempli);
                boutonEffacer.setManaged(rempli);
            }
            if (initialise && !reinitialisation) {
                attenteRecherche.playFromStart();
            }
        });
        rechercheField.setOnAction(evenement -> {
            attenteRecherche.stop();
            appliquerFiltres();
        });
    }

    private void configurerFiltres() {
        filtreService.getItems().setAll(TOUS_SERVICES);
        filtreService.setValue(TOUS_SERVICES);
        filtreService.valueProperty().addListener((observable, ancien, nouveau) -> {
            if (initialise && !miseAJourServices && !reinitialisation) {
                appliquerFiltres();
            }
        });
    }

    private void configurerTable() {
        TableColumn<LigneEtatPaieDto, LigneEtatPaieDto> employe = new TableColumn<>("Employé");
        employe.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        employe.setCellFactory(colonne -> new EmployeCell());
        employe.setPrefWidth(250);
        employe.setMinWidth(200);

        TableColumn<LigneEtatPaieDto, String> service = new TableColumn<>("Service");
        service.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(
                donnees.getValue().service() == null
                        ? VALEUR_ABSENTE
                        : donnees.getValue().service()));
        service.setPrefWidth(150);
        service.setMinWidth(110);

        TableColumn<LigneEtatPaieDto, BigDecimal> brut = new TableColumn<>("Brut (FCFA)");
        brut.setCellValueFactory(donnees ->
                new ReadOnlyObjectWrapper<>(donnees.getValue().bulletin().brut()));
        brut.setCellFactory(colonne -> new MoneyCell<>());
        brut.setPrefWidth(140);
        brut.setMinWidth(120);

        TableColumn<LigneEtatPaieDto, BigDecimal> retenues = new TableColumn<>("Retenues (FCFA)");
        retenues.setCellValueFactory(donnees ->
                new ReadOnlyObjectWrapper<>(donnees.getValue().bulletin().totalRetenues()));
        retenues.setCellFactory(colonne -> new MoneyCell<>());
        retenues.setPrefWidth(140);
        retenues.setMinWidth(120);

        TableColumn<LigneEtatPaieDto, BigDecimal> net = new TableColumn<>("Net à payer (FCFA)");
        net.setCellValueFactory(donnees ->
                new ReadOnlyObjectWrapper<>(donnees.getValue().bulletin().net()));
        net.setCellFactory(colonne -> {
            MoneyCell<LigneEtatPaieDto> cellule = new MoneyCell<>();
            return cellule;
        });
        net.setPrefWidth(160);
        net.setMinWidth(130);

        TableColumn<LigneEtatPaieDto, LigneEtatPaieDto> fiche = new TableColumn<>("Fiche");
        fiche.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        fiche.setCellFactory(colonne -> new FicheCell(this::ouvrirFiche));
        fiche.setSortable(false);
        fiche.setPrefWidth(100);
        fiche.setMinWidth(90);

        table.getColumns().setAll(List.of(employe, service, brut, retenues, net, fiche));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(48);
        table.setItems(lignes);
        table.setOnKeyPressed(evenement -> {
            if (evenement.getCode() == KeyCode.ENTER) {
                LigneEtatPaieDto selection = table.getSelectionModel().getSelectedItem();
                if (selection != null) {
                    ouvrirFiche(selection);
                    evenement.consume();
                }
            }
        });
        table.setOnMouseClicked(evenement -> {
            LigneEtatPaieDto selection = table.getSelectionModel().getSelectedItem();
            if (evenement.getClickCount() == 2 && selection != null) {
                ouvrirFiche(selection);
            }
        });
        table.sceneProperty().addListener((observable, ancienne, nouvelle) -> {
            table.prefHeightProperty().unbind();
            if (nouvelle != null) {
                table.prefHeightProperty()
                        .bind(Bindings.max(200, nouvelle.heightProperty().subtract(640)));
            }
        });

        varianceTable = new VarianceTable(this::marquerRevue);
        varianceTable.setPrefHeight(440);
        varianceHost.getChildren().setAll(varianceTable);
    }

    private void configurerVues() {
        vueBulletinsButton.setToggleGroup(vues);
        vueVarianceButton.setToggleGroup(vues);
        vues.selectedToggleProperty().addListener((observable, ancien, nouveau) -> {
            if (nouveau == null) {
                vueBulletinsButton.setSelected(true);
                return;
            }
            vueVariance = nouveau.equals(vueVarianceButton);
            appliquerFiltres();
        });
    }

    @FXML
    private void onVueBulletins() {
        vueBulletinsButton.setSelected(true);
    }

    @FXML
    private void onVueVariance() {
        vueVarianceButton.setSelected(true);
    }

    @FXML
    private void onReinitialiser() {
        reinitialisation = true;
        rechercheField.clear();
        filtreService.setValue(TOUS_SERVICES);
        reinitialisation = false;
        attenteRecherche.stop();
        if (boutonEffacer != null) {
            boutonEffacer.setVisible(false);
            boutonEffacer.setManaged(false);
        }
        appliquerFiltres();
        rechercheField.requestFocus();
    }

    @FXML
    private void onExporter() {
        DonneesEtat courant = donnees;
        if (courant == null || !courant.vue().calculee()) {
            afficherBanner(Banner.Variante.INFO, "Calculez d'abord la paie avant de préparer un export.");
            return;
        }
        navigateur.accept(Route.FICHES);
    }

    private void charger() {
        long periodeId = periode.id();
        afficherChargement();
        Task<DonneesEtat> tache = new Task<>() {
            @Override
            protected DonneesEtat call() {
                return new DonneesEtat(
                        etatPaieService.etat(periodeId, session), etatPaieService.recuValidation(periodeId, session));
            }
        };
        tache.setOnSucceeded(evenement -> {
            DonneesEtat chargees = tache.getValue();
            periode = chargees.vue().periode();
            surPeriodeMiseAJour.accept(periode);
            afficher(chargees);
        });
        tache.setOnFailed(evenement -> afficherErreur(tache.getException()));
        demarrer(tache, "etat-paies-237");
    }

    private void afficher(DonneesEtat chargees) {
        donnees = chargees;
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        mettreAJourBadge();
        mettreAJourEntete(chargees);
        varianceTable.setLectureSeule(chargees.vue().lectureSeule());
        mettreAJourPermissions(chargees.recu());
        mettreAJourTotaux(chargees.vue());
        remplirServices(chargees.vue().lignes());
        messageHost.getChildren().clear();
        if (messageSucces != null) {
            afficherBanner(Banner.Variante.SUCCES, messageSucces);
            messageSucces = null;
        }
        if (!chargees.vue().calculee()) {
            afficherEtatNonCalcule();
            return;
        }
        emptyStateHost.setVisible(false);
        emptyStateHost.setManaged(false);
        vueBulletinsButton.setDisable(false);
        vueVarianceButton.setDisable(false);
        appliquerFiltres();
    }

    private void mettreAJourEntete(DonneesEtat chargees) {
        EtatPaieVueDto vue = chargees.vue();
        periodeLabel.setText(vue.periode().libelle().toUpperCase(Locale.FRANCE) + " · "
                + vue.lignes().size() + (vue.lignes().size() == 1 ? " BULLETIN" : " BULLETINS") + " · FCFA (XAF)");
        periodeDetailLabel.setText("Période du " + DATE.format(vue.periode().dateDebut()) + " au "
                + DATE.format(vue.periode().dateFin()) + " · "
                + libelleStatut(vue.periode().statut()));
        boolean lectureSeule = vue.lectureSeule();
        lectureSeuleBadge.setVisible(lectureSeule);
        lectureSeuleBadge.setManaged(lectureSeule);
        lectureSeuleHost.setVisible(lectureSeule);
        lectureSeuleHost.setManaged(lectureSeule);
        lectureSeuleHost.getChildren().clear();
        recuValideHost.setVisible(lectureSeule);
        recuValideHost.setManaged(lectureSeule);
        recuValideHost.getChildren().clear();
        if (lectureSeule) {
            Banner banniere = new Banner(
                    Banner.Variante.INFO,
                    "Période " + libelleStatut(vue.periode().statut())
                            + " : la paie est en lecture seule. La validation et la clôture sont deux étapes "
                            + "distinctes ; aucune réouverture ni régularisation n'est disponible dans cette version.");
            banniere.setFermable(false);
            HBox.setHgrow(banniere, Priority.ALWAYS);
            Button fiches = boutonSecondaire("Voir les fiches");
            fiches.setMinWidth(Region.USE_PREF_SIZE);
            String aide = "Ouvrir les documents PDF et Excel de la période.";
            fiches.setAccessibleHelp(aide);
            Tooltip.install(fiches, new Tooltip(aide));
            fiches.setOnAction(evenement -> navigateur.accept(Route.FICHES));
            lectureSeuleHost.getChildren().addAll(banniere, fiches);
            Label titreRecu = new Label("Reçu de validation");
            titreRecu.getStyleClass().add("card-title");
            recuValideHost.getChildren().setAll(titreRecu, new ApprovalReceipt(chargees.recu()));
        }
        String resume = vue.variances().isEmpty()
                ? "Aucun écart significatif"
                : vue.variances().size() + " écart(s) · " + vue.variancesNonRevues() + " non revu(s)";
        varianceResumeLabel.setText(resume);
    }

    private void mettreAJourPermissions(RecuValidationDto recu) {
        boolean administrateur = recu.administrateur();
        boolean calculable = recu.periode().statut() == StatutPeriode.CALCULEE;
        validerButton.setDisable(!administrateur || !calculable);
        String aide;
        if (!administrateur) {
            aide = "Accès réservé aux administrateurs : la validation est désactivée.";
        } else if (!calculable) {
            aide = switch (recu.periode().statut()) {
                case BROUILLON -> "Calculez d'abord la paie avant de la valider.";
                case VALIDEE -> "La paie est déjà validée et en lecture seule.";
                case CLOTUREE -> "La paie est clôturée et en lecture seule.";
                case CALCULEE -> "La validation est disponible.";
            };
        } else {
            aide = recu.peutValider()
                    ? "Ouvrir le reçu puis confirmer la validation de la paie."
                    : Objects.requireNonNullElse(recu.motifBlocage(), "La validation est bloquée.");
        }
        validerButton.setAccessibleHelp(aide);
        Tooltip.install(validerButton, new Tooltip(aide));
        permissionLabel.setVisible(!administrateur);
        permissionLabel.setManaged(!administrateur);
        permissionLabel.setText("Accès réservé aux administrateurs : vous pouvez consulter l'état et les écarts, "
                + "mais pas valider la paie.");
        exporterButton.setDisable(recu.effectif() == 0);
        if (recu.effectif() == 0) {
            Tooltip.install(exporterButton, new Tooltip("Calculez d'abord la paie avant de préparer un export."));
        } else {
            Tooltip.install(exporterButton, new Tooltip("Ouvrir les documents PDF et Excel de la période."));
        }
    }

    private void mettreAJourTotaux(EtatPaieVueDto vue) {
        boolean calculee = vue.calculee();
        totauxBar.setVisible(calculee);
        totauxBar.setManaged(calculee);
        if (!calculee) {
            return;
        }
        effectifTotalLabel.setText(String.valueOf(vue.lignes().size()));
        brutTotalLabel.setText(MoneyCell.formater(vue.totaux().totalBrut()) + " FCFA");
        retenuesTotalLabel.setText(MoneyCell.formater(vue.totaux().totalRetenues()) + " FCFA");
        netTotalLabel.setText(MoneyCell.formater(vue.totaux().totalNet()) + " FCFA");
        coutTotalLabel.setText(MoneyCell.formater(vue.totaux().totalCoutEmployeur()) + " FCFA");
    }

    private void afficherEtatNonCalcule() {
        tableCard.setVisible(false);
        tableCard.setManaged(false);
        varianceCard.setVisible(false);
        varianceCard.setManaged(false);
        vueBulletinsButton.setDisable(true);
        vueVarianceButton.setDisable(true);
        totauxBar.setVisible(false);
        totauxBar.setManaged(false);
        compteurLabel.setText("Aucun bulletin");
        piedLabel.setText("La paie n'est pas encore calculée");
        emptyStateHost.setVisible(true);
        emptyStateHost.setManaged(true);
        EmptyState etat = new EmptyState(
                IconName.CALCUL,
                "La paie n'est pas encore calculée",
                "Calculez d'abord la paie de " + periode.libelle()
                        + " pour afficher les bulletins, les totaux et la variance.");
        etat.ajouterAction("Aller au calcul", () -> navigateur.accept(Route.CALCUL));
        emptyStateHost.getChildren().setAll(etat);
    }

    private void appliquerFiltres() {
        DonneesEtat courant = donnees;
        if (courant == null) {
            return;
        }
        EtatPaieVueDto vue = courant.vue();
        if (!vue.calculee()) {
            return;
        }
        if (vueVariance) {
            afficherVariance(vue);
        } else {
            afficherBulletins(vue);
        }
    }

    private void afficherBulletins(EtatPaieVueDto vue) {
        List<LigneEtatPaieDto> filtrees = vue.lignes().stream()
                .filter(this::correspondAuFiltre)
                .sorted(Comparator.comparing(LigneEtatPaieDto::matricule, String.CASE_INSENSITIVE_ORDER))
                .toList();
        boolean aucunResultat = filtrees.isEmpty();
        tableCard.setVisible(!aucunResultat);
        tableCard.setManaged(!aucunResultat);
        varianceCard.setVisible(false);
        varianceCard.setManaged(false);
        emptyStateHost.setVisible(aucunResultat);
        emptyStateHost.setManaged(aucunResultat);
        if (aucunResultat) {
            EmptyState etat = new EmptyState(
                    IconName.RECHERCHE,
                    "Aucun bulletin ne correspond à ces filtres.",
                    "Modifiez la recherche ou le service, ou réinitialisez les filtres.");
            etat.ajouterAction("Réinitialiser", this::onReinitialiser);
            emptyStateHost.getChildren().setAll(etat);
        } else {
            lignes.setAll(filtrees);
            table.scrollTo(0);
        }
        String compteur = filtrees.size() + (filtrees.size() == 1 ? " bulletin" : " bulletins");
        if (filtresActifs()) {
            compteur += " · filtres actifs";
        }
        compteurLabel.setText(compteur);
        piedLabel.setText(filtrees.size()
                + (filtrees.size() == 1 ? " bulletin affiché" : " bulletins affichés")
                + (filtresActifs() ? " · résultats filtrés" : " · Faites défiler la liste"));
    }

    private void afficherVariance(EtatPaieVueDto vue) {
        List<VariancePaieDto> filtrees =
                vue.variances().stream().filter(this::correspondAuFiltre).toList();
        tableCard.setVisible(false);
        tableCard.setManaged(false);
        varianceCard.setVisible(true);
        varianceCard.setManaged(true);
        emptyStateHost.setVisible(false);
        emptyStateHost.setManaged(false);
        varianceTable.setDonnees(filtrees);
        if (filtrees.isEmpty()) {
            EmptyState etat = new EmptyState(
                    IconName.ETAT,
                    vue.periodePrecedente() == null
                            ? "Aucune période précédente calculée"
                            : "Aucune variance à examiner",
                    vue.periodePrecedente() == null
                            ? "La comparaison sera disponible dès qu'une période précédente aura des bulletins figés."
                            : "Aucun écart significatif ne correspond aux filtres ou à la période précédente.");
            varianceHost.getChildren().setAll(etat);
        } else {
            varianceHost.getChildren().setAll(varianceTable);
        }
        String compteur = filtrees.size() + (filtrees.size() == 1 ? " écart" : " écarts");
        if (filtresActifs()) {
            compteur += " · filtres actifs";
        }
        compteurLabel.setText(compteur);
        variancePiedLabel.setText(compteur + " · " + vue.variancesNonRevues() + " non revu(s)");
    }

    private boolean correspondAuFiltre(LigneEtatPaieDto ligne) {
        String terme = rechercheField.getText();
        boolean termeOk = terme == null
                || terme.isBlank()
                || ligne.nomComplet().toLowerCase(Locale.FRANCE).contains(terme.toLowerCase(Locale.FRANCE))
                || ligne.matricule().toLowerCase(Locale.FRANCE).contains(terme.toLowerCase(Locale.FRANCE));
        String service = filtreService.getValue();
        boolean serviceOk =
                service == null || TOUS_SERVICES.equals(service) || Objects.equals(service, ligne.service());
        return termeOk && serviceOk;
    }

    private boolean correspondAuFiltre(VariancePaieDto variance) {
        String terme = rechercheField.getText();
        boolean termeOk = terme == null
                || terme.isBlank()
                || variance.nomComplet().toLowerCase(Locale.FRANCE).contains(terme.toLowerCase(Locale.FRANCE))
                || variance.matricule().toLowerCase(Locale.FRANCE).contains(terme.toLowerCase(Locale.FRANCE));
        String service = filtreService.getValue();
        boolean serviceOk =
                service == null || TOUS_SERVICES.equals(service) || Objects.equals(service, variance.service());
        return termeOk && serviceOk;
    }

    private boolean filtresActifs() {
        String terme = rechercheField.getText();
        return (terme != null && !terme.isBlank()) || !TOUS_SERVICES.equals(filtreService.getValue());
    }

    private void remplirServices(List<LigneEtatPaieDto> lignesChargees) {
        Set<String> services = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (LigneEtatPaieDto ligne : lignesChargees) {
            if (ligne.service() != null && !ligne.service().isBlank()) {
                services.add(ligne.service());
            }
        }
        if (services.equals(servicesConnus)) {
            return;
        }
        String selection = filtreService.getValue();
        servicesConnus.clear();
        servicesConnus.addAll(services);
        miseAJourServices = true;
        filtreService.getItems().setAll(TOUS_SERVICES);
        filtreService.getItems().addAll(servicesConnus);
        filtreService.setValue(
                selection != null && filtreService.getItems().contains(selection) ? selection : TOUS_SERVICES);
        miseAJourServices = false;
    }

    @FXML
    private void onValider() {
        fermerDrawer();
        DonneesEtat courant = donnees;
        if (courant == null) {
            return;
        }
        RecuValidationDto recu = courant.recu();
        if (!recu.administrateur()) {
            afficherBanner(Banner.Variante.INFO, "Accès réservé aux administrateurs : la validation est désactivée.");
            return;
        }
        if (recu.periode().statut() != StatutPeriode.CALCULEE) {
            afficherBanner(Banner.Variante.INFO, "La paie doit être calculée avant d'être validée.");
            return;
        }
        ouvrirValidation(recu);
    }

    private void ouvrirValidation(RecuValidationDto recu) {
        ModalOverlay modal =
                new ModalOverlay("Valider la paie de " + recu.periode().libelle() + " ?");
        modal.setDestructif(true);

        Label consequence = new Label("La validation marque la paie comme validée et rend les bulletins en lecture "
                + "seule. La clôture est une étape distincte. Aucune correction ne sera possible sans une "
                + "réouverture auditée, hors périmètre de cette version.");
        consequence.getStyleClass().add("text-body");
        consequence.setWrapText(true);
        VBox messages = new VBox(8);
        VBox corps = new VBox(14, consequence, new ApprovalReceipt(recu), messages);

        if (!recu.administrateur()) {
            Banner permission = new Banner(Banner.Variante.INFO, "Seul un administrateur actif peut valider la paie.");
            permission.setFermable(false);
            messages.getChildren().add(permission);
        } else if (recu.motifBlocage() != null) {
            Banner blocage = new Banner(Banner.Variante.AVERTISSEMENT, recu.motifBlocage());
            blocage.setFermable(false);
            messages.getChildren().add(blocage);
            if (recu.variancesNonRevues() > 0) {
                Button examiner = boutonSecondaire("Examiner les variances");
                examiner.setOnAction(evenement -> {
                    modal.fermer();
                    onVueVariance();
                });
                messages.getChildren().add(examiner);
            }
        }

        modal.setContenu(corps);
        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button confirmer = new Button("Valider la paie de " + recu.periode().libelle());
        confirmer.getStyleClass().addAll("btn", "btn-danger");
        confirmer.setDisable(!recu.peutValider());
        if (!recu.peutValider()) {
            String raison = Objects.requireNonNullElse(recu.motifBlocage(), "La validation est bloquée.");
            confirmer.setAccessibleHelp(raison);
            Tooltip.install(confirmer, new Tooltip(raison));
        }
        confirmer.setOnAction(evenement -> {
            if (confirmer.isDisabled()) {
                return;
            }
            confirmer.setDisable(true);
            confirmer.setText("Validation…");
            long periodeId = recu.periode().id();
            Task<RecuValidationDto> tache = new Task<>() {
                @Override
                protected RecuValidationDto call() {
                    return etatPaieService.valider(periodeId, session);
                }
            };
            tache.setOnSucceeded(resultat -> {
                RecuValidationDto valide = tache.getValue();
                periode = valide.periode();
                surPeriodeMiseAJour.accept(periode);
                modal.fermer();
                messageSucces = "La paie de " + valide.periode().libelle() + " est validée et en lecture seule.";
                charger();
            });
            tache.setOnFailed(resultat -> {
                confirmer.setDisable(false);
                confirmer.setText("Valider la paie de " + recu.periode().libelle());
                Throwable erreur = tache.getException();
                if (erreur instanceof AccesRefuseException
                        && erreur.getMessage() != null
                        && !erreur.getMessage().toLowerCase(Locale.FRANCE).contains("administrateur")) {
                    modal.fermer();
                    surSessionExpiree.run();
                    return;
                }
                Banner banniere =
                        new Banner(Banner.Variante.DANGER, messageErreur(erreur, "La validation a échoué. Réessayez."));
                banniere.setFermable(true);
                banniere.setSurFermeture(() -> messages.getChildren().clear());
                messages.getChildren().setAll(banniere);
            });
            demarrer(tache, "validation-paie237");
        });
        modal.ajouterAction(annuler);
        modal.ajouterAction(confirmer);
        modal.ouvrir(overlayHost);
    }

    private void ouvrirFiche(LigneEtatPaieDto ligne) {
        BulletinDto bulletin = ligne.bulletin();
        Drawer panneau = new Drawer(
                "Fiche de paie", bulletin.nomComplet() + " · " + bulletin.matricule() + " · " + bulletin.periode());
        panneau.setContenu(construireFiche(bulletin, ligne.service()));
        Button fermer = boutonSecondaire("Fermer");
        fermer.setOnAction(evenement -> panneau.fermer());
        panneau.ajouterAction(fermer);
        drawer = panneau;
        panneau.ouvrir(overlayHost);
    }

    private Node construireFiche(BulletinDto bulletin, @Nullable String service) {
        Label titre = new Label("Bulletin " + bulletin.numero());
        titre.getStyleClass().add("drawer-section-title");
        VBox synthese = new VBox(
                6,
                ligneFiche("Service", service == null ? VALEUR_ABSENTE : service),
                ligneFiche("Brut", MoneyCell.formater(bulletin.brut()) + " FCFA"),
                ligneFiche("Retenues", MoneyCell.formater(bulletin.totalRetenues()) + " FCFA"),
                ligneFiche("Net à payer", MoneyCell.formater(bulletin.net()) + " FCFA"),
                ligneFiche("Coût employeur", MoneyCell.formater(bulletin.coutEmployeur()) + " FCFA"));
        synthese.getStyleClass().add("drawer-section");

        Label detailTitre = new Label("Détail des lignes");
        detailTitre.getStyleClass().add("drawer-section-title");
        VBox detail = new VBox(6);
        for (LigneBulletinDto ligne : bulletin.lignes()) {
            Label nom = new Label(ligne.libelle());
            nom.getStyleClass().add("text-body");
            Label montant = new Label(
                    (ligne.sens() == SensLigne.RETENUE ? "−" : "") + MoneyCell.formater(ligne.montant()) + " FCFA");
            montant.getStyleClass().add(ligne.sens() == SensLigne.RETENUE ? "variance-down" : "text-strong");
            Region espace = new Region();
            HBox.setHgrow(espace, Priority.ALWAYS);
            HBox rangee = new HBox(8, nom, espace, montant);
            rangee.setAlignment(Pos.CENTER_LEFT);
            rangee.getStyleClass().add("drawer-line");
            detail.getChildren().add(rangee);
        }
        detail.getStyleClass().add("drawer-section");
        Label mention = new Label("Les PDF et l'état Excel sont disponibles dans Fiches de paie. "
                + "Aucun document n'est généré depuis cet écran.");
        mention.getStyleClass().add("drawer-note");
        mention.setWrapText(true);
        Button ouvrir = boutonSecondaire("Ouvrir les fiches");
        ouvrir.setOnAction(evenement -> {
            navigateur.accept(Route.FICHES);
            Drawer panneau = drawer;
            if (panneau != null) {
                panneau.fermer();
            }
        });
        return new VBox(18, titre, synthese, detailTitre, detail, mention, ouvrir);
    }

    private static HBox ligneFiche(String libelle, String valeur) {
        Label cle = new Label(libelle);
        cle.getStyleClass().add("drawer-field-label");
        Label valeurLabel = new Label(valeur);
        valeurLabel.getStyleClass().add("drawer-field-value");
        Region espace = new Region();
        HBox.setHgrow(espace, Priority.ALWAYS);
        HBox ligne = new HBox(8, cle, espace, valeurLabel);
        ligne.setAlignment(Pos.CENTER_LEFT);
        return ligne;
    }

    private void marquerRevue(VariancePaieDto variance) {
        DonneesEtat courant = donnees;
        if (revueEnCours || courant == null || courant.vue().lectureSeule()) {
            return;
        }
        revueEnCours = true;
        long periodeId = periode.id();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                etatPaieService.marquerVarianceRevue(periodeId, variance.employeId(), session);
                return null;
            }
        };
        tache.setOnSucceeded(evenement -> {
            revueEnCours = false;
            charger();
        });
        tache.setOnFailed(evenement -> {
            revueEnCours = false;
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherBanner(Banner.Variante.DANGER, messageErreur(erreur, "Le marquage de la variance a échoué."));
        });
        demarrer(tache, "revue-variance-paie237");
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        mettreAJourBadge();
    }

    private void afficherErreur(@Nullable Throwable erreur) {
        fermerDrawer();
        if (erreur instanceof AccesRefuseException) {
            surSessionExpiree.run();
            return;
        }
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        String detail = erreur == null ? "" : " " + Objects.requireNonNullElse(erreur.getMessage(), "");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "État des paies indisponible",
                "Les bulletins de la période n'ont pas pu être chargés." + detail);
        etat.ajouterAction("Réessayer", this::charger);
        erreurBox.getChildren().setAll(etat);
        if (erreur != null) {
            LOG.error("Chargement de l'etat des paies impossible", erreur);
        }
    }

    private void mettreAJourBadge() {
        statutBadge.getStyleClass().removeAll("badge-warning", "badge-info", "badge-success", "badge-neutral");
        statutBadge.setText(
                switch (periode.statut()) {
                    case BROUILLON -> "À CALCULER";
                    case CALCULEE -> "CALCULÉ";
                    case VALIDEE -> "VALIDÉ";
                    case CLOTUREE -> "CLÔTURÉ";
                });
        statutBadge
                .getStyleClass()
                .add(
                        switch (periode.statut()) {
                            case BROUILLON -> "badge-warning";
                            case CALCULEE -> "badge-info";
                            case VALIDEE -> "badge-success";
                            case CLOTUREE -> "badge-neutral";
                        });
    }

    private void afficherBanner(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
    }

    private void fermerDrawer() {
        Drawer panneau = drawer;
        if (panneau != null) {
            panneau.fermer();
            drawer = null;
        }
    }

    private void construireSquelette() {
        VBox contenu = new VBox(12);
        HBox entete = new HBox(16);
        entete.getStyleClass().add("skeleton-row");
        entete.getChildren().addAll(squelette(180, 12), squelette(100, 12), squelette(120, 12), squelette(100, 12));
        contenu.getChildren().add(entete);
        for (int index = 0; index < 6; index++) {
            HBox rangee = new HBox(16);
            rangee.getStyleClass().add("skeleton-row");
            rangee.getChildren()
                    .addAll(
                            squelette(190, 12),
                            squelette(90, 12),
                            squelette(90, 12),
                            squelette(100, 12),
                            squelette(80, 12));
            contenu.getChildren().add(rangee);
        }
        chargementBox.getChildren().setAll(contenu);
    }

    private static Region squelette(double largeur, double hauteur) {
        Region region = new Region();
        region.getStyleClass().add("skeleton");
        region.setPrefSize(largeur, hauteur);
        region.setMaxWidth(largeur);
        return region;
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur == null) {
            return defaut;
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank() ? defaut : message;
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "brouillon";
            case CALCULEE -> "calculée";
            case VALIDEE -> "validée";
            case CLOTUREE -> "clôturée";
        };
    }

    private static Button boutonSecondaire(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-secondary");
        return bouton;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    private static final class EmployeCell extends TableCell<LigneEtatPaieDto, LigneEtatPaieDto> {

        @Override
        protected void updateItem(LigneEtatPaieDto item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            Label nom = new Label(item.nomComplet());
            nom.getStyleClass().add("table-employe-nom");
            Label matricule = new Label(item.matricule());
            matricule.getStyleClass().add("table-employe-matricule");
            VBox contenu = new VBox(1, nom, matricule);
            contenu.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(contenu);
            setAccessibleText(item.nomComplet() + ", matricule " + item.matricule());
        }
    }

    private static final class FicheCell extends TableCell<LigneEtatPaieDto, LigneEtatPaieDto> {

        private final Button bouton = new Button("Voir →");
        private final Consumer<LigneEtatPaieDto> action;

        FicheCell(Consumer<LigneEtatPaieDto> action) {
            this.action = action;
            bouton.getStyleClass().add("btn-link");
            bouton.setOnAction(evenement -> {
                LigneEtatPaieDto item = getItem();
                if (item != null) {
                    this.action.accept(item);
                }
            });
        }

        @Override
        protected void updateItem(LigneEtatPaieDto item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            setText(null);
            setGraphic(bouton);
            String description = "Voir la fiche de " + item.nomComplet();
            bouton.setAccessibleText(description);
            setAccessibleText(description);
        }
    }

    private record DonneesEtat(EtatPaieVueDto vue, RecuValidationDto recu) {}
}
