package cm.paie237.ui.controller;

import cm.paie237.application.dto.BulletinDto;
import cm.paie237.application.dto.ContratDto;
import cm.paie237.application.dto.ContratEmployeDto;
import cm.paie237.application.dto.EmployeDto;
import cm.paie237.application.dto.ModifierEmployeDto;
import cm.paie237.application.dto.NouveauContratDto;
import cm.paie237.application.dto.NouvelEmployeDto;
import cm.paie237.application.dto.PeriodePaieDto;
import cm.paie237.application.service.ContratService;
import cm.paie237.application.service.EmployeService;
import cm.paie237.application.service.PaieService;
import cm.paie237.domain.exception.AccesRefuseException;
import cm.paie237.domain.exception.RegleMetierException;
import cm.paie237.domain.model.StatutEmploye;
import cm.paie237.domain.security.Session;
import cm.paie237.ui.component.Badge;
import cm.paie237.ui.component.BadgeCell;
import cm.paie237.ui.component.Banner;
import cm.paie237.ui.component.DossierEmploye;
import cm.paie237.ui.component.Drawer;
import cm.paie237.ui.component.EmptyState;
import cm.paie237.ui.component.FormField;
import cm.paie237.ui.component.FormulaireContrat;
import cm.paie237.ui.component.FormulaireEmploye;
import cm.paie237.ui.component.Icon;
import cm.paie237.ui.component.IconName;
import cm.paie237.ui.component.LibellesEmploye;
import cm.paie237.ui.component.ModalOverlay;
import cm.paie237.ui.component.MoneyCell;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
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
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ecran liste des employes et dossier en panneau lateral.
 *
 * <p>Le controleur ne lit que les services applicatifs et les DTO. La recherche, les
 * filtres et la liste passent par {@link EmployeService} ; le brut du mois vient des
 * bulletins figes de la periode selectionnee ({@link PaieService}). La creation et la
 * modification utilisent {@link ModalOverlay} et le formulaire du design system.</p>
 */
@SuppressWarnings({"NullAway.Init", "UnusedMethod"})
public final class EmployesController {

