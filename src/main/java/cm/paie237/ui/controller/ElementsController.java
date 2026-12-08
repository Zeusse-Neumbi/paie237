package cm.paie237.ui.controller;

import cm.paie237.application.dto.ElementPaieDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.JournalAuditDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.dto.RubriqueDto;
import cm.paie237.application.dto.SaisieElementPaieDto;
import cm.paie237.application.dto.TotauxElementsDto;
import cm.paie237.application.service.ConsultationAuditService;
import cm.paie237.application.service.ElementPaieService;
import cm.paie237.application.service.EmployeService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.DonneesInvalidesException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.CommentaireElement;
import cm.paie237.domain.model.FiltreJournalAudit;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.model.StatutPeriode;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.GardeModifications;
import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.FormField;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.LibellesEmploye;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.component.MoneyCell;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran de saisie des elements variables d'une periode.
 *
 * <p>Le controleur ne lit que les services applicatifs et les DTO. La grille est le
 * seul modele d'edition : chaque cellule modifie une ligne en attente, puis
 * « Enregistrer la saisie » envoie un lot atomique. La modale « Details » affiche le
 * resume, un commentaire editable pour chaque ligne persistee d'une periode brouillon et
 * l'historique d'audit ; elle ne duplique jamais les champs de la grille.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class ElementsController implements GardeModifications {

    private static final Logger LOG = LoggerFactory.getLogger(ElementsController.class);
    private static final String TOUS_SERVICES = "Tous les services";
    private static final String TOUS_SAISIE = "Tous les employés";
    private static final String AVEC_SAISIE = "Avec éléments";
    private static final String SANS_SAISIE = "Sans élément";
    private static final String ENTITE_ELEMENT = "ELEMENT_PAIE";
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.FRANCE);
    private static final List<String> CODES_EDITION = List.of("PRIME", "HEURE_SUP", "ABSENCE", "AVANCE");

    private final Session session;
    private final @Nullable PeriodePaieDto periodeInitiale;
    private final ElementPaieService elementPaieService;
    private final EmployeService employeService;
    private final ConsultationAuditService consultationAuditService;
    private final StackPane overlayHost;
    private final Runnable surSessionExpiree;
    private final Runnable surPasserAuCalcul;
    private final Runnable surOuvrirEmployes;
    private final ObservableList<LigneElement> lignes = FXCollections.observableArrayList();
    private final List<LigneElement> toutesLesLignes = new ArrayList<>();
    private final List<DetailCell> detailCells = new ArrayList<>();
    private final Set<String> servicesConnus = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final PauseTransition attenteRecherche = new PauseTransition(Duration.millis(200));

    private @Nullable PeriodePaieDto periode;
    private @Nullable TotauxElementsDto totauxEnregistres;
    private List<String> rubriquesManquantes = List.of();
    private long generationChargement;
    private int elementsHorsListe;
    private boolean initialise;
    private boolean reinitialisation;
    private boolean miseAJourFiltres;
    private boolean enregistrementEnCours;
    private Button boutonEffacer;

    @FXML
    private VBox racine;

    @FXML
    private Button enregistrerButton;

    @FXML
    private Label enregistrerAide;

    @FXML
    private Label sousTitreLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private HBox bandeauPeriode;

    @FXML
    private Label periodeTitreLabel;

    @FXML
    private Label periodeDetailLabel;

    @FXML
    private Label periodeStatutLabel;

    @FXML
    private StackPane rechercheBox;

    @FXML
    private TextField rechercheField;

    @FXML
    private ComboBox<String> filtreService;

    @FXML
    private ComboBox<String> filtreSaisie;

    @FXML
    private Label compteurLabel;

    @FXML
    private VBox carteTable;

    @FXML
    private Label tableSousTitreLabel;

    @FXML
    private Button ajouterButton;

    @FXML
    private TableView<LigneElement> table;

    @FXML
    private HBox tableFooter;

    @FXML
    private Label piedLabel;

    @FXML
    private VBox aucunResultatHost;

    @FXML
    private VBox avertissementsHost;

    @FXML
    private Label totalPrimesLabel;

    @FXML
    private Label totalHeuresSupLabel;

    @FXML
    private Label totalAbsencesLabel;

    @FXML
    private Label totalAvancesLabel;

    @FXML
    private Label totauxApercuLabel;

    @FXML
    private Button calculButton;

    @FXML
    private VBox erreurBox;

    public ElementsController(
            Session session,
            @Nullable PeriodePaieDto periode,
            ElementPaieService elementPaieService,
            EmployeService employeService,
            ConsultationAuditService consultationAuditService,
            StackPane overlayHost,
            Runnable surSessionExpiree,
            Runnable surPasserAuCalcul,
            Runnable surOuvrirEmployes) {
        this.session = session;
        this.periodeInitiale = periode;
        this.elementPaieService = elementPaieService;
        this.employeService = employeService;
        this.consultationAuditService = consultationAuditService;
        this.overlayHost = overlayHost;
        this.surSessionExpiree = surSessionExpiree;
        this.surPasserAuCalcul = surPasserAuCalcul;
        this.surOuvrirEmployes = surOuvrirEmployes;
    }

    @FXML
    private void initialize() {
        configurerRecherche();
        configurerFiltres();
        configurerTable();
        ajouterButton.setGraphic(new Icon(IconName.PLUS, 16));
        enregistrerButton.setGraphic(new Icon(IconName.COCHE, 16));
        racine.addEventFilter(KeyEvent.KEY_PRESSED, this::gererTouche);
        initialise = true;
        chargerDonnees(null);
    }

    private void gererTouche(KeyEvent evenement) {
        if (evenement.isControlDown() && evenement.getCode() == KeyCode.S) {
            onEnregistrer();
            evenement.consume();
        } else if (evenement.getCode() == KeyCode.F5) {
            rechargerAvecConfirmation();
            evenement.consume();
        }
    }

    private void rechargerAvecConfirmation() {
        if (enregistrementEnCours) {
            return;
        }
        confirmerAbandon(() -> chargerDonnees(null));
    }

    @Override
    public boolean aDesModifications() {
        return estModifie() || aDesSaisiesInvalides();
    }

    @Override
    public boolean estOccupe() {
        return enregistrementEnCours;
    }

    @Override
    public void confirmerAbandon(Runnable abandon) {
        if (!aDesModifications()) {
            abandon.run();
            return;
        }
        ModalOverlay modal = new ModalOverlay("Quitter la saisie ?");
        modal.setDestructif(true);
        Label consequence = new Label(
                "Les modifications non enregistrées seront perdues. Les éléments déjà enregistrés sont conservés.");
        consequence.getStyleClass().add("text-body");
        consequence.setWrapText(true);
        VBox corps = new VBox(12, consequence);
        modal.setContenu(corps);

        Button annuler = new Button("Rester sur la saisie");
        annuler.getStyleClass().addAll("btn", "btn-secondary");
        annuler.setOnAction(evenement -> modal.fermer());
        Button quitter = new Button("Quitter sans enregistrer");
        quitter.getStyleClass().addAll("btn", "btn-danger");
        quitter.setOnAction(evenement -> {
            modal.fermer();
            abandon.run();
        });
        modal.ajouterAction(annuler);
        modal.ajouterAction(quitter);
        modal.ouvrir(overlayHost);
    }

    @FXML
    private void onEnregistrer() {
        if (aDesSaisiesInvalides()) {
            afficherErreurGlobale("Corrigez les cellules en erreur avant d'enregistrer la saisie.");
            return;
        }
        if (enregistrementEnCours || lectureSeule() || !estModifie()) {
            return;
        }
        PeriodePaieDto courante = periode;
        if (courante == null) {
            return;
        }
        LotSaisie lot = construireLot(courante);
        if (lot.vide()) {
            return;
        }

        enregistrementEnCours = true;
        enregistrerButton.setDisable(true);
        enregistrerButton.setText("Enregistrement…");
        calculButton.setDisable(true);
        ajouterButton.setDisable(true);
        enregistrerAide.setText("Enregistrement du lot en cours.");
        table.refresh();

        Task<String> tache = new Task<>() {
            @Override
            protected String call() {
                PeriodePaieDto frais = elementPaieService.periode(courante.id(), session);
                if (!frais.statut().accepteSaisie()) {
                    throw new RegleMetierException("La période " + frais.libelle() + " est "
                            + libelleStatut(frais.statut())
                            + " : la saisie est en lecture seule. Aucun élément n'a été enregistré.");
                }
                elementPaieService.enregistrer(lot.saisies(), lot.suppressions(), session);
                return "Saisie enregistrée : " + descriptionLot(lot) + ".";
            }
        };
        tache.setOnSucceeded(evenement -> {
            enregistrementEnCours = false;
            enregistrerButton.setText("Enregistrer la saisie");
            ajouterButton.setDisable(lectureSeule());
            afficherSucces(tache.getValue());
            chargerDonnees(null);
        });
        tache.setOnFailed(evenement -> {
            enregistrementEnCours = false;
            enregistrerButton.setText("Enregistrer la saisie");
            ajouterButton.setDisable(lectureSeule());
            table.refresh();
            enregistrerButton.setDisable(lectureSeule() || aDesSaisiesInvalides() || !estModifie());
            calculButton.setDisable(estModifie() || aDesSaisiesInvalides());
            enregistrerAide.setText("Modifications en attente d'enregistrement.");
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherErreurGlobale(messageErreur(erreur, "L'enregistrement de la saisie a échoué. Réessayez."));
            if (erreur instanceof RegleMetierException && messageVerrouillage(erreur)) {
                chargerDonnees(null);
            }
        });
        demarrer(tache, "enregistrement-elements-paie237");
    }

    @FXML
    private void onReinitialiser() {
        reinitialisation = true;
        rechercheField.clear();
        filtreService.setValue(TOUS_SERVICES);
        filtreSaisie.setValue(TOUS_SAISIE);
        reinitialisation = false;
        attenteRecherche.stop();
        boutonEffacer.setVisible(false);
        boutonEffacer.setManaged(false);
        appliquerFiltres();
        rechercheField.requestFocus();
    }

    @FXML
    private void onAjouterElement() {
        if (lectureSeule()) {
            return;
        }
        @Nullable
        LigneElement cible = toutesLesLignes.stream()
                .filter(ligne -> ligne.cellules().values().stream()
                        .anyMatch(cellule -> !cellule.verrouillee() && !cellule.estRenseignee()))
                .findFirst()
                .orElse(toutesLesLignes.isEmpty() ? null : toutesLesLignes.getFirst());
        if (cible == null) {
            return;
        }
        int index = lignes.indexOf(cible);
        if (index < 0) {
            onReinitialiser();
            index = lignes.indexOf(cible);
        }
        if (index >= 0) {
            table.scrollTo(index);
            table.getSelectionModel().select(index);
        }
        table.requestFocus();
        javafx.application.Platform.runLater(() -> {
            for (var noeud : table.lookupAll(".cell-field")) {
                if (noeud instanceof TextField champ
                        && champ.isEditable()
                        && champ.isVisible()
                        && champ.getText().isEmpty()) {
                    champ.requestFocus();
                    return;
                }
            }
        });
    }

    @FXML
    private void onPasserAuCalcul() {
        if (aDesSaisiesInvalides()) {
            afficherErreurGlobale("Corrigez les cellules en erreur avant de passer au calcul.");
            return;
        }
        if (estModifie()) {
            afficherErreurGlobale("Enregistrez la saisie avant de passer au calcul.");
            return;
        }
        surPasserAuCalcul.run();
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
            boutonEffacer.setVisible(rempli);
            boutonEffacer.setManaged(rempli);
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
            if (initialise && !miseAJourFiltres && !reinitialisation) {
                appliquerFiltres();
            }
        });

        filtreSaisie.getItems().setAll(TOUS_SAISIE, AVEC_SAISIE, SANS_SAISIE);
        filtreSaisie.setValue(TOUS_SAISIE);
        filtreSaisie.valueProperty().addListener((observable, ancien, nouveau) -> {
            if (initialise && !reinitialisation) {
                appliquerFiltres();
            }
        });
    }

    private void configurerTable() {
        TableColumn<LigneElement, LigneElement> employe = new TableColumn<>("Employé");
        employe.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        employe.setCellFactory(colonne -> new EmployeCell());
        employe.setPrefWidth(300);
        employe.setMinWidth(230);
        employe.setSortable(false);

        TableColumn<LigneElement, LigneElement> primes = colonneEditable("Primes", "PRIME");
        TableColumn<LigneElement, LigneElement> heures = colonneEditable("Heures sup.", "HEURE_SUP");
        TableColumn<LigneElement, LigneElement> absences = colonneEditable("Absences (j)", "ABSENCE");
        TableColumn<LigneElement, LigneElement> avances = colonneEditable("Avances", "AVANCE");

        TableColumn<LigneElement, LigneElement> action = new TableColumn<>("Action");
        action.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        action.setCellFactory(colonne -> new DetailCell());
        action.setSortable(false);
        action.setPrefWidth(96);
        action.setMinWidth(90);

        table.getColumns().setAll(List.of(employe, primes, heures, absences, avances, action));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(48);
        table.setItems(lignes);
        table.setRowFactory(vue -> new TableRow<>() {
            @Override
            protected void updateItem(LigneElement item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("row-suspendu");
                if (!empty && item != null && item.employe().statut() == StatutEmploye.SUSPENDU) {
                    getStyleClass().add("row-suspendu");
                }
            }
        });
        table.sceneProperty().addListener((observable, ancienne, nouvelle) -> {
            table.prefHeightProperty().unbind();
            if (nouvelle != null) {
                table.prefHeightProperty()
                        .bind(Bindings.createDoubleBinding(
                                () -> {
                                    double hauteur = nouvelle.getHeight();
                                    return avertissementsHost.isVisible()
                                            ? Math.max(180, hauteur - 690)
                                            : Math.max(200, hauteur - 650);
                                },
                                nouvelle.heightProperty(),
                                avertissementsHost.visibleProperty()));
            }
        });
    }

    private TableColumn<LigneElement, LigneElement> colonneEditable(String titre, String code) {
        TableColumn<LigneElement, LigneElement> colonne = new TableColumn<>(titre);
        colonne.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        colonne.setCellFactory(liste -> new CelluleGrille(code));
        colonne.getStyleClass().add("colonne-montant");
        colonne.setSortable(false);
        colonne.setPrefWidth("PRIME".equals(code) ? 128 : 124);
        colonne.setMinWidth(104);
        return colonne;
    }

    private void chargerDonnees(@Nullable String messageSucces) {
        attenteRecherche.stop();
        PeriodePaieDto selection = periodeInitiale;
        if (selection == null) {
            afficherSansPeriode();
            return;
        }
        long periodeId = selection.id();
        long generation = ++generationChargement;
        afficherChargement();

        Task<Donnees> tache = new Task<>() {
            @Override
            protected Donnees call() {
                PeriodePaieDto frais = elementPaieService.periode(periodeId, session);
                List<EmployeDto> employes = employeService.lister(session);
                List<RubriqueDto> rubriques = elementPaieService.rubriques(session);
                List<ElementPaieDto> elements = elementPaieService.lister(periodeId, session);
                TotauxElementsDto totaux = elementPaieService.totaux(periodeId, session);
                return new Donnees(frais, employes, rubriques, elements, totaux);
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationChargement) {
                return;
            }
            afficherDonnees(tache.getValue(), messageSucces);
        });
        tache.setOnFailed(evenement -> {
            if (generation != generationChargement) {
                return;
            }
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                surSessionExpiree.run();
                return;
            }
            afficherErreur(erreur);
        });
        demarrer(tache, "chargement-elements-paie237");
    }

    private void afficherDonnees(Donnees donnees, @Nullable String messageSucces) {
        periode = donnees.periode();
        totauxEnregistres = donnees.totaux();
        rubriquesManquantes = CODES_EDITION.stream()
                .filter(code -> donnees.rubriques().stream()
                        .noneMatch(rubrique -> rubrique.code().equals(code)))
                .toList();
        sousTitreLabel.setText(
                "Saisissez les variables de " + donnees.periode().libelle() + " avant de lancer le calcul.");
        mettreAJourBandeau(donnees.periode());
        construireLignes(donnees.employes(), donnees.rubriques(), donnees.elements());
        mettreAJourServices();
        appliquerFiltres();
        mettreAJourTotaux();
        mettreAJourEtatModifie();
        afficherContenu();
        if (messageSucces != null) {
            afficherSucces(messageSucces);
        }
    }

    private void construireLignes(
            List<EmployeDto> employes, List<RubriqueDto> rubriques, List<ElementPaieDto> elements) {
        Map<Long, List<ElementPaieDto>> parEmploye = new LinkedHashMap<>();
        for (ElementPaieDto element : elements) {
            parEmploye
                    .computeIfAbsent(element.employeId(), cle -> new ArrayList<>())
                    .add(element);
        }
        Set<String> codesActifs = new HashSet<>();
        for (RubriqueDto rubrique : rubriques) {
            codesActifs.add(rubrique.code());
        }
        toutesLesLignes.clear();
        Set<Long> employesVus = new HashSet<>();
        for (EmployeDto employe : employes) {
            Long employeId = employe.id();
            if (employeId == null) {
                continue;
            }
            employesVus.add(employeId);
            toutesLesLignes.add(new LigneElement(employe, parEmploye.getOrDefault(employeId, List.of()), codesActifs));
        }
        elementsHorsListe = (int) elements.stream()
                .filter(element -> !employesVus.contains(element.employeId()))
                .count();
    }

    private void mettreAJourBandeau(PeriodePaieDto courante) {
        boolean modifiable = courante.statut().accepteSaisie();
        periodeTitreLabel.setText(
                modifiable
                        ? "Période ouverte : " + LibellesEmploye.date(courante.dateDebut()) + " – "
                                + LibellesEmploye.date(courante.dateFin()) + "."
                        : "Période " + courante.libelle() + " : lecture seule.");
        periodeDetailLabel.setText(
                modifiable
                        ? "Montants en FCFA. Les absences sont exprimées en jours. Enregistrez la saisie avant de passer au calcul."
                        : "La période est " + libelleStatut(courante.statut())
                                + ". Les éléments restent consultables mais ne sont plus modifiables.");
        periodeStatutLabel.setText(libelleStatut(courante.statut()).toUpperCase(Locale.FRANCE));
        periodeStatutLabel.getStyleClass().removeIf(classe -> classe.startsWith("badge-"));
        periodeStatutLabel.getStyleClass().add(styleBadgeStatut(courante.statut()));
        ajouterButton.setDisable(!modifiable);
        ajouterButton.setTooltip(modifiable ? null : new Tooltip("Période en lecture seule : la saisie est fermée."));
        bandeauPeriode.getStyleClass().remove("period-banner-figee");
        if (!modifiable) {
            bandeauPeriode.getStyleClass().add("period-banner-figee");
        }
    }

    private void mettreAJourServices() {
        Set<String> services = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (LigneElement ligne : toutesLesLignes) {
            String service = ligne.employe().contrat() == null
                    ? null
                    : ligne.employe().contrat().service();
            if (service != null && !service.isBlank()) {
                services.add(service);
            }
        }
        if (services.equals(servicesConnus)) {
            return;
        }
        servicesConnus.clear();
        servicesConnus.addAll(services);
        String selection = filtreService.getValue();
        miseAJourFiltres = true;
        filtreService.getItems().setAll(TOUS_SERVICES);
        filtreService.getItems().addAll(servicesConnus);
        filtreService.setValue(
                selection != null && filtreService.getItems().contains(selection) ? selection : TOUS_SERVICES);
        miseAJourFiltres = false;
    }

    private void appliquerFiltres() {
        String terme = normaliser(rechercheField.getText());
        String service = serviceSelectionne();
        String modeSaisie = filtreSaisie.getValue();
        List<LigneElement> filtrees = toutesLesLignes.stream()
                .filter(ligne -> correspondAuTerme(ligne, terme))
                .filter(ligne -> service == null || serviceCorrespond(ligne.employe(), service))
                .filter(ligne -> correspondAuMode(ligne, modeSaisie))
                .toList();
        lignes.setAll(filtrees);
        boolean filtres = terme != null || service != null || !TOUS_SAISIE.equals(modeSaisie);
        mettreAJourCompteur(filtrees, filtres);

        if (filtrees.isEmpty()) {
            carteTable.setVisible(false);
            carteTable.setManaged(false);
            aucunResultatHost.setVisible(true);
            aucunResultatHost.setManaged(true);
            aucunResultatHost.getChildren().setAll(construireEtatVide());
        } else {
            aucunResultatHost.setVisible(false);
            aucunResultatHost.setManaged(false);
            carteTable.setVisible(true);
            carteTable.setManaged(true);
        }
    }

    private static boolean correspondAuTerme(LigneElement ligne, @Nullable String terme) {
        if (terme == null) {
            return true;
        }
        EmployeDto employe = ligne.employe();
        return employe.nom().toLowerCase(Locale.FRANCE).contains(terme)
                || employe.prenom().toLowerCase(Locale.FRANCE).contains(terme)
                || employe.matricule().toLowerCase(Locale.FRANCE).contains(terme);
    }

    private static boolean serviceCorrespond(EmployeDto employe, String service) {
        String serviceEmploye =
                employe.contrat() == null ? null : employe.contrat().service();
        return serviceEmploye != null && serviceEmploye.equalsIgnoreCase(service);
    }

    private static boolean correspondAuMode(LigneElement ligne, @Nullable String mode) {
        if (mode == null || TOUS_SAISIE.equals(mode)) {
            return true;
        }
        if (AVEC_SAISIE.equals(mode)) {
            return ligne.aUneSaisie();
        }
        return !ligne.aUneSaisie();
    }

    private EmptyState construireEtatVide() {
        if (toutesLesLignes.isEmpty()) {
            EmptyState etat = new EmptyState(
                    IconName.EMPLOYES,
                    "Aucun employé disponible",
                    "Les éléments de paie se saisissent pour les employés non archivés. "
                            + "Créez ou réactivez un dossier employé pour commencer.");
            etat.ajouterAction("Ouvrir les employés", surOuvrirEmployes);
            return etat;
        }
        EmptyState etat = new EmptyState(
                IconName.RECHERCHE,
                "Aucun employé ne correspond à ces filtres.",
                "Modifiez la recherche ou réinitialisez les filtres pour retrouver les lignes de saisie.");
        etat.ajouterAction("Réinitialiser", this::onReinitialiser);
        return etat;
    }

    private void mettreAJourCompteur(List<LigneElement> affichees, boolean filtres) {
        int avecSaisie = 0;
        int elements = 0;
        for (LigneElement ligne : affichees) {
            if (ligne.aUneSaisie()) {
                avecSaisie++;
            }
            elements += ligne.nombreElements();
        }
        String compteur = affichees.size() + (affichees.size() == 1 ? " employé" : " employés");
        if (filtres) {
            compteur += " · filtres actifs";
        }
        compteurLabel.setText(compteur);
        piedLabel.setText(affichees.size() + (affichees.size() == 1 ? " employé" : " employés")
                + " · " + avecSaisie + " avec saisie · " + elements
                + (elements == 1 ? " élément" : " éléments")
                + (filtres ? " · résultats filtrés" : ""));
    }

    private void mettreAJourTotaux() {
        TotauxElementsDto base = totauxEnregistres;
        if (base == null) {
            return;
        }
        ApercuTotaux.Resultat apercu = ApercuTotaux.calculer(base, toutesLesLignes);
        totalPrimesLabel.setText(MoneyCell.formater(apercu.primes()) + " FCFA");
        totalHeuresSupLabel.setText(MoneyCell.formater(apercu.heuresSupplementaires()) + " FCFA");
        totalAbsencesLabel.setText(afficherJours(apercu.absencesJours()));
        totalAvancesLabel.setText(MoneyCell.formater(apercu.avances()) + " FCFA");
        boolean modifie = estModifie();
        int compteurElements = apercu.nombreElements();
        totauxApercuLabel.setText(
                modifie
                        ? "Aperçu calculable · non enregistré"
                        : "Totaux calculables (actifs) · " + compteurElements
                                + (compteurElements == 1 ? " élément" : " éléments"));
        totauxApercuLabel.getStyleClass().remove("totals-preview");
        if (modifie) {
            totauxApercuLabel.getStyleClass().add("totals-preview");
        }
        calculButton.setDisable(modifie || enregistrementEnCours || aDesSaisiesInvalides());
    }

    private void mettreAJourEtatModifie() {
        boolean modifie = estModifie();
        boolean invalide = aDesSaisiesInvalides();
        enregistrerButton.setDisable(lectureSeule() || invalide || !modifie || enregistrementEnCours);
        enregistrerAide.setText(
                invalide
                        ? "Corrigez les cellules en erreur avant d'enregistrer."
                        : modifie ? "Modifications en attente d'enregistrement." : "Aucune modification en attente.");
        if (!enregistrementEnCours) {
            calculButton.setDisable(modifie || invalide);
        }
        int elements = 0;
        for (LigneElement ligne : toutesLesLignes) {
            elements += ligne.nombreElements();
        }
        tableSousTitreLabel.setText(
                modifie
                        ? "Modifications non enregistrées"
                        : (elements == 0
                                ? "Aucun élément saisi"
                                : elements + (elements == 1 ? " élément saisi" : " éléments saisis")));
        mettreAJourAvertissements(modifie);
    }

    private void mettreAJourAvertissements(boolean modifie) {
        List<String> messages = new ArrayList<>();
        boolean danger = false;
        if (modifie) {
            messages.add("Modifications non enregistrées : utilisez « Enregistrer la saisie » ou Ctrl+S.");
        }
        long invalides = toutesLesLignes.stream()
                .flatMap(ligne -> ligne.cellules().values().stream())
                .filter(CelluleSaisie::invalide)
                .count();
        if (invalides > 0) {
            danger = true;
            messages.add(invalides + (invalides == 1 ? " cellule est" : " cellules sont")
                    + " en erreur de format : corrigez-les avant d'enregistrer.");
        }
        long suspendus = toutesLesLignes.stream()
                .filter(ligne -> ligne.employe().statut() == StatutEmploye.SUSPENDU && ligne.aUneSaisie())
                .count();
        if (suspendus > 0) {
            messages.add(suspendus + (suspendus == 1 ? " employé suspendu a" : " employés suspendus ont")
                    + " des éléments saisis et ne seront pas calculés.");
        }
        long verrouillees = toutesLesLignes.stream()
                .flatMap(ligne -> ligne.cellules().values().stream())
                .filter(CelluleSaisie::verrouillee)
                .count();
        if (verrouillees > 0) {
            messages.add(verrouillees + (verrouillees == 1 ? " cellule est" : " cellules sont")
                    + " en lecture seule (plusieurs lignes ou montant explicite) : ouvrez « Détails ».");
        }
        if (elementsHorsListe > 0) {
            messages.add(elementsHorsListe + (elementsHorsListe == 1 ? " élément est" : " éléments sont")
                    + " rattaché(s) à un employé archivé et n'est pas affiché.");
        }
        if (!rubriquesManquantes.isEmpty()) {
            danger = true;
            messages.add(
                    "Référentiel incomplet : rubrique(s) absente(s) " + String.join(", ", rubriquesManquantes) + ".");
        }
        if (messages.isEmpty()) {
            avertissementsHost.getChildren().clear();
            avertissementsHost.setVisible(false);
            avertissementsHost.setManaged(false);
            tableFooter.setVisible(true);
            tableFooter.setManaged(true);
            return;
        }
        Banner banniere = new Banner(
                danger ? Banner.Variante.DANGER : Banner.Variante.AVERTISSEMENT, String.join(" · ", messages));
        banniere.setFermable(false);
        avertissementsHost.getChildren().setAll(banniere);
        avertissementsHost.setVisible(true);
        avertissementsHost.setManaged(true);
        tableFooter.setVisible(false);
        tableFooter.setManaged(false);
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        enregistrerButton.setDisable(true);
        calculButton.setDisable(true);
        enregistrerAide.setText("Chargement de la saisie…");
    }

    private void afficherContenu() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
    }

    private void afficherErreur(@Nullable Throwable erreur) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        String detail = erreur == null
                ? ""
                : " " + Objects.requireNonNullElse(erreur.getMessage(), "Une erreur inattendue est survenue.");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Saisie des éléments indisponible",
                "La saisie n'a pas pu être chargée." + detail);
        etat.ajouterAction("Réessayer", () -> chargerDonnees(null));
        erreurBox.getChildren().setAll(etat);
        if (erreur != null) {
            LOG.error("Chargement de la saisie des elements impossible", erreur);
        }
    }

    private void afficherSansPeriode() {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(true);
        erreurBox.setManaged(true);
        erreurBox
                .getChildren()
                .setAll(new EmptyState(
                        IconName.CALENDRIER,
                        "Le tableau de bord attend une période",
                        "Aucune période de paie n'est ouverte. Le sélecteur global du shell permet d'en choisir une."));
    }

    private void afficherErreurGlobale(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
    }

    private void afficherSucces(String message) {
        Banner banniere = new Banner(Banner.Variante.SUCCES, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
        PauseTransition disparition = new PauseTransition(Duration.seconds(7));
        disparition.setOnFinished(evenement -> {
            if (messageHost.getChildren().contains(banniere)) {
                messageHost.getChildren().remove(banniere);
            }
        });
        disparition.play();
    }

    private LotSaisie construireLot(PeriodePaieDto courante) {
        List<SaisieElementPaieDto> saisies = new ArrayList<>();
        List<Long> suppressions = new ArrayList<>();
        int creations = 0;
        int modifications = 0;
        int suppressionsNombre = 0;
        long periodeId = courante.id();
        for (LigneElement ligne : toutesLesLignes) {
            Long employeId = ligne.employe().id();
            if (employeId == null) {
                continue;
            }
            for (CelluleSaisie cellule : ligne.cellules().values()) {
                if (cellule.verrouillee() || cellule.invalide() || !cellule.estModifiee()) {
                    continue;
                }
                BigDecimal valeur = cellule.valeur();
                if (valeur == null || valeur.signum() == 0) {
                    for (ElementPaieDto element : cellule.elements()) {
                        suppressions.add(element.id());
                        suppressionsNombre++;
                    }
                } else if (cellule.elements().isEmpty()) {
                    saisies.add(cellule.saisie(null, employeId, periodeId));
                    creations++;
                } else {
                    saisies.add(cellule.saisie(cellule.elements().getFirst(), employeId, periodeId));
                    modifications++;
                }
            }
        }
        return new LotSaisie(saisies, suppressions, creations, modifications, suppressionsNombre);
    }

    private static String descriptionLot(LotSaisie lot) {
        List<String> parties = new ArrayList<>();
        if (lot.creations() > 0) {
            parties.add(lot.creations() + (lot.creations() == 1 ? " création" : " créations"));
        }
        if (lot.modifications() > 0) {
            parties.add(lot.modifications() + (lot.modifications() == 1 ? " modification" : " modifications"));
        }
        if (lot.suppressionsNombre() > 0) {
            parties.add(lot.suppressionsNombre() + (lot.suppressionsNombre() == 1 ? " suppression" : " suppressions"));
        }
        return parties.isEmpty() ? "aucun changement" : String.join(", ", parties);
    }

    private boolean aDesSaisiesInvalides() {
        return toutesLesLignes.stream().anyMatch(LigneElement::aDesErreurs);
    }

    private boolean estModifie() {
        return toutesLesLignes.stream().anyMatch(LigneElement::estModifie);
    }

    private boolean lectureSeule() {
        PeriodePaieDto courante = periode;
        return courante != null && !courante.statut().accepteSaisie();
    }

    private @Nullable String serviceSelectionne() {
        String valeur = filtreService.getValue();
        return valeur == null || TOUS_SERVICES.equals(valeur) ? null : valeur;
    }

    private static @Nullable String normaliser(@Nullable String valeur) {
        if (valeur == null) {
            return null;
        }
        String nettoyee = valeur.strip().toLowerCase(Locale.FRANCE);
        return nettoyee.isEmpty() ? null : nettoyee;
    }

    private static BigDecimal nullToZero(@Nullable BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }

    private static String afficherJours(BigDecimal jours) {
        return afficherQuantite(jours) + (jours.compareTo(BigDecimal.ONE) == 0 ? " jour" : " jours");
    }

    private static String afficherQuantite(BigDecimal quantite) {
        return quantite.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String libelleStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "brouillon";
            case CALCULEE -> "calculée";
            case VALIDEE -> "validée";
            case CLOTUREE -> "clôturée";
        };
    }

    private static String styleBadgeStatut(StatutPeriode statut) {
        return switch (statut) {
            case BROUILLON -> "badge-success";
            case CALCULEE -> "badge-info";
            case VALIDEE -> "badge-neutral";
            case CLOTUREE -> "badge-neutral";
        };
    }

    private static boolean messageVerrouillage(Throwable erreur) {
        String message = erreur.getMessage();
        if (message == null) {
            return false;
        }
        String normalise = message.toLowerCase(Locale.FRANCE);
        return normalise.contains("lecture seule") || normalise.contains("plus modifiables");
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur instanceof RegleMetierException || erreur instanceof DonneesInvalidesException) {
            return Objects.requireNonNullElse(erreur.getMessage(), defaut);
        }
        if (erreur == null) {
            return defaut;
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank() ? defaut : defaut + " " + message;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    private void rafraichirActions() {
        for (DetailCell cell : detailCells) {
            cell.rafraichir();
        }
    }

    private void ouvrirDetails(LigneElement ligne) {
        List<LigneElement.LigneDetail> details = ligne.lignesDetail();
        if (details.isEmpty()) {
            return;
        }
        long enAttente =
                details.stream().filter(LigneElement.LigneDetail::enAttente).count();
        ModalOverlay modal = new ModalOverlay("Détails de la saisie");
        VBox contenu = new VBox(18);
        contenu.getStyleClass().add("detail-contenu");

        Label employe =
                new Label(ligne.employe().nomComplet() + " · " + ligne.employe().matricule());
        employe.getStyleClass().add("detail-employe");
        Label sousTitre = new Label("Période " + (periode == null ? "" : periode.libelle()) + " · "
                + details.size() + (details.size() == 1 ? " ligne visible" : " lignes visibles")
                + (enAttente == 0 ? "" : " dont " + enAttente + " en attente"));
        sousTitre.getStyleClass().add("text-small");
        contenu.getChildren().addAll(employe, sousTitre);

        VBox lignesElements = new VBox(14);
        for (LigneElement.LigneDetail detail : details) {
            VBox bloc = new VBox(4);
            String position = detail.enAttente() ? " · en attente" : " · ligne " + detail.ligneNo();
            Label titre = new Label(libelleRubrique(detail.code()) + position);
            titre.getStyleClass().add("detail-line-title");
            Label valeurs = new Label("Montant " + MoneyCell.formater(detail.montant()) + " FCFA · Quantité "
                    + afficherQuantite(detail.quantite()) + " · Base "
                    + MoneyCell.formater(detail.base()) + " FCFA"
                    + (detail.taux() == null
                            ? ""
                            : " · Taux " + detail.taux().stripTrailingZeros().toPlainString()));
            valeurs.getStyleClass().add("text-small");
            valeurs.setWrapText(true);
            bloc.getChildren().addAll(titre, valeurs);
            ajouterCommentaire(bloc, ligne, detail, modal);
            lignesElements.getChildren().add(bloc);
        }
        contenu.getChildren().add(lignesElements);

        Label historiqueTitre = new Label("HISTORIQUE");
        historiqueTitre.getStyleClass().add("form-section-title");
        VBox historique = new VBox(6);
        historique.getStyleClass().add("detail-history");
        contenu.getChildren().addAll(historiqueTitre, historique);

        ScrollPane defilement = new ScrollPane(contenu);
        defilement.setFitToWidth(true);
        defilement.setPrefViewportHeight(420);
        defilement.setMaxHeight(440);
        defilement.getStyleClass().add("detail-scroll");
        modal.setContenu(defilement);
        Button fermer = new Button("Fermer");
        fermer.getStyleClass().addAll("btn", "btn-secondary");
        fermer.setOnAction(evenement -> modal.fermer());
        modal.ajouterAction(fermer);
        modal.ouvrir(overlayHost);

        if (!session.estAdministrateur()) {
            Label permission =
                    new Label("L'historique détaillé est réservé aux administrateurs. Chaque création, modification et "
                            + "suppression est journalisée dans l'audit.");
            permission.getStyleClass().add("text-small");
            permission.setWrapText(true);
            historique.getChildren().setAll(permission);
            return;
        }
        chargerHistorique(historique, details);
    }

    /**
     * Ajoute le bloc commentaire d'une ligne : edition en brouillon, lecture seule sur
     * une periode figee, ou message d'attente tant que la ligne n'est pas persistee.
     */
    private void ajouterCommentaire(
            VBox bloc, LigneElement ligne, LigneElement.LigneDetail detail, ModalOverlay modal) {
        Long elementId = detail.elementId();
        if (elementId == null || detail.enAttente()) {
            Label titre = new Label("Commentaire");
            titre.getStyleClass().add("field-label");
            Label attente = new Label(
                    elementId == null
                            ? "Le commentaire sera disponible après l'enregistrement de la ligne."
                            : "Enregistrez d'abord les modifications de la ligne dans la grille pour éditer son commentaire.");
            attente.getStyleClass().add("text-small");
            attente.setWrapText(true);
            bloc.getChildren().addAll(titre, attente);
            return;
        }

        boolean lectureSeule = lectureSeule();
        CommentaireSaisie saisie = new CommentaireSaisie(detail.commentaire(), lectureSeule);
        if (lectureSeule) {
            Label titre = new Label("Commentaire");
            titre.getStyleClass().add("field-label");
            Label valeur = new Label(saisie.texte() == null ? "Aucun commentaire." : saisie.texte());
            valeur.getStyleClass().add("text-small");
            valeur.setWrapText(true);
            Label aide = new Label("Lecture seule : la période " + libelleStatutPeriodeCourante()
                    + " n'accepte plus de modification.");
            aide.getStyleClass().add("field-help");
            aide.setWrapText(true);
            bloc.getChildren().addAll(titre, valeur, aide);
            if (saisie.erreur() != null) {
                Label avertissement = new Label(saisie.erreur());
                avertissement.getStyleClass().add("field-error-message");
                avertissement.setWrapText(true);
                bloc.getChildren().add(avertissement);
            }
            return;
        }

        TextArea zone = new TextArea(Objects.requireNonNullElse(saisie.texte(), ""));
        zone.getStyleClass().addAll("field", "detail-commentaire");
        zone.setWrapText(true);
        zone.setPrefRowCount(2);
        zone.setAccessibleText("Commentaire de la ligne " + detail.ligneNo());
        FormField champ = new FormField("Commentaire de la ligne " + detail.ligneNo(), zone);
        champ.setAide("Facultatif · " + CommentaireElement.LONGUEUR_MAX + " caractères maximum.");
        champ.setErreur(saisie.erreur());

        Label compteur = new Label(compteurCommentaire(saisie));
        compteur.getStyleClass().add("field-help");
        Button enregistrer = new Button("Enregistrer le commentaire");
        enregistrer.getStyleClass().addAll("btn", "btn-secondary");
        enregistrer.setDisable(!saisie.enregistrable());
        enregistrer.setAccessibleText("Enregistrer le commentaire de la ligne " + detail.ligneNo());

        zone.textProperty().addListener((observable, ancien, nouveau) -> {
            saisie.modifier(nouveau);
            champ.setErreur(saisie.erreur());
            compteur.setText(compteurCommentaire(saisie));
            enregistrer.setDisable(!saisie.enregistrable());
        });
        enregistrer.setOnAction(
                evenement -> enregistrerCommentaire(ligne, elementId, saisie, modal, enregistrer, champ));
        bloc.getChildren().addAll(champ, compteur, enregistrer);
    }

    private void enregistrerCommentaire(
            LigneElement ligne,
            long elementId,
            CommentaireSaisie saisie,
            ModalOverlay modal,
            Button bouton,
            FormField champ) {
        if (!saisie.enregistrable()) {
            return;
        }
        @Nullable String commentaire = saisie.valeur();
        bouton.setDisable(true);
        bouton.setText("Enregistrement…");
        Task<ElementPaieDto> tache = new Task<>() {
            @Override
            protected ElementPaieDto call() {
                return elementPaieService.modifierCommentaire(elementId, commentaire, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            ligne.mettreAJourCommentaire(elementId, commentaire);
            modal.fermer();
            afficherSucces("Commentaire enregistré.");
        });
        tache.setOnFailed(evenement -> {
            bouton.setText("Enregistrer le commentaire");
            bouton.setDisable(!saisie.enregistrable());
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                modal.fermer();
                surSessionExpiree.run();
                return;
            }
            champ.setErreur(messageErreur(erreur, "L'enregistrement du commentaire a échoué. Réessayez."));
        });
        demarrer(tache, "commentaire-element-paie237");
    }

    private static String compteurCommentaire(CommentaireSaisie saisie) {
        return saisie.longueur() + " / " + CommentaireElement.LONGUEUR_MAX + " caractères";
    }

    private String libelleStatutPeriodeCourante() {
        PeriodePaieDto courante = periode;
        return courante == null ? "" : libelleStatut(courante.statut());
    }

    private void chargerHistorique(VBox historique, List<LigneElement.LigneDetail> details) {
        List<Long> identifiants = details.stream()
                .map(LigneElement.LigneDetail::elementId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (identifiants.isEmpty()) {
            Label attente = new Label("Les lignes en attente n'ont pas encore d'historique : "
                    + "il sera disponible apres l'enregistrement.");
            attente.getStyleClass().add("text-small");
            attente.setWrapText(true);
            historique.getChildren().setAll(attente);
            return;
        }
        Label chargement = new Label("Chargement de l'historique…");
        chargement.getStyleClass().add("text-small");
        historique.getChildren().setAll(chargement);
        Task<List<JournalAuditDto>> tache = new Task<>() {
            @Override
            protected List<JournalAuditDto> call() {
                List<JournalAuditDto> entrees = new ArrayList<>();
                for (Long identifiant : identifiants) {
                    entrees.addAll(consultationAuditService.consulter(
                            new FiltreJournalAudit(
                                    null,
                                    null,
                                    null,
                                    ENTITE_ELEMENT,
                                    identifiant,
                                    null,
                                    null,
                                    FiltreJournalAudit.LIMITE_MAX,
                                    0),
                            session));
                }
                entrees.sort(Comparator.comparing(JournalAuditDto::horodatage)
                        .thenComparing(entree -> Objects.requireNonNullElse(entree.id(), 0L))
                        .reversed());
                return List.copyOf(entrees);
            }
        };
        tache.setOnSucceeded(evenement -> {
            List<JournalAuditDto> entrees = tache.getValue();
            if (entrees.isEmpty()) {
                Label vide = new Label("Aucune entrée d'audit pour ces lignes.");
                vide.getStyleClass().add("text-small");
                historique.getChildren().setAll(vide);
                return;
            }
            VBox liste = new VBox(8);
            for (JournalAuditDto entree : entrees) {
                VBox bloc = new VBox(1);
                Label entete =
                        new Label(DATE_HEURE.format(entree.horodatage()) + " · " + libelleAction(entree.action()));
                entete.getStyleClass().add("detail-history-title");
                Label description =
                        new Label(Objects.requireNonNullElse(entree.description(), "Action " + entree.action()));
                description.getStyleClass().add("text-small");
                description.setWrapText(true);
                bloc.getChildren().addAll(entete, description);
                liste.getChildren().add(bloc);
            }
            historique.getChildren().setAll(liste);
        });
        tache.setOnFailed(evenement -> {
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                Label refus = new Label("L'historique n'est pas accessible avec cette session.");
                refus.getStyleClass().add("text-small");
                historique.getChildren().setAll(refus);
                return;
            }
            Label echec = new Label("L'historique n'a pas pu être chargé. " + messageErreur(erreur, "Réessayez."));
            echec.getStyleClass().add("text-small");
            Button reessayer = new Button("Réessayer");
            reessayer.getStyleClass().add("btn-link");
            reessayer.setOnAction(action -> chargerHistorique(historique, details));
            historique.getChildren().setAll(echec, reessayer);
        });
        demarrer(tache, "historique-elements-paie237");
    }

    private static String libelleRubrique(String code) {
        return switch (code) {
            case "PRIME" -> "Primes";
            case "HEURE_SUP" -> "Heures supplémentaires";
            case "ABSENCE" -> "Absences";
            case "AVANCE" -> "Avances";
            default -> code;
        };
    }

    private static String libelleAction(String action) {
        return switch (action) {
            case ElementPaieService.ACTION_CREATION -> "Création";
            case ElementPaieService.ACTION_MODIFICATION -> "Modification";
            case ElementPaieService.ACTION_SUPPRESSION -> "Suppression";
            default -> action;
        };
    }

    /** Donnees chargees en une seule lecture coherente pour l'ecran. */
    private record Donnees(
            PeriodePaieDto periode,
            List<EmployeDto> employes,
            List<RubriqueDto> rubriques,
            List<ElementPaieDto> elements,
            TotauxElementsDto totaux) {}

    /** Lot de mutations issues des cellules modifiees. */
    private record LotSaisie(
            List<SaisieElementPaieDto> saisies,
            List<Long> suppressions,
            int creations,
            int modifications,
            int suppressionsNombre) {

        boolean vide() {
            return saisies.isEmpty() && suppressions.isEmpty();
        }
    }

    /**
     * Etat testable d'un commentaire dans la modale : normalisation, longueur maximale
     * et verrouillage en lecture seule, sans dependance JavaFX.
     */
    static final class CommentaireSaisie {

        private final boolean lectureSeule;
        private final @Nullable String initial;
        private @Nullable String texte;
        private @Nullable String erreur;

        CommentaireSaisie(@Nullable String initial, boolean lectureSeule) {
            this.lectureSeule = lectureSeule;
            this.initial = CommentaireElement.normaliserLecture(initial);
            this.texte = this.initial;
            if (CommentaireElement.estTropLong(this.initial)) {
                this.erreur = CommentaireElement.messageHistoriqueTropLong(this.initial);
            }
        }

        boolean lectureSeule() {
            return lectureSeule;
        }

        @Nullable
        String texte() {
            return texte;
        }

        int longueur() {
            return CommentaireElement.longueur(texte);
        }

        @Nullable
        String erreur() {
            return erreur;
        }

        void modifier(@Nullable String nouveau) {
            if (lectureSeule) {
                return;
            }
            String valeur = Objects.requireNonNullElse(nouveau, "");
            texte = valeur;
            erreur = CommentaireElement.estTropLong(valeur) ? CommentaireElement.MESSAGE_TROP_LONG : null;
        }

        @Nullable
        String valeur() {
            return erreur == null ? CommentaireElement.normaliserLecture(texte) : null;
        }

        boolean estModifie() {
            return erreur == null && !Objects.equals(initial, valeur());
        }

        boolean enregistrable() {
            return !lectureSeule && erreur == null && estModifie();
        }
    }

    /** Ligne de la grille : un employe et ses quatre cellules de saisie. */
    static final class LigneElement {

        private final EmployeDto employe;
        private final Map<String, CelluleSaisie> cellules = new LinkedHashMap<>();
        private List<ElementPaieDto> elements;

        LigneElement(EmployeDto employe, List<ElementPaieDto> elements) {
            this(employe, elements, Set.copyOf(CODES_EDITION));
        }

        LigneElement(EmployeDto employe, List<ElementPaieDto> elements, Set<String> codesActifs) {
            this.employe = employe;
            this.elements = List.copyOf(elements);
            Map<String, List<ElementPaieDto>> parCode = new LinkedHashMap<>();
            for (ElementPaieDto element : elements) {
                parCode.computeIfAbsent(element.rubrique().code(), cle -> new ArrayList<>())
                        .add(element);
            }
            for (String code : CODES_EDITION) {
                cellules.put(
                        code,
                        new CelluleSaisie(code, parCode.getOrDefault(code, List.of()), codesActifs.contains(code)));
            }
        }

        EmployeDto employe() {
            return employe;
        }

        List<ElementPaieDto> elements() {
            return elements;
        }

        /** Propage un commentaire enregistre sans recharger la grille ni perdre les saisies en attente. */
        void mettreAJourCommentaire(long elementId, @Nullable String commentaire) {
            elements = remplacerCommentaire(elements, elementId, commentaire);
            for (CelluleSaisie cellule : cellules.values()) {
                cellule.mettreAJourCommentaire(elementId, commentaire);
            }
        }

        private static List<ElementPaieDto> remplacerCommentaire(
                List<ElementPaieDto> source, long elementId, @Nullable String commentaire) {
            List<ElementPaieDto> remplaces = new ArrayList<>(source.size());
            for (ElementPaieDto element : source) {
                remplaces.add(element.id() == elementId ? element.avecCommentaire(commentaire) : element);
            }
            return List.copyOf(remplaces);
        }

        Map<String, CelluleSaisie> cellules() {
            return cellules;
        }

        CelluleSaisie cellule(String code) {
            return Objects.requireNonNull(cellules.get(code), "Cellule de saisie absente : " + code);
        }

        boolean aUneSaisie() {
            return nombreElements() > 0;
        }

        boolean aDesErreurs() {
            return cellules.values().stream().anyMatch(CelluleSaisie::invalide);
        }

        boolean estModifie() {
            return cellules.values().stream().anyMatch(CelluleSaisie::estModifiee);
        }

        int nombreElements() {
            int total = elements.size();
            for (CelluleSaisie cellule : cellules.values()) {
                if (!cellule.verrouillee() && cellule.estModifiee()) {
                    total += cellule.elementsCourants() - cellule.elements().size();
                }
            }
            return Math.max(0, total);
        }

        List<LigneDetail> lignesDetail() {
            List<LigneDetail> details = new ArrayList<>();
            Map<String, List<ElementPaieDto>> parCode = new LinkedHashMap<>();
            for (ElementPaieDto element : elements) {
                parCode.computeIfAbsent(element.rubrique().code(), cle -> new ArrayList<>())
                        .add(element);
            }
            for (Map.Entry<String, List<ElementPaieDto>> entree : parCode.entrySet()) {
                CelluleSaisie cellule = cellules.get(entree.getKey());
                List<ElementPaieDto> groupe = entree.getValue();
                if (cellule == null || cellule.verrouillee() || !cellule.estModifiee()) {
                    for (ElementPaieDto element : groupe) {
                        details.add(LigneDetail.depuis(element));
                    }
                } else if (cellule.estRenseignee()) {
                    details.add(cellule.versDetail(groupe.getFirst()));
                }
            }
            for (CelluleSaisie cellule : cellules.values()) {
                if (cellule.elements().isEmpty() && cellule.estModifiee() && cellule.estRenseignee()) {
                    details.add(cellule.versDetail(null));
                }
            }
            return List.copyOf(details);
        }

        boolean detailsDisponibles() {
            return !lignesDetail().isEmpty();
        }

        /** Ligne visible dans le detail : persistee ou en attente d'enregistrement. */
        record LigneDetail(
                @Nullable Long elementId,
                String code,
                int ligneNo,
                BigDecimal base,
                BigDecimal quantite,
                @Nullable BigDecimal taux,
                BigDecimal montant,
                @Nullable String commentaire,
                boolean enAttente) {

            static LigneDetail depuis(ElementPaieDto element) {
                return new LigneDetail(
                        element.id(),
                        element.rubrique().code(),
                        element.ligneNo(),
                        element.base(),
                        element.quantite(),
                        element.taux(),
                        element.montant(),
                        element.commentaire(),
                        false);
            }
        }
    }

    /** Valeur en attente d'une cellule, initialisee depuis les lignes persistees. */
    static final class CelluleSaisie {

        private final String code;
        private List<ElementPaieDto> elements;
        private final boolean quantite;
        private final boolean verrouillee;
        private final @Nullable String motifVerrouillage;
        private final @Nullable BigDecimal valeurInitiale;
        private @Nullable BigDecimal valeur;
        private @Nullable String texteInvalide;
        private boolean invalide;

        CelluleSaisie(String code, List<ElementPaieDto> elements, boolean rubriqueActive) {
            this.code = code;
            this.elements = List.copyOf(elements);
            this.quantite = "ABSENCE".equals(code);
            if (!rubriqueActive) {
                this.verrouillee = true;
                this.motifVerrouillage = "Rubrique inactive : la saisie est en lecture seule.";
                this.valeurInitiale = elements.isEmpty() ? null : somme(elements, quantite);
            } else if (elements.isEmpty()) {
                this.verrouillee = false;
                this.motifVerrouillage = null;
                this.valeurInitiale = null;
            } else if (elements.size() > 1) {
                this.verrouillee = true;
                this.motifVerrouillage = "Plusieurs lignes existent pour cette rubrique. "
                        + "La modification inline est bloquée : ouvrez « Détails » pour les consulter.";
                this.valeurInitiale = somme(elements, quantite);
            } else {
                ElementPaieDto unique = elements.getFirst();
                if (quantite && unique.montant().signum() > 0) {
                    this.verrouillee = true;
                    this.motifVerrouillage = "Cette absence est saisie en montant explicite. "
                            + "La modification inline est bloquée : ouvrez « Détails » pour la consulter.";
                    this.valeurInitiale = unique.quantite();
                } else {
                    this.verrouillee = false;
                    this.motifVerrouillage = null;
                    this.valeurInitiale = quantite ? unique.quantite() : unique.montant();
                }
            }
            this.valeur = this.valeurInitiale;
        }

        String code() {
            return code;
        }

        List<ElementPaieDto> elements() {
            return elements;
        }

        void mettreAJourCommentaire(long elementId, @Nullable String commentaire) {
            elements = LigneElement.remplacerCommentaire(elements, elementId, commentaire);
        }

        boolean quantite() {
            return quantite;
        }

        boolean verrouillee() {
            return verrouillee;
        }

        @Nullable
        String motifVerrouillage() {
            return motifVerrouillage;
        }

        @Nullable
        BigDecimal valeurInitiale() {
            return valeurInitiale;
        }

        @Nullable
        BigDecimal valeur() {
            return valeur;
        }

        void appliquer(@Nullable BigDecimal nouvelleValeur) {
            if (verrouillee) {
                return;
            }
            valeur = nouvelleValeur;
            invalide = false;
            texteInvalide = null;
        }

        void marquerInvalide(String texte) {
            invalide = true;
            texteInvalide = texte;
        }

        boolean invalide() {
            return invalide;
        }

        boolean estRenseignee() {
            return valeur != null && valeur.signum() > 0;
        }

        boolean estModifiee() {
            if (verrouillee || invalide) {
                return false;
            }
            return compare(valeurInitiale, valeur) != 0;
        }

        int elementsCourants() {
            if (verrouillee) {
                return elements.size();
            }
            if (valeur == null || valeur.signum() == 0) {
                return 0;
            }
            return elements.isEmpty() ? 1 : elements.size();
        }

        String texte() {
            if (invalide && texteInvalide != null) {
                return texteInvalide;
            }
            if (valeur == null) {
                return "";
            }
            if (quantite) {
                return afficherQuantite(valeur);
            }
            return MoneyCell.formater(valeur);
        }

        String libelle() {
            return libelleRubrique(code);
        }

        LigneElement.LigneDetail versDetail(@Nullable ElementPaieDto existant) {
            BigDecimal nouvelleValeur = Objects.requireNonNull(valeur, "Valeur de cellule absente.");
            if (quantite) {
                return new LigneElement.LigneDetail(
                        existant == null ? null : existant.id(),
                        code,
                        existant == null ? 0 : existant.ligneNo(),
                        existant == null ? BigDecimal.ZERO : existant.base(),
                        nouvelleValeur,
                        existant == null ? null : existant.taux(),
                        BigDecimal.ZERO,
                        existant == null ? null : existant.commentaire(),
                        true);
            }
            return new LigneElement.LigneDetail(
                    existant == null ? null : existant.id(),
                    code,
                    existant == null ? 0 : existant.ligneNo(),
                    existant == null ? BigDecimal.ZERO : existant.base(),
                    existant == null ? BigDecimal.ONE : existant.quantite(),
                    existant == null ? null : existant.taux(),
                    nouvelleValeur,
                    existant == null ? null : existant.commentaire(),
                    true);
        }

        SaisieElementPaieDto saisie(@Nullable ElementPaieDto existant, long employeId, long periodeId) {
            BigDecimal nouvelleValeur = Objects.requireNonNull(valeur, "Valeur de cellule absente.");
            if (quantite) {
                return new SaisieElementPaieDto(
                        existant == null ? null : existant.id(),
                        employeId,
                        periodeId,
                        code,
                        existant == null ? BigDecimal.ZERO : existant.base(),
                        nouvelleValeur,
                        existant == null ? null : existant.taux(),
                        BigDecimal.ZERO,
                        existant == null ? null : existant.commentaire());
            }
            return new SaisieElementPaieDto(
                    existant == null ? null : existant.id(),
                    employeId,
                    periodeId,
                    code,
                    existant == null ? BigDecimal.ZERO : existant.base(),
                    existant == null ? BigDecimal.ONE : existant.quantite(),
                    existant == null ? null : existant.taux(),
                    nouvelleValeur,
                    existant == null ? null : existant.commentaire());
        }

        private static BigDecimal somme(List<ElementPaieDto> elements, boolean quantite) {
            BigDecimal total = BigDecimal.ZERO;
            for (ElementPaieDto element : elements) {
                total = total.add(quantite ? element.quantite() : element.montant());
            }
            return total;
        }

        private static int compare(@Nullable BigDecimal gauche, @Nullable BigDecimal droite) {
            BigDecimal valeurGauche = nullToZero(gauche);
            BigDecimal valeurDroite = nullToZero(droite);
            return valeurGauche.compareTo(valeurDroite);
        }
    }

    /** Cellule Employe : nom, matricule et marqueurs de statut. */
    private static final class EmployeCell extends TableCell<LigneElement, LigneElement> {

        @Override
        protected void updateItem(LigneElement item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            Label nom = new Label(item.employe().nomComplet());
            nom.getStyleClass().add("table-employe-nom");
            Label matricule = new Label(item.employe().matricule());
            matricule.getStyleClass().add("table-employe-matricule");
            HBox marqueurs = new HBox(6, matricule);
            marqueurs.setAlignment(Pos.CENTER_LEFT);
            if (item.employe().statut() == StatutEmploye.SUSPENDU) {
                marqueurs.getChildren().add(new Badge("Suspendu", Badge.Variante.AVERTISSEMENT));
            } else if (item.employe().statut() == StatutEmploye.SORTI) {
                marqueurs.getChildren().add(new Badge("Sorti", Badge.Variante.NEUTRE));
            } else if (item.employe().contrat() == null) {
                marqueurs.getChildren().add(new Badge("Sans contrat", Badge.Variante.NEUTRE));
            }
            VBox contenu = new VBox(1, nom, marqueurs);
            contenu.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(contenu);
            setAccessibleText(item.employe().nomComplet() + ", matricule "
                    + item.employe().matricule() + ", "
                    + LibellesEmploye.statut(item.employe().statut()));
        }
    }

    /** Cellule de saisie inline : met a jour le modele sans ecrire en base. */
    private final class CelluleGrille extends TableCell<LigneElement, LigneElement> {

        private final String code;
        private final TextField champ = new TextField();
        private @Nullable LigneElement ligneCourante;
        private boolean miseAJour;

        @SuppressWarnings("NullAway") // TextFormatter utilise null pour rejeter une saisie.
        CelluleGrille(String code) {
            this.code = code;
            champ.getStyleClass().addAll("field", "cell-field");
            champ.setTextFormatter(new TextFormatter<String>(change -> {
                if (!change.isContentChange()) {
                    return change;
                }
                return change.getControlNewText().matches("[0-9\\s\\u00A0\\u202F.,]*") ? change : null;
            }));
            champ.textProperty().addListener((observable, ancien, nouveau) -> {
                if (miseAJour) {
                    return;
                }
                LigneElement ligne = ligneCourante;
                if (ligne == null) {
                    return;
                }
                CelluleSaisie cellule = ligne.cellule(code);
                if (cellule.verrouillee()) {
                    return;
                }
                SaisieNumerique.Resultat resultat = SaisieNumerique.analyser(nouveau, cellule.quantite());
                if (resultat.etat() == SaisieNumerique.Etat.INVALIDE) {
                    cellule.marquerInvalide(nouveau == null ? "" : nouveau);
                } else {
                    cellule.appliquer(resultat.valeur());
                }
                mettreAJourStyleDirty(cellule);
                mettreAJourEtatModifie();
                mettreAJourTotaux();
                rafraichirActions();
            });
            champ.focusedProperty().addListener((observable, ancien, focus) -> {
                if (!focus) {
                    normaliser();
                }
            });
            champ.setOnAction(evenement -> normaliser());
        }

        @Override
        protected void updateItem(LigneElement item, boolean empty) {
            super.updateItem(item, empty);
            miseAJour = true;
            if (empty || item == null) {
                ligneCourante = null;
                champ.setText("");
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                miseAJour = false;
                return;
            }
            ligneCourante = item;
            CelluleSaisie cellule = item.cellule(code);
            champ.setText(cellule.texte());
            champ.setPromptText(cellule.estRenseignee() ? "" : (lectureSeule() || cellule.verrouillee() ? "—" : "0"));
            champ.setEditable(!lectureSeule() && !enregistrementEnCours && !cellule.verrouillee());
            champ.setTooltip(tooltipCellule(cellule));
            champ.setAccessibleText(cellule.libelle() + " de " + item.employe().nomComplet()
                    + (cellule.verrouillee() ? ", lecture seule" : "")
                    + (cellule.invalide() ? ", erreur de format" : ""));
            champ.setAccessibleHelp(cellule.invalide() ? SaisieNumerique.messageFormat(cellule.quantite()) : null);
            mettreAJourStyleDirty(cellule);
            setText(null);
            setGraphic(champ);
            setAccessibleText(champ.getAccessibleText());
            miseAJour = false;
        }

        private void mettreAJourStyleDirty(CelluleSaisie cellule) {
            champ.getStyleClass().remove("cell-dirty");
            champ.getStyleClass().remove("cell-invalid");
            champ.getStyleClass().remove("cell-field-readonly");
            if (cellule.invalide()) {
                champ.getStyleClass().add("cell-invalid");
                return;
            }
            if (cellule.estModifiee()) {
                champ.getStyleClass().add("cell-dirty");
            }
            if (cellule.verrouillee() || lectureSeule() || enregistrementEnCours) {
                champ.getStyleClass().add("cell-field-readonly");
            }
        }

        private @Nullable Tooltip tooltipCellule(CelluleSaisie cellule) {
            if (cellule.invalide()) {
                return new Tooltip(SaisieNumerique.messageFormat(cellule.quantite()));
            }
            if (cellule.verrouillee()) {
                String motif = cellule.motifVerrouillage();
                return new Tooltip(motif == null ? "Cellule en lecture seule." : motif);
            }
            if (lectureSeule()) {
                return new Tooltip("Période en lecture seule : cette cellule ne peut pas être modifiée.");
            }
            return null;
        }

        private void normaliser() {
            LigneElement ligne = ligneCourante;
            if (ligne == null) {
                return;
            }
            miseAJour = true;
            champ.setText(ligne.cellule(code).texte());
            miseAJour = false;
        }
    }

    /** Action de ligne : ouvre le detail, le commentaire et l'historique. */
    private final class DetailCell extends TableCell<LigneElement, LigneElement> {

        private final Button bouton = new Button("Détails");

        DetailCell() {
            detailCells.add(this);
            bouton.getStyleClass().add("btn-link");
            bouton.setMnemonicParsing(false);
            bouton.setOnAction(evenement -> {
                LigneElement item = getItem();
                if (item != null) {
                    getTableView().getSelectionModel().select(getIndex());
                    ouvrirDetails(item);
                }
            });
        }

        @Override
        protected void updateItem(LigneElement item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            setText(null);
            setGraphic(bouton);
            rafraichir();
        }

        void rafraichir() {
            LigneElement item = getItem();
            boolean disponible = !isEmpty() && item != null && item.detailsDisponibles();
            bouton.setDisable(!disponible);
            String texte = disponible
                    ? "Ouvrir les détails et l'historique de "
                            + Objects.requireNonNull(item).employe().nomComplet()
                    : "Aucune ligne visible pour "
                            + (item == null ? "cet employé" : item.employe().nomComplet());
            bouton.setAccessibleText(texte);
            setAccessibleText(texte);
        }
    }
}
