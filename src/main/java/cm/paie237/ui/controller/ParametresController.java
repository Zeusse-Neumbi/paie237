package cm.paie237.ui.controller;

import cm.paie237.application.dto.NouvelleVersionReferentielDto;
import cm.paie237.application.dto.ParametreApplicationDto;
import cm.paie237.application.dto.ParametrePaieDto;
import cm.paie237.application.dto.TrancheIRPPDto;
import cm.paie237.application.dto.VersionReferentielDto;
import cm.paie237.application.service.ReferentielPaieService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.BadgeCell;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.component.MoneyCell;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran d'administration des baremes et parametres de paie.
 *
 * <p>Les versions sont listees avec leur date d'effet et leur intervalle derive. Une
 * version existante est toujours en lecture seule ; la seule ecriture est la creation
 * d'une nouvelle version datee, reservee a un administrateur actif revalide par le
 * service. Les taux affiches viennent exclusivement des DTO applicatifs, jamais de
 * constantes de l'interface.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class ParametresController {

    private static final Logger LOG = LoggerFactory.getLogger(ParametresController.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final String VALEUR_ABSENTE = "—";

    private final Session session;
    private final ReferentielPaieService referentielPaieService;
    private final StackPane overlayHost;
    private final Runnable surSessionExpiree;
    private final Runnable surMaintenance;
    private final ObservableList<VersionReferentielDto> versions = FXCollections.observableArrayList();
    private final ObservableList<ParametrePaieDto> parametres = FXCollections.observableArrayList();
    private final ObservableList<TrancheIRPPDto> tranches = FXCollections.observableArrayList();
    private boolean chargementEnCours;

    @FXML
    private Button nouvelleVersionButton;

    @FXML
    private Label nouvelleVersionAide;

    @FXML
    private VBox permissionBox;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private Label versionSelectionneeLabel;

    @FXML
    private Label versionValiditeLabel;

    @FXML
    private Label versionStatutBadge;

    @FXML
    private Label versionNoteLabel;

    @FXML
    private Label compteurVersionsLabel;

    @FXML
    private TableView<VersionReferentielDto> tableVersions;

    @FXML
    private TableView<ParametrePaieDto> parametresTable;

    @FXML
    private TableView<TrancheIRPPDto> baremeTable;

    @FXML
    private VBox parametresAppHost;

    @FXML
    private VBox emptyStateHost;

    @FXML
    private VBox erreurBox;

    public ParametresController(
            Session session,
            ReferentielPaieService referentielPaieService,
            StackPane overlayHost,
            Runnable surSessionExpiree,
            Runnable surMaintenance) {
        this.session = session;
        this.referentielPaieService = referentielPaieService;
        this.overlayHost = overlayHost;
        this.surSessionExpiree = surSessionExpiree;
        this.surMaintenance = surMaintenance;
    }

    @FXML
    private void initialize() {
        configurerTables();
        configurerPermission();
        afficherChargement();
        Platform.runLater(this::charger);
    }

    @FXML
    private void onMaintenance() {
        surMaintenance.run();
    }

    @FXML
    private void onNouvelleVersion() {
        if (!session.estAdministrateur()) {
            afficherMessage(Banner.Variante.INFO, "La création d'une version est réservée aux administrateurs.");
            return;
        }
        if (versions.isEmpty()) {
            afficherMessage(
                    Banner.Variante.INFO,
                    "Aucune version source n'est disponible. Le référentiel initial est installé par migration.");
            return;
        }
        VersionReferentielDto source = versions.getFirst();
        LocalDate apresDerniere = source.dateDebut().plusDays(1);
        LocalDate aujourdhui = LocalDate.now(ZoneId.systemDefault());
        LocalDate dateMin = aujourdhui.isAfter(apresDerniere) ? aujourdhui : apresDerniere;

        FormulaireVersionReferentiel formulaire = new FormulaireVersionReferentiel(source, dateMin);
        ModalOverlay modal = new ModalOverlay("Nouvelle version du référentiel");
        modal.setDestructif(true);
        modal.carte().setMinWidth(640);
        modal.carte().setPrefWidth(720);
        modal.carte().setMaxWidth(720);

        ScrollPane defilement = new ScrollPane(formulaire);
        defilement.setFitToWidth(true);
        defilement.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        defilement.setPrefViewportHeight(480);
        defilement.getStyleClass().add("settings-form-scroll");
        modal.setContenu(defilement);

        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button creer = boutonPrimaire("Créer la version");
        creer.setOnAction(evenement -> soumettre(modal, formulaire, creer, annuler));
        modal.ajouterAction(annuler);
        modal.ajouterAction(creer);
        modal.addEventFilter(KeyEvent.KEY_PRESSED, evenement -> {
            if (evenement.isControlDown() && evenement.getCode() == KeyCode.S) {
                soumettre(modal, formulaire, creer, annuler);
                evenement.consume();
            }
        });
        modal.ouvrir(overlayHost);
        formulaire.demanderFocus();
    }

    private void soumettre(ModalOverlay modal, FormulaireVersionReferentiel formulaire, Button creer, Button annuler) {
        Optional<NouvelleVersionReferentielDto> saisie = formulaire.dto();
        if (saisie.isEmpty()) {
            return;
        }
        creer.setDisable(true);
        annuler.setDisable(true);
        creer.setText("Création en cours…");

        Task<VersionReferentielDto> tache = new Task<>() {
            @Override
            protected VersionReferentielDto call() {
                return referentielPaieService.creerVersion(saisie.get(), session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            VersionReferentielDto creee = tache.getValue();
            modal.fermer();
            afficherSucces("La version du " + DATE.format(creee.dateDebut())
                    + " a été créée. Les bulletins déjà calculés restent inchangés.");
            charger();
        });
        tache.setOnFailed(evenement -> {
            creer.setDisable(false);
            annuler.setDisable(false);
            creer.setText("Créer la version");
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                modal.fermer();
                surSessionExpiree.run();
                return;
            }
            formulaire.afficherErreur(messageErreur(erreur, "La version n'a pas pu être créée. Réessayez."));
        });
        demarrer(tache, "creation-version-referentiel-paie237");
    }

    private void charger() {
        if (chargementEnCours) {
            return;
        }
        chargementEnCours = true;
        afficherChargement();
        Task<List<VersionReferentielDto>> tache = new Task<>() {
            @Override
            protected List<VersionReferentielDto> call() {
                return referentielPaieService.lister(session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            chargementEnCours = false;
            afficherListe(tache.getValue());
        });
        tache.setOnFailed(evenement -> {
            chargementEnCours = false;
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            LOG.error("Chargement du referentiel impossible", erreur);
            afficherErreur(messageErreur(erreur, "Le référentiel n'a pas pu être chargé."));
        });
        demarrer(tache, "chargement-referentiel-paie237");
    }

    private void afficherListe(List<VersionReferentielDto> chargees) {
        versions.setAll(chargees);
        if (chargees.isEmpty()) {
            afficherVide();
            return;
        }
        afficherContenu();
        compteurVersionsLabel.setText(chargees.size() + (chargees.size() == 1 ? " version" : " versions"));
        VersionReferentielDto selection = chargees.stream()
                .filter(VersionReferentielDto::applicable)
                .findFirst()
                .orElse(chargees.getFirst());
        tableVersions.getSelectionModel().select(selection);
        afficherVersion(selection);
    }

    private void configurerTables() {
        tableVersions.setItems(versions);
        tableVersions.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableVersions
                .getColumns()
                .setAll(List.of(
                        colonneVersion(),
                        colonneValidite(),
                        colonneStatut(),
                        colonneNombreParametres(),
                        colonneNombreTranches()));
        tableVersions.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, nouvelle) -> {
            if (nouvelle != null) {
                afficherVersion(nouvelle);
            }
        });

        parametresTable.setItems(parametres);
        parametresTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        parametresTable
                .getColumns()
                .setAll(List.of(
                        colonneParametre(),
                        colonneAssiette(),
                        colonneTauxSalarie(),
                        colonneTauxPatronal(),
                        colonnePlafond()));

        baremeTable.setItems(tranches);
        baremeTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        baremeTable
                .getColumns()
                .setAll(List.of(colonneTranche(), colonneBorneMin(), colonneBorneMax(), colonneTauxIrpp()));
    }

    private void configurerPermission() {
        boolean administrateur = session.estAdministrateur();
        nouvelleVersionButton.setDisable(!administrateur);
        if (administrateur) {
            permissionBox.getChildren().clear();
            nouvelleVersionAide.setText(
                    "La création ajoute une version datée ; les versions existantes restent intactes.");
            return;
        }
        nouvelleVersionAide.setText("Création réservée aux administrateurs.");
        Tooltip tooltip = new Tooltip("Seul un administrateur actif peut créer une version du référentiel.");
        nouvelleVersionButton.setTooltip(tooltip);
        Banner lectureSeule = new Banner(
                Banner.Variante.INFO,
                "Consultation seule : la création d'une version est réservée aux administrateurs actifs.");
        lectureSeule.setFermable(false);
        permissionBox.getChildren().setAll(lectureSeule);
    }

    private void afficherVersion(VersionReferentielDto version) {
        versionSelectionneeLabel.setText("Version du " + DATE.format(version.dateDebut()));
        versionValiditeLabel.setText(validite(version));
        String statut = statut(version);
        versionStatutBadge.setText(statut.toUpperCase(Locale.FRANCE));
        versionStatutBadge.getStyleClass().removeAll("badge-success", "badge-info", "badge-neutral");
        versionStatutBadge.getStyleClass().add("badge-" + varianteStatut(statut).classe());
        versionStatutBadge.setAccessibleText("Statut de la version : " + statut);
        versionNoteLabel.setText(note(version));
        parametres.setAll(version.parametres());
        tranches.setAll(version.baremeIrpp());
        afficherParametresApplication(version.parametresApplication());
    }

    private void afficherParametresApplication(List<ParametreApplicationDto> valeurs) {
        parametresAppHost.getChildren().clear();
        if (valeurs.isEmpty()) {
            Label vide = new Label("Aucun paramètre applicatif enregistré.");
            vide.getStyleClass().add("text-small");
            parametresAppHost.getChildren().add(vide);
            return;
        }
        for (ParametreApplicationDto valeur : valeurs) {
            Label cle = new Label(valeur.cle());
            cle.getStyleClass().add("settings-app-key");
            Label description = new Label(Objects.requireNonNullElse(valeur.description(), ""));
            description.getStyleClass().add("text-small");
            description.setWrapText(true);
            VBox textes = new VBox(2, cle, description);
            HBox.setHgrow(textes, Priority.ALWAYS);
            Label montant = new Label(valeur.valeur());
            montant.getStyleClass().add("settings-app-value");
            HBox ligne = new HBox(16, textes, montant);
            ligne.setAlignment(Pos.CENTER_LEFT);
            ligne.getStyleClass().add("settings-app-row");
            parametresAppHost.getChildren().add(ligne);
        }
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        emptyStateHost.setVisible(false);
        emptyStateHost.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        nouvelleVersionButton.setDisable(true);
    }

    private void afficherContenu() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        emptyStateHost.setVisible(false);
        emptyStateHost.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        nouvelleVersionButton.setDisable(!session.estAdministrateur());
    }

    private void afficherVide() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        EmptyState etat = new EmptyState(
                IconName.PARAMETRES,
                "Aucune version de référentiel",
                "Le référentiel initial est installé par migration. Une version existe dès que la base "
                        + "contient ses paramètres et son barème IRPP.");
        etat.ajouterAction("Réessayer", this::charger);
        emptyStateHost.getChildren().setAll(etat);
        emptyStateHost.setVisible(true);
        emptyStateHost.setManaged(true);
        nouvelleVersionButton.setDisable(true);
        compteurVersionsLabel.setText("0 version");
    }

    private void afficherErreur(String message) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        emptyStateHost.setVisible(false);
        emptyStateHost.setManaged(false);
        erreurBox.getChildren().clear();
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(false);
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Le référentiel est indisponible",
                "Les paramètres de paie n'ont pas pu être lus. Vérifiez la base puis réessayez.");
        etat.ajouterAction("Réessayer", this::charger);
        erreurBox.getChildren().setAll(banniere, etat);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        nouvelleVersionButton.setDisable(true);
    }

    private void afficherSucces(String message) {
        Banner banniere = new Banner(Banner.Variante.SUCCES, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().remove(banniere));
        messageHost.getChildren().setAll(banniere);
    }

    private void afficherMessage(Banner.Variante variante, String message) {
        Banner banniere = new Banner(variante, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().remove(banniere));
        messageHost.getChildren().setAll(banniere);
    }

    private static String validite(VersionReferentielDto version) {
        if (version.dateFin() == null) {
            return "En vigueur depuis le " + DATE.format(version.dateDebut());
        }
        return "Du " + DATE.format(version.dateDebut()) + " au " + DATE.format(version.dateFin());
    }

    private static String statut(VersionReferentielDto version) {
        if (version.future()) {
            return "À venir";
        }
        if (version.applicable()) {
            return "Applicable";
        }
        return "Historique";
    }

    private static Badge.Variante varianteStatut(String statut) {
        return switch (statut) {
            case "Applicable" -> Badge.Variante.SUCCES;
            case "À venir" -> Badge.Variante.INFO;
            default -> Badge.Variante.NEUTRE;
        };
    }

    private static String note(VersionReferentielDto version) {
        if (version.future()) {
            return "Cette version n'est pas encore applicable. Elle prendra effet le "
                    + DATE.format(version.dateDebut()) + " et reste en lecture seule jusqu'à cette date.";
        }
        if (version.applicable()) {
            return "Version applicable aujourd'hui. Toute évolution passe par une nouvelle version datée ; "
                    + "celle-ci n'est jamais modifiée.";
        }
        return "Version historique conservée pour les calculs passés. Elle est en lecture seule et ne peut "
                + "pas être modifiée.";
    }

    private static String formaterTaux(BigDecimal taux) {
        BigDecimal pourcentage = taux.multiply(BigDecimal.valueOf(100))
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros();
        if (pourcentage.scale() < 2) {
            pourcentage = pourcentage.setScale(2, RoundingMode.HALF_UP);
        }
        return pourcentage.toPlainString().replace('.', ',') + " %";
    }

    private static TableColumn<VersionReferentielDto, String> colonneVersion() {
        TableColumn<VersionReferentielDto, String> colonne = new TableColumn<>("Version");
        colonne.setCellValueFactory(donnees ->
                new ReadOnlyStringWrapper(DATE.format(donnees.getValue().dateDebut())));
        colonne.setSortable(false);
        colonne.setPrefWidth(150);
        return colonne;
    }

    private static TableColumn<VersionReferentielDto, String> colonneValidite() {
        TableColumn<VersionReferentielDto, String> colonne = new TableColumn<>("Validité");
        colonne.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(validite(donnees.getValue())));
        colonne.setSortable(false);
        colonne.setPrefWidth(300);
        return colonne;
    }

    private static TableColumn<VersionReferentielDto, String> colonneStatut() {
        TableColumn<VersionReferentielDto, String> colonne = new TableColumn<>("Statut");
        colonne.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(statut(donnees.getValue())));
        colonne.setCellFactory(ignore -> new BadgeCell<>(ParametresController::varianteStatut));
        colonne.setSortable(false);
        colonne.setPrefWidth(130);
        return colonne;
    }

    private static TableColumn<VersionReferentielDto, String> colonneNombreParametres() {
        TableColumn<VersionReferentielDto, String> colonne = new TableColumn<>("Paramètres");
        colonne.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(
                String.valueOf(donnees.getValue().parametres().size())));
        colonne.setSortable(false);
        colonne.setPrefWidth(110);
        return colonne;
    }

    private static TableColumn<VersionReferentielDto, String> colonneNombreTranches() {
        TableColumn<VersionReferentielDto, String> colonne = new TableColumn<>("Tranches IRPP");
        colonne.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(
                String.valueOf(donnees.getValue().baremeIrpp().size())));
        colonne.setSortable(false);
        colonne.setPrefWidth(120);
        return colonne;
    }

    private static TableColumn<ParametrePaieDto, ParametrePaieDto> colonneParametre() {
        TableColumn<ParametrePaieDto, ParametrePaieDto> colonne = new TableColumn<>("Paramètre");
        colonne.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        colonne.setCellFactory(ignore -> new TableCell<>() {
            @Override
            protected void updateItem(ParametrePaieDto item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setAccessibleText(null);
                    return;
                }
                Label libelle = new Label(item.libelle());
                libelle.getStyleClass().add("table-employe-nom");
                Label code = new Label(item.code());
                code.getStyleClass().add("table-employe-matricule");
                VBox contenu = new VBox(2, libelle, code);
                setText(null);
                setGraphic(contenu);
                setAccessibleText(item.libelle() + " · " + item.code());
            }
        });
        colonne.setSortable(false);
        colonne.setPrefWidth(220);
        return colonne;
    }

    private static TableColumn<ParametrePaieDto, String> colonneAssiette() {
        TableColumn<ParametrePaieDto, String> colonne = new TableColumn<>("Assiette");
        colonne.setCellValueFactory(donnees ->
                new ReadOnlyStringWrapper(donnees.getValue().assiette().libelle()));
        colonne.setSortable(false);
        colonne.setPrefWidth(160);
        return colonne;
    }

    private static TableColumn<ParametrePaieDto, BigDecimal> colonneTauxSalarie() {
        TableColumn<ParametrePaieDto, BigDecimal> colonne = new TableColumn<>("Taux salarié");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().tauxSalarie()));
        colonne.setCellFactory(ignore -> new TauxCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(110);
        return colonne;
    }

    private static TableColumn<ParametrePaieDto, BigDecimal> colonneTauxPatronal() {
        TableColumn<ParametrePaieDto, BigDecimal> colonne = new TableColumn<>("Taux patronal");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().tauxPatronal()));
        colonne.setCellFactory(ignore -> new TauxCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(110);
        return colonne;
    }

    private static TableColumn<ParametrePaieDto, BigDecimal> colonnePlafond() {
        TableColumn<ParametrePaieDto, BigDecimal> colonne = new TableColumn<>("Plafond (FCFA)");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().plafond()));
        colonne.setCellFactory(ignore -> new MontantCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(140);
        return colonne;
    }

    private static TableColumn<TrancheIRPPDto, TrancheIRPPDto> colonneTranche() {
        TableColumn<TrancheIRPPDto, TrancheIRPPDto> colonne = new TableColumn<>("Tranche");
        colonne.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        colonne.setCellFactory(ignore -> new TableCell<>() {
            @Override
            protected void updateItem(TrancheIRPPDto item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "Tranche " + (getIndex() + 1));
                setAccessibleText(getText());
            }
        });
        colonne.setSortable(false);
        colonne.setPrefWidth(100);
        return colonne;
    }

    private static TableColumn<TrancheIRPPDto, BigDecimal> colonneBorneMin() {
        TableColumn<TrancheIRPPDto, BigDecimal> colonne = new TableColumn<>("Borne min (FCFA)");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().borneMin()));
        colonne.setCellFactory(ignore -> new MontantCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(140);
        return colonne;
    }

    private static TableColumn<TrancheIRPPDto, BigDecimal> colonneBorneMax() {
        TableColumn<TrancheIRPPDto, BigDecimal> colonne = new TableColumn<>("Borne max (FCFA)");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().borneMax()));
        colonne.setCellFactory(ignore -> new MontantCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(140);
        return colonne;
    }

    private static TableColumn<TrancheIRPPDto, BigDecimal> colonneTauxIrpp() {
        TableColumn<TrancheIRPPDto, BigDecimal> colonne = new TableColumn<>("Taux");
        colonne.setCellValueFactory(
                donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue().taux()));
        colonne.setCellFactory(ignore -> new TauxCell<>());
        colonne.setSortable(false);
        colonne.setPrefWidth(90);
        return colonne;
    }

    private static Button boutonPrimaire(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-primary");
        return bouton;
    }

    private static Button boutonSecondaire(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-secondary");
        return bouton;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread thread = new Thread(tache, nom);
        thread.setDaemon(true);
        thread.start();
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur instanceof RegleMetierException && erreur.getMessage() != null) {
            return erreur.getMessage();
        }
        return defaut;
    }

    private static final class TauxCell<T> extends TableCell<T, BigDecimal> {
        TauxCell() {
            getStyleClass().add("money-cell");
            setAlignment(Pos.CENTER_RIGHT);
        }

        @Override
        protected void updateItem(BigDecimal item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setAccessibleText(null);
                return;
            }
            String texte = formaterTaux(item);
            setText(texte);
            setAccessibleText(texte);
        }
    }

    private static final class MontantCell<T> extends TableCell<T, BigDecimal> {
        MontantCell() {
            getStyleClass().add("money-cell");
            setAlignment(Pos.CENTER_RIGHT);
        }

        @Override
        protected void updateItem(BigDecimal item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(empty ? null : VALEUR_ABSENTE);
                setAccessibleText(empty ? null : "Aucun plafond");
                return;
            }
            String texte = MoneyCell.formater(item);
            setText(texte);
            setAccessibleText(texte + " FCFA");
        }
    }
}