    private static final Logger LOG = LoggerFactory.getLogger(EmployesController.class);
    private static final String TOUS_SERVICES = "Tous les services";
    private static final String TOUS_STATUTS = "Tous les statuts";
    private static final String VALEUR_ABSENTE = "—";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);

    private final Session session;
    private final @Nullable PeriodePaieDto periode;
    private final EmployeService employeService;
    private final ContratService contratService;
    private final PaieService paieService;
    private final StackPane overlayHost;
    private final Runnable surSessionExpiree;
    private final ObservableList<LigneEmploye> lignes = FXCollections.observableArrayList();
    private final Set<String> servicesConnus = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final PauseTransition attenteRecherche = new PauseTransition(Duration.millis(250));

    private long generationListe;
    private long generationDossier;
    private boolean initialise;
    private boolean reinitialisation;
    private boolean miseAJourServices;
    private Button boutonEffacer;
    private @Nullable Drawer drawer;
    private @Nullable EmployeDto employeDossier;
    private final HistoriqueContrats historique;

    @FXML
    private Button ajouterButton;

    @FXML
    private StackPane rechercheBox;

    @FXML
    private TextField rechercheField;

    @FXML
    private ComboBox<String> filtreService;

    @FXML
    private ComboBox<String> filtreStatut;

    @FXML
    private Label compteurLabel;

    @FXML
    private VBox messageHost;

    @FXML
    private VBox chargementBox;

    @FXML
    private VBox contenuBox;

    @FXML
    private VBox carteTable;

    @FXML
    private VBox aucunResultatHost;

    @FXML
    private VBox erreurBox;

    @FXML
    private TableView<LigneEmploye> table;

    @FXML
    private Label piedLabel;

    public EmployesController(
            Session session,
            @Nullable PeriodePaieDto periode,
            EmployeService employeService,
            ContratService contratService,
            PaieService paieService,
            StackPane overlayHost,
            Runnable surSessionExpiree) {
        this.session = session;
        this.periode = periode;
        this.employeService = employeService;
        this.contratService = contratService;
        this.historique = new HistoriqueContrats(id -> contratService.historique(id, session));
        this.paieService = paieService;
        this.overlayHost = overlayHost;
        this.surSessionExpiree = surSessionExpiree;
    }

    @FXML
    private void initialize() {
        configurerRecherche();
        configurerFiltres();
        configurerTable();
        ajouterButton.setGraphic(new Icon(IconName.PLUS, 16));
        construireSquelette();
        initialise = true;
        chargerListe();
    }

    @FXML
    private void onAjouter() {
        ouvrirFormulaire(null);
    }

    @FXML
    private void onReinitialiser() {
        reinitialisation = true;
        rechercheField.clear();
        filtreService.setValue(TOUS_SERVICES);
        filtreStatut.setValue(TOUS_STATUTS);
        reinitialisation = false;
        attenteRecherche.stop();
        boutonEffacer.setVisible(false);
        chargerListe();
        rechercheField.requestFocus();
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
        attenteRecherche.setOnFinished(evenement -> chargerListe());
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
            chargerListe();
        });
    }

    private void configurerFiltres() {
        filtreService.getItems().setAll(TOUS_SERVICES);
        filtreService.setValue(TOUS_SERVICES);
        filtreService.valueProperty().addListener((observable, ancien, nouveau) -> {
            if (initialise && !miseAJourServices && !reinitialisation) {
                chargerListe();
            }
        });

        filtreStatut.getItems().setAll(TOUS_STATUTS, "Actif", "Suspendu", "Sorti");
        filtreStatut.setValue(TOUS_STATUTS);
        filtreStatut.valueProperty().addListener((observable, ancien, nouveau) -> {
            if (initialise && !reinitialisation) {
                chargerListe();
            }
        });
    }

    private void configurerTable() {
        TableColumn<LigneEmploye, LigneEmploye> employe = new TableColumn<>("Employé");
        employe.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        employe.setCellFactory(colonne -> new EmployeCell());
        employe.setComparator(Comparator.comparing(
                (LigneEmploye ligne) -> ligne.employe().nomComplet(), String.CASE_INSENSITIVE_ORDER));
        employe.setPrefWidth(290);
        employe.setMinWidth(220);

        TableColumn<LigneEmploye, String> service = new TableColumn<>("Service");
        service.setCellValueFactory(donnees ->
                new ReadOnlyStringWrapper(libelleService(donnees.getValue().employe())));
        service.setPrefWidth(150);
        service.setMinWidth(110);

        TableColumn<LigneEmploye, String> contrat = new TableColumn<>("Contrat");
        contrat.setCellValueFactory(donnees ->
                new ReadOnlyStringWrapper(libelleContrat(donnees.getValue().employe())));
        contrat.setPrefWidth(100);
        contrat.setMinWidth(80);

        TableColumn<LigneEmploye, LigneEmploye> brut = new TableColumn<>("Brut (FCFA)");
        brut.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        brut.setCellFactory(colonne -> new BrutCell());
        brut.setComparator((gauche, droite) -> {
            BigDecimal valeurGauche = gauche == null ? null : gauche.brut();
            BigDecimal valeurDroite = droite == null ? null : droite.brut();
            return Comparator.nullsFirst(Comparator.<BigDecimal>naturalOrder()).compare(valeurGauche, valeurDroite);
        });
        brut.setPrefWidth(135);
        brut.setMinWidth(110);

        TableColumn<LigneEmploye, String> statut = new TableColumn<>("Statut");
        statut.setCellValueFactory(donnees -> new ReadOnlyStringWrapper(
                LibellesEmploye.statut(donnees.getValue().employe().statut())));
        statut.setCellFactory(colonne -> new BadgeCell<>(EmployesController::varianteBadge));
        statut.setPrefWidth(120);
        statut.setMinWidth(100);

        TableColumn<LigneEmploye, LigneEmploye> action = new TableColumn<>("Action");
        action.setCellValueFactory(donnees -> new ReadOnlyObjectWrapper<>(donnees.getValue()));
        action.setCellFactory(colonne -> new ActionCell(this::ouvrirDossier));
        action.setSortable(false);
        action.setPrefWidth(100);
        action.setMinWidth(90);

        table.getColumns().setAll(List.of(employe, service, contrat, brut, statut, action));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(48);
        table.setItems(lignes);
        table.getSortOrder().add(employe);
        table.setOnKeyPressed(this::gererToucheTable);
        table.setOnMouseClicked(evenement -> {
            LigneEmploye selection = table.getSelectionModel().getSelectedItem();
            if (evenement.getClickCount() == 2 && selection != null) {
                ouvrirDossier(selection);
            }
        });
        table.sceneProperty().addListener((observable, ancienne, nouvelle) -> {
            table.prefHeightProperty().unbind();
            if (nouvelle != null) {
                table.prefHeightProperty()
                        .bind(Bindings.max(280, nouvelle.heightProperty().subtract(410)));
            }
        });
    }

    private void gererToucheTable(KeyEvent evenement) {
        if (evenement.getCode() == KeyCode.ENTER) {
            LigneEmploye selection = table.getSelectionModel().getSelectedItem();
            if (selection != null) {
                ouvrirDossier(selection);
                evenement.consume();
            }
        }
    }

    private void chargerListe() {
        attenteRecherche.stop();
        boolean filtres = filtresActifs();
        String terme = rechercheField.getText();
        StatutEmploye statut = statutSelectionne();
        String service = serviceSelectionne();
        Long periodeId = periode == null ? null : periode.id();
        long generation = ++generationListe;
        afficherChargement();

        Task<List<LigneEmploye>> tache = new Task<>() {
            @Override
            protected List<LigneEmploye> call() {
                List<EmployeDto> employes = employeService.rechercher(terme, statut, service, session);
                Map<Long, BulletinDto> bulletins = new HashMap<>();
                if (periodeId != null) {
                    for (BulletinDto bulletin : paieService.bulletinsPeriode(periodeId, session)) {
                        bulletins.put(bulletin.employeId(), bulletin);
                    }
                }
                List<LigneEmploye> resultats = new ArrayList<>(employes.size());
                for (EmployeDto employe : employes) {
                    Long employeId = employe.id();
                    resultats.add(new LigneEmploye(employe, employeId == null ? null : bulletins.get(employeId)));
                }
                return List.copyOf(resultats);
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationListe) {
                return;
            }
            afficher(tache.getValue(), filtres);
        });
        tache.setOnFailed(evenement -> {
            if (generation != generationListe) {
                return;
            }
            afficherErreur(tache.getException());
        });
        demarrer(tache, "liste-employes-paie237");
    }

    private void afficher(List<LigneEmploye> resultats, boolean filtres) {
        chargementBox.setVisible(false);
        chargementBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        contenuBox.setVisible(true);
        contenuBox.setManaged(true);

        if (!filtres) {
            Set<String> services = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (LigneEmploye ligne : resultats) {
                String service = ligne.employe().contrat() == null
                        ? null
                        : ligne.employe().contrat().service();
                if (service != null && !service.isBlank()) {
                    services.add(service);
                }
            }
            if (!services.equals(servicesConnus)) {
                servicesConnus.clear();
                servicesConnus.addAll(services);
                rafraichirServices();
            }
        }

        lignes.setAll(resultats);
        mettreAJourCompteur(resultats.size(), filtres);

        if (resultats.isEmpty()) {
            carteTable.setVisible(false);
            carteTable.setManaged(false);
            aucunResultatHost.setVisible(true);
            aucunResultatHost.setManaged(true);
            aucunResultatHost.getChildren().setAll(construireEtatVide(filtres));
        } else {
            aucunResultatHost.setVisible(false);
            aucunResultatHost.setManaged(false);
            carteTable.setVisible(true);
            carteTable.setManaged(true);
            table.scrollTo(0);
        }
    }

    private EmptyState construireEtatVide(boolean filtres) {
        if (filtres) {
            EmptyState etat = new EmptyState(
                    IconName.RECHERCHE,
                    "Aucun employé ne correspond à ces filtres.",
                    "Modifiez la recherche ou réinitialisez les filtres pour retrouver les dossiers.");
            etat.ajouterAction("Réinitialiser", this::onReinitialiser);
            return etat;
        }
        EmptyState etat = new EmptyState(
                IconName.EMPLOYES,
                "Aucun employé enregistré",
                "Créez votre premier dossier employé pour préparer la paie.");
        etat.ajouterAction("Ajouter un employé", this::onAjouter);
        return etat;
    }

    private void afficherChargement() {
        chargementBox.setVisible(true);
        chargementBox.setManaged(true);
        contenuBox.setVisible(false);
        contenuBox.setManaged(false);
        erreurBox.setVisible(false);
        erreurBox.setManaged(false);
        compteurLabel.setText("Chargement…");
    }

    private void afficherErreur(@Nullable Throwable erreur) {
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
        compteurLabel.setText(VALEUR_ABSENTE);
        String detail = erreur == null
                ? ""
                : " " + Objects.requireNonNullElse(erreur.getMessage(), "Une erreur inattendue est survenue.");
        EmptyState etat = new EmptyState(
                IconName.ALERTE_CERCLE,
                "Liste des employés indisponible",
                "Les dossiers n'ont pas pu être chargés." + detail);
        etat.ajouterAction("Réessayer", this::chargerListe);
        erreurBox.getChildren().setAll(etat);
        if (erreur != null) {
            LOG.error("Chargement de la liste des employes impossible", erreur);
        }
    }

    private void mettreAJourCompteur(int nombre, boolean filtres) {
        String compteur = nombre + (nombre == 1 ? " employé" : " employés");
        if (filtres) {
            compteur += " · filtres actifs";
        }
        compteurLabel.setText(compteur);
        String pied = nombre + (nombre == 1 ? " dossier" : " dossiers");
        pied += filtres ? " · résultats filtrés" : " · Faites défiler la liste pour voir tous les employés";
        piedLabel.setText(pied);
    }

    private void construireSquelette() {
        VBox contenu = new VBox();
        HBox entete = new HBox(24);
        entete.getStyleClass().addAll("skeleton-row", "skeleton-header");
        entete.getChildren()
                .addAll(
                        squelette(190, 10),
                        squelette(90, 10),
                        squelette(70, 10),
                        squelette(90, 10),
                        squelette(70, 10),
                        squelette(60, 10));
        contenu.getChildren().add(entete);
        for (int index = 0; index < 6; index++) {
            HBox rangee = new HBox(24);
            rangee.getStyleClass().add("skeleton-row");
            rangee.getChildren()
                    .addAll(
                            squelette(190, 12),
                            squelette(100, 12),
                            squelette(70, 12),
                            squelette(90, 12),
                            squelette(70, 22),
                            squelette(60, 12));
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

    private void ouvrirFormulaire(@Nullable EmployeDto employe) {
        FormulaireEmploye.Mode mode =
                employe == null ? FormulaireEmploye.Mode.CREATION : FormulaireEmploye.Mode.MODIFICATION;
        FormulaireEmploye formulaire = new FormulaireEmploye(mode, employe);
        ModalOverlay modal = new ModalOverlay(
                mode == FormulaireEmploye.Mode.CREATION ? "Ajouter un employé" : "Modifier le dossier employé");
        modal.setContenu(formulaire);

        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button enregistrer =
                boutonPrimaire(mode == FormulaireEmploye.Mode.CREATION ? "Créer l'employé" : "Enregistrer");
        String libelle = enregistrer.getText();
        enregistrer.setOnAction(evenement -> soumettreFormulaire(modal, formulaire, employe, enregistrer, libelle));
        modal.ajouterAction(annuler);
        modal.ajouterAction(enregistrer);
        modal.addEventFilter(KeyEvent.KEY_PRESSED, evenement -> {
            if (evenement.isControlDown() && evenement.getCode() == KeyCode.S) {
                soumettreFormulaire(modal, formulaire, employe, enregistrer, libelle);
                evenement.consume();
            }
        });
        modal.ouvrir(overlayHost);
    }

    private void soumettreFormulaire(
            ModalOverlay modal,
            FormulaireEmploye formulaire,
            @Nullable EmployeDto existant,
            Button bouton,
            String libelle) {
        if (bouton.isDisabled()) {
            return;
        }
        if (existant == null) {
            Optional<NouvelEmployeDto> dto = formulaire.nouvelEmploye();
            if (dto.isEmpty()) {
                return;
            }
            NouvelEmployeDto nouveau = dto.get();
            lancerEnregistrement(
                    modal, formulaire, bouton, libelle, () -> employeService.creer(nouveau, session), true);
        } else {
            Optional<ModifierEmployeDto> dto = formulaire.modification();
            if (dto.isEmpty()) {
                return;
            }
            long employeId = Objects.requireNonNull(existant.id(), "Identifiant employe manquant.");
            ModifierEmployeDto modification = dto.get();
            lancerEnregistrement(
                    modal,
                    formulaire,
                    bouton,
                    libelle,
                    () -> employeService.modifier(employeId, modification, session),
                    false);
        }
    }

    private void lancerEnregistrement(
            ModalOverlay modal,
            FormulaireEmploye formulaire,
            Button bouton,
            String libelle,
            Supplier<EmployeDto> action,
            boolean creation) {
        formulaire.effacerMessage();
        bouton.setDisable(true);
        bouton.setText("Enregistrement…");
        Task<EmployeDto> tache = new Task<>() {
            @Override
            protected EmployeDto call() {
                return action.get();
            }
        };
        tache.setOnSucceeded(evenement -> {
            EmployeDto resultat = tache.getValue();
            modal.fermer();
            afficherSucces((creation ? "L'employé " : "Le dossier de ")
                    + resultat.nomComplet()
                    + (creation ? " a été créé." : " a été mis à jour."));
            mettreAJourServicesConnus(resultat);
            if (!creation) {
                rafraichirDossier(resultat);
            }
            chargerListe();
        });
        tache.setOnFailed(evenement -> {
            bouton.setDisable(false);
            bouton.setText(libelle);
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                modal.fermer();
                surSessionExpiree.run();
                return;
            }
            formulaire.afficherErreur(messageErreur(erreur, "L'enregistrement a échoué. Réessayez."));
        });
        demarrer(tache, "enregistrement-employe-paie237");
    }

    private void ouvrirDossier(LigneEmploye selection) {
        fermerDossier();
        EmployeDto employe = selection.employe();
        Long employeId = employe.id();
        if (employeId == null) {
            historique.reinitialiser();
        } else {
            historique.demarrer(employeId);
        }
        Drawer panneau = new Drawer("Dossier employé", employe.nomComplet() + " · " + employe.matricule());
        panneau.setContenu(construireDossier(employe));

        Button fermer = boutonSecondaire("Fermer");
        fermer.setOnAction(evenement -> fermerDossier());
        Button modifier = boutonPrimaire("Modifier le dossier");
        modifier.setOnAction(evenement -> ouvrirFormulaire(employeDossier == null ? employe : employeDossier));
        panneau.ajouterAction(fermer);
        if (session.estAdministrateur()) {
            Button archiver = boutonDanger("Archiver");
            archiver.setOnAction(evenement -> {
                EmployeDto cible = employeDossier == null ? employe : employeDossier;
                confirmerArchivage(cible);
            });
            panneau.ajouterAction(archiver);
        }
        panneau.ajouterAction(modifier);
        panneau.setSurFermeture(this::fermerDossier);
        drawer = panneau;
        employeDossier = employe;
        table.getSelectionModel().select(selection);
        panneau.ouvrir(overlayHost);
        if (employeId != null) {
            lancerChargementHistorique(++generationDossier, () -> historique.charger(employeId));
        }
    }

    private DossierEmploye construireDossier(EmployeDto employe) {
        return new DossierEmploye(
                employe,
                historique.contrats(),
                historique.chargementEnCours(),
                historique.erreur(),
                session.estAdministrateur(),
                () -> ouvrirNouveauContrat(employeCourant(employe)),
                () -> ouvrirCloture(employeCourant(employe)),
                this::reessayerHistorique);
    }

    private EmployeDto employeCourant(EmployeDto secours) {
        EmployeDto courant = employeDossier;
        return courant == null ? secours : courant;
    }

    private void reessayerHistorique() {
        EmployeDto employe = employeDossier;
        if (employe == null || employe.id() == null) {
            return;
        }
        chargerHistorique(employe, ++generationDossier);
    }

    private void lancerChargementHistorique(long generation, Runnable chargement) {
        rafraichirContenuDossier();
        Task<Void> tache = new Task<>() {
            @Override
            protected Void call() {
                chargement.run();
                return null;
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationDossier) {
                return;
            }
            rafraichirContenuDossier();
        });
        tache.setOnFailed(evenement -> {
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                fermerDossier();
                surSessionExpiree.run();
                return;
            }
            if (generation != generationDossier) {
                return;
            }
            rafraichirContenuDossier();
        });
        demarrer(tache, "historique-contrats-paie237");
    }

    private void rafraichirContenuDossier() {
        Drawer panneau = drawer;
        EmployeDto employe = employeDossier;
        if (panneau == null || employe == null || !panneau.estOuvert()) {
            return;
        }
        panneau.setContenu(construireDossier(employe));
    }

    private void ouvrirNouveauContrat(EmployeDto employe) {
        Long identifiant = employe.id();
        if (identifiant == null) {
            return;
        }
        boolean changement = employe.contrat() != null;
        FormulaireContrat formulaire = new FormulaireContrat(
                changement ? FormulaireContrat.Mode.CHANGEMENT : FormulaireContrat.Mode.CREATION, employe);
        ModalOverlay modal = new ModalOverlay(changement ? "Changer le contrat" : "Nouveau contrat");
        modal.setContenu(formulaire);

        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button enregistrer = boutonPrimaire(changement ? "Enregistrer le nouveau contrat" : "Créer le contrat");
        String libelle = enregistrer.getText();
        enregistrer.setOnAction(
                evenement -> soumettreContrat(modal, formulaire, employe, changement, enregistrer, libelle));
        modal.ajouterAction(annuler);
        modal.ajouterAction(enregistrer);
        modal.addEventFilter(KeyEvent.KEY_PRESSED, evenement -> {
            if (evenement.isControlDown() && evenement.getCode() == KeyCode.S) {
                soumettreContrat(modal, formulaire, employe, changement, enregistrer, libelle);
                evenement.consume();
            }
        });
        modal.ouvrir(overlayHost);
    }

    private void soumettreContrat(
            ModalOverlay modal,
            FormulaireContrat formulaire,
            EmployeDto employe,
            boolean changement,
            Button bouton,
            String libelle) {
        if (bouton.isDisabled()) {
            return;
        }
        Optional<NouveauContratDto> dto = formulaire.contrat();
        if (dto.isEmpty()) {
            return;
        }
        long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe manquant.");
        NouveauContratDto nouveau = dto.get();
        formulaire.effacerMessage();
        bouton.setDisable(true);
        bouton.setText(changement ? "Enregistrement…" : "Création…");
        Task<ContratDto> tache = new Task<>() {
            @Override
            protected ContratDto call() {
                return changement
                        ? contratService.changer(employeId, nouveau, session)
                        : contratService.creer(employeId, nouveau, session);
            }
        };
        tache.setOnSucceeded(evenement -> {
            modal.fermer();
            afficherSucces(
                    changement
                            ? "Le nouveau contrat de " + employe.nomComplet() + " a été enregistré. "
                                    + "L'ancien contrat reste dans l'historique."
                            : "Le contrat de " + employe.nomComplet() + " a été créé.");
            rechargerDossierApresContrat(employeId);
        });
        tache.setOnFailed(evenement -> {
            bouton.setDisable(false);
            bouton.setText(libelle);
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                modal.fermer();
                fermerDossier();
                surSessionExpiree.run();
                return;
            }
            formulaire.afficherErreur(messageErreur(erreur, "L'enregistrement du contrat a échoué. Réessayez."));
        });
        demarrer(tache, "enregistrement-contrat-paie237");
    }

    private void ouvrirCloture(EmployeDto employe) {
        Long identifiant = employe.id();
        ContratEmployeDto actif = employe.contrat();
        if (identifiant == null || actif == null) {
            return;
        }
        long employeId = identifiant;
        LocalDate finParDefaut = LocalDate.now(ZoneId.systemDefault());
        if (finParDefaut.isBefore(actif.dateDebut())) {
            finParDefaut = actif.dateDebut();
        }

        ModalOverlay modal = new ModalOverlay("Clôturer le contrat de " + employe.nomComplet() + " ?");
        modal.setDestructif(true);

        Label consequence = new Label("Le contrat " + LibellesEmploye.typeContrat(actif.type()) + " du "
                + LibellesEmploye.date(actif.dateDebut()) + " sera clôturé à la date choisie. "
                + "La ligne reste dans l'historique et les bulletins déjà émis sont conservés.");
        consequence.getStyleClass().add("text-body");
        consequence.setWrapText(true);

        DatePicker dateFin = new DatePicker(finParDefaut);
        configurerDateFin(dateFin);
        FormField champDateFin = new FormField("Date de fin", dateFin);
        champDateFin.setRequis(true);
        champDateFin.setAide(
                "La date ne peut pas précéder le début du contrat (" + LibellesEmploye.date(actif.dateDebut()) + ").");

        VBox messages = new VBox(8);
        VBox corps = new VBox(12, consequence, champDateFin, messages);
        modal.setContenu(corps);

        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button cloturer = boutonDanger("Clôturer le contrat");
        cloturer.setOnAction(evenement -> {
            if (cloturer.isDisabled()) {
                return;
            }
            champDateFin.setErreur(null);
            messages.getChildren().clear();
            LocalDate date = dateFin.getValue();
            if (date == null) {
                champDateFin.setErreur("La date de fin est obligatoire.");
                champDateFin.demanderFocus();
                return;
            }
            if (date.isBefore(actif.dateDebut())) {
                champDateFin.setErreur("La date de fin ne peut pas précéder le début du contrat.");
                champDateFin.demanderFocus();
                return;
            }
            if (date.isAfter(LocalDate.now(ZoneId.systemDefault()))) {
                champDateFin.setErreur("La date de fin ne peut pas être postérieure à aujourd'hui.");
                champDateFin.demanderFocus();
                return;
            }
            cloturer.setDisable(true);
            cloturer.setText("Clôture…");
            Task<ContratDto> tache = new Task<>() {
                @Override
                protected ContratDto call() {
                    return contratService.cloturer(employeId, date, session);
                }
            };
            tache.setOnSucceeded(resultat -> {
                modal.fermer();
                afficherSucces("Le contrat de " + employe.nomComplet() + " a été clôturé le "
                        + LibellesEmploye.date(date) + ".");
                rechargerDossierApresContrat(employeId);
            });
            tache.setOnFailed(resultat -> {
                cloturer.setDisable(false);
                cloturer.setText("Clôturer le contrat");
                Throwable erreur = tache.getException();
                if (erreur instanceof AccesRefuseException) {
                    modal.fermer();
                    fermerDossier();
                    surSessionExpiree.run();
                    return;
                }
                Banner banniere = new Banner(
                        Banner.Variante.DANGER, messageErreur(erreur, "La clôture du contrat a échoué. Réessayez."));
                banniere.setFermable(true);
                banniere.setSurFermeture(() -> messages.getChildren().clear());
                messages.getChildren().setAll(banniere);
            });
            demarrer(tache, "cloture-contrat-paie237");
        });
        modal.ajouterAction(annuler);
        modal.ajouterAction(cloturer);
        modal.ouvrir(overlayHost);
    }

    private static void configurerDateFin(DatePicker champ) {
        champ.setEditable(false);
        champ.setPromptText("jj/mm/aaaa");
        champ.setAccessibleText("Date de fin du contrat");
        champ.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable LocalDate date) {
                return date == null ? "" : DATE.format(date);
            }

            @Override
            public @Nullable LocalDate fromString(String texte) {
                return texte == null || texte.isBlank() ? null : LocalDate.parse(texte, DATE);
            }
        });
    }

    private void rechargerDossierApresContrat(long employeId) {
        long generation = ++generationDossier;
        Task<DossierCharge> tache = new Task<>() {
            @Override
            protected DossierCharge call() {
                EmployeDto employe = employeService.trouver(employeId, session);
                return new DossierCharge(employe, contratService.historique(employeId, session));
            }
        };
        tache.setOnSucceeded(evenement -> {
            if (generation != generationDossier) {
                return;
            }
            DossierCharge charge = tache.getValue();
            employeDossier = charge.employe();
            historique.remplacer(employeId, charge.historique());
            Drawer panneau = drawer;
            if (panneau != null && panneau.estOuvert()) {
                panneau.setSousTitre(
                        charge.employe().nomComplet() + " · " + charge.employe().matricule());
                panneau.setContenu(construireDossier(charge.employe()));
            }
            mettreAJourServicesConnus(charge.employe());
            chargerListe();
        });
        tache.setOnFailed(evenement -> {
            Throwable erreur = tache.getException();
            if (erreur instanceof AccesRefuseException) {
                fermerDossier();
                surSessionExpiree.run();
                return;
            }
            if (generation != generationDossier) {
                return;
            }
            afficherErreurGlobale(messageErreur(erreur, "Le dossier n'a pas pu être actualisé. Réessayez."));
            chargerListe();
        });
        demarrer(tache, "actualisation-dossier-paie237");
    }

    private void afficherErreurGlobale(String message) {
        Banner banniere = new Banner(Banner.Variante.DANGER, message);
        banniere.setFermable(true);
        banniere.setSurFermeture(() -> messageHost.getChildren().clear());
        messageHost.getChildren().setAll(banniere);
    }

    private void confirmerArchivage(EmployeDto employe) {
        if (employe.id() == null) {
            return;
        }
        long employeId = Objects.requireNonNull(employe.id(), "Identifiant employe manquant.");
        ModalOverlay modal = new ModalOverlay("Archiver la fiche de " + employe.nomComplet() + " ?");
        modal.setDestructif(true);

        VBox messages = new VBox(8);
        Label consequence = new Label("La fiche sera retirée des listes et marquée sortie. "
                + "Les bulletins déjà émis et le journal d'audit sont conservés.");
        consequence.getStyleClass().add("text-body");
        consequence.setWrapText(true);
        VBox corps = new VBox(12, consequence, messages);
        modal.setContenu(corps);

        Button annuler = boutonSecondaire("Annuler");
        annuler.setOnAction(evenement -> modal.fermer());
        Button archiver = boutonDanger("Archiver la fiche");
        archiver.setOnAction(evenement -> {
            if (archiver.isDisabled()) {
                return;
            }
            archiver.setDisable(true);
            archiver.setText("Archivage…");
            Task<Void> tache = new Task<>() {
                @Override
                protected Void call() {
                    employeService.archiver(employeId, session);
                    return null;
                }
            };
            tache.setOnSucceeded(resultat -> {
                modal.fermer();
                fermerDossier();
                afficherSucces("La fiche de " + employe.nomComplet() + " a été archivée.");
                chargerListe();
            });
            tache.setOnFailed(resultat -> {
                archiver.setDisable(false);
                archiver.setText("Archiver la fiche");
                Throwable erreur = tache.getException();
                if (erreur instanceof AccesRefuseException && !estRefusRole(erreur)) {
                    modal.fermer();
                    surSessionExpiree.run();
                    return;
                }
                Banner banniere =
                        new Banner(Banner.Variante.DANGER, messageErreur(erreur, "L'archivage a échoué. Réessayez."));
                banniere.setFermable(true);
                banniere.setSurFermeture(() -> messages.getChildren().clear());
                messages.getChildren().setAll(banniere);
            });
            demarrer(tache, "archivage-employe-paie237");
        });
        modal.ajouterAction(annuler);
        modal.ajouterAction(archiver);
        modal.ouvrir(overlayHost);
    }

    private void rafraichirDossier(EmployeDto employe) {
        Drawer panneau = drawer;
        if (panneau == null) {
            return;
        }
        Long employeId = employe.id();
        boolean memeEmploye = employeId != null && historique.correspondA(employeId);
        if (!memeEmploye) {
            historique.reinitialiser();
        }
        employeDossier = employe;
        panneau.setSousTitre(employe.nomComplet() + " · " + employe.matricule());
        panneau.setContenu(construireDossier(employe));
        if (!memeEmploye) {
            chargerHistorique(employe, ++generationDossier);
        }
    }

    private void chargerHistorique(EmployeDto employe, long generation) {
        Long employeId = employe.id();
        if (employeId == null) {
            historique.reinitialiser();
            return;
        }
        historique.demarrer(employeId);
        lancerChargementHistorique(generation, () -> historique.charger(employeId));
    }

    private void fermerDossier() {
        generationDossier++;
        Drawer panneau = drawer;
        if (panneau != null) {
            panneau.fermer();
            drawer = null;
        }
        employeDossier = null;
        historique.reinitialiser();
    }

    private void mettreAJourServicesConnus(EmployeDto employe) {
        if (employe.contrat() == null) {
            return;
        }
        String service = employe.contrat().service();
        if (service != null && servicesConnus.add(service)) {
            rafraichirServices();
        }
    }

    private void rafraichirServices() {
        String selection = filtreService.getValue();
        miseAJourServices = true;
        filtreService.getItems().setAll(TOUS_SERVICES);
        filtreService.getItems().addAll(servicesConnus);
        filtreService.setValue(
                selection != null && filtreService.getItems().contains(selection) ? selection : TOUS_SERVICES);
        miseAJourServices = false;
    }

    private void afficherSucces(String message) {
        Banner banniere = new Banner(Banner.Variante.SUCCES, message);
        banniere.setFermable(true);
        messageHost.getChildren().setAll(banniere);
        PauseTransition disparition = new PauseTransition(Duration.seconds(6));
        disparition.setOnFinished(evenement -> {
            if (messageHost.getChildren().contains(banniere)) {
                messageHost.getChildren().remove(banniere);
            }
        });
        disparition.play();
    }

    private boolean filtresActifs() {
        String terme = rechercheField.getText();
        return (terme != null && !terme.isBlank())
                || !TOUS_SERVICES.equals(filtreService.getValue())
                || !TOUS_STATUTS.equals(filtreStatut.getValue());
    }

    private @Nullable StatutEmploye statutSelectionne() {
        String valeur = filtreStatut.getValue();
        if (valeur == null || TOUS_STATUTS.equals(valeur)) {
            return null;
        }
        return switch (valeur) {
            case "Actif" -> StatutEmploye.ACTIF;
            case "Suspendu" -> StatutEmploye.SUSPENDU;
            case "Sorti" -> StatutEmploye.SORTI;
            default -> null;
        };
    }

    private @Nullable String serviceSelectionne() {
        String valeur = filtreService.getValue();
        return valeur == null || TOUS_SERVICES.equals(valeur) ? null : valeur;
    }

    private static String libelleService(EmployeDto employe) {
        if (employe.contrat() == null || employe.contrat().service() == null) {
            return VALEUR_ABSENTE;
        }
        return employe.contrat().service();
    }

    private static String libelleContrat(EmployeDto employe) {
        return employe.contrat() == null
                ? VALEUR_ABSENTE
                : LibellesEmploye.typeContrat(employe.contrat().type());
    }

    private static Badge.Variante varianteBadge(String statut) {
        if (statut.equals(LibellesEmploye.statut(StatutEmploye.ACTIF))) {
            return Badge.Variante.SUCCES;
        }
        if (statut.equals(LibellesEmploye.statut(StatutEmploye.SUSPENDU))) {
            return Badge.Variante.AVERTISSEMENT;
        }
        return Badge.Variante.NEUTRE;
    }

    private static boolean estRefusRole(Throwable erreur) {
        String message = erreur.getMessage();
        return message != null && message.toLowerCase(Locale.FRANCE).contains("administrateur");
    }

    private static String messageErreur(@Nullable Throwable erreur, String defaut) {
        if (erreur instanceof RegleMetierException && erreur.getMessage() != null) {
            return erreur.getMessage();
        }
        if (erreur == null) {
            return defaut;
        }
        String message = erreur.getMessage();
        return message == null || message.isBlank() ? defaut : defaut + " " + message;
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

    private static Button boutonDanger(String texte) {
        Button bouton = new Button(texte);
        bouton.getStyleClass().addAll("btn", "btn-danger");
        return bouton;
    }

    private static void demarrer(Task<?> tache, String nom) {
        Thread fil = new Thread(tache, nom);
        fil.setDaemon(true);
        fil.start();
    }

    /** Ligne de table : employe et bulletin fige de la periode, s'il existe. */
    private record LigneEmploye(
            EmployeDto employe, @Nullable BulletinDto bulletin) {

        @Nullable
        BigDecimal brut() {
            return bulletin == null ? null : bulletin.brut();
        }
    }

    /** Dossier recharge apres une mutation de contrat. */
    private record DossierCharge(EmployeDto employe, List<ContratDto> historique) {}

    private static final class EmployeCell extends TableCell<LigneEmploye, LigneEmploye> {

        @Override
        protected void updateItem(LigneEmploye item, boolean empty) {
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
            VBox contenu = new VBox(1, nom, matricule);
            contenu.setAlignment(Pos.CENTER_LEFT);
            setText(null);
            setGraphic(contenu);
            setAccessibleText(item.employe().nomComplet() + ", matricule "
                    + item.employe().matricule());
        }
    }

    private static final class BrutCell extends TableCell<LigneEmploye, LigneEmploye> {

        BrutCell() {
            getStyleClass().add("money-cell");
        }

        @Override
        protected void updateItem(LigneEmploye item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().remove("money-empty");
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            BigDecimal montant = item.brut();
            if (montant == null) {
                setText(VALEUR_ABSENTE);
                getStyleClass().add("money-empty");
                setAccessibleText("Paie non calculée pour cette période");
                return;
            }
            String texte = MoneyCell.formater(montant);
            setText(texte);
            setAccessibleText(texte + " FCFA");
        }
    }

    private static final class ActionCell extends TableCell<LigneEmploye, LigneEmploye> {

        private final Button bouton = new Button("Voir →");
        private final Consumer<LigneEmploye> action;

        ActionCell(Consumer<LigneEmploye> action) {
            this.action = action;
            bouton.getStyleClass().add("btn-link");
            bouton.setMnemonicParsing(false);
            bouton.setOnAction(evenement -> {
                LigneEmploye item = getItem();
                if (item != null) {
                    getTableView().getSelectionModel().select(getIndex());
                    this.action.accept(item);
                }
            });
        }

        @Override
        protected void updateItem(LigneEmploye item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            setText(null);
            setGraphic(bouton);
            String description = "Ouvrir le dossier de " + item.employe().nomComplet();
            bouton.setAccessibleText(description);
            setAccessibleText(description);
        }
    }
}
